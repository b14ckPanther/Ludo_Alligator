package View.ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one sound player of the game (Singleton, US-20).
 *
 * <p>Every sound and the background music are made in code when the game
 * starts, so the jar has no audio files. A small mixer thread plays any number
 * of sounds at the same time through one audio line. On a computer without an
 * audio device the class stays silent and the game works as usual.
 *
 * <p>Sound effects and music can be switched off from the game screen, or for
 * a whole run with {@code -Dsound=off}.
 */
public final class Sfx {

    /** The sounds of the game. */
    public enum Sound {
        CLICK, HOVER, DICE_RATTLE, DICE_LAND, STEP, ENTER, CAPTURE, SAFE, QUESTION, CORRECT, WRONG,
        SURPRISE, PIECE_HOME, WIN, TURN, TICK, BLOCKED, SAND
    }

    /** The music of the winners. */
    public static final String PODIUM = "score/podium";

    private static final int RATE = 44_100;
    private static final int MAX_VOICES = 24;
    private static final float FADE_SECONDS = 0.5f;
    private static final float MUSIC_VOLUME = 0.32f;
    private static final long BREATH = 1_200_000_000L;
    static final float DEFAULT_VOLUME = 0.5f;
    private static final Sfx INSTANCE = new Sfx();

    private final Map<Sound, float[]> bank = new EnumMap<>(Sound.class);
    private final List<Voice> voices = new ArrayList<>();
    /** Recorded voices and hits of the anime scenes, by file name. They are read when they are first needed. */
    private final Map<String, float[]> clips = new ConcurrentHashMap<>();
    private volatile Track music;
    /** The music of a game or a mode, which takes the place of the one of the menus, or null. */
    private volatile Track score;
    private volatile String scoreName;
    /** The last score that was read, so going back to it goes on where it was. */
    private volatile String keptName;
    private volatile Track kept;
    /** Until then no other music starts: the next screen may have its own. */
    private volatile long breathUntil;
    /** What the mixer plays now; it changes only while it is silent. */
    private Track playing;
    private double musicPos;
    private float musicGain;
    private volatile boolean effectsOn = !"off".equalsIgnoreCase(System.getProperty("sound"));
    private volatile boolean musicOn = effectsOn;
    /** True while the intro, the loading screen or a film is up: the music waits. */
    private volatile boolean musicHeld;
    /** Volume of the sound effects and of the music, 0 to 1. Half by default, kept between runs. */
    private volatile float effectsVolume = saved("effectsVolume");
    private volatile float musicVolume = saved("musicVolume");
    /** Volume of the voices, or less than 0 while nobody chose one: then they follow the effects as before. */
    private volatile float voicesVolume = savedVoices();
    private volatile boolean ready;
    /** True once the sounds are made, or once it is clear there is no audio device to make them for. */
    private volatile boolean loaded;

    private Sfx() {
        if (!effectsOn) {
            loaded = true;
            return; // -Dsound=off: don't even open the audio line
        }
        Thread start = new Thread(this::run, "ludo-sound");
        start.setDaemon(true);
        start.start();
    }

    /** The one sound player. */
    public static Sfx get() {
        return INSTANCE;
    }

    /** Holds the music back (true) or lets it fade in (false). */
    public void holdMusic(boolean held) {
        musicHeld = held;
    }

    /** True while the music waits, for example for the end of a film. */
    public boolean musicHeld() {
        return musicHeld;
    }

    /**
     * Fades over to the music in /sounds/name.wav, or back to the music of the menus with null.
     * With null it is quiet for a moment, so the next screen can begin its own music without a bit of another one.
     */
    public void score(String name) {
        if (name != null && name.equals(scoreName)) {
            return;
        }
        scoreName = name;
        if (name == null || !ready) {
            breathUntil = score == null ? 0 : System.nanoTime() + BREATH;
            score = null;
            return;
        }
        if (name.equals(keptName)) {
            score = kept;
            return;
        }
        Thread read = new Thread(() -> {
            Track track = Track.read(name, 0.85f);
            if (name.equals(scoreName)) {
                keptName = null;
                kept = track;
                keptName = name;
                score = track;
            }
        }, "ludo-score");
        read.setDaemon(true);
        read.start();
    }

    /** The file of the music that was asked for, or null for the one of the menus. */
    public String score() {
        return scoreName;
    }

    /** True once the sounds are ready to play (or there will be none); the loading screen waits for this. */
    public boolean loaded() {
        return loaded;
    }

    public boolean effectsOn() {
        return effectsOn;
    }

    public boolean musicOn() {
        return musicOn;
    }

    public void setEffectsOn(boolean on) {
        effectsOn = on;
    }

    public float effectsVolume() {
        return effectsVolume;
    }

    public float musicVolume() {
        return musicVolume;
    }

    /** Sets the volume of the sound effects (0 to 1) and keeps it for the next run. */
    public void setEffectsVolume(float volume) {
        effectsVolume = clamp(volume);
        save("effectsVolume", effectsVolume);
    }

    /** Sets the volume of the music (0 to 1) and keeps it for the next run. */
    public void setMusicVolume(float volume) {
        musicVolume = clamp(volume);
        save("musicVolume", musicVolume);
    }

    /** Volume of what the men say in the scenes. */
    public float voicesVolume() {
        return voicesVolume < 0 ? effectsVolume : voicesVolume;
    }

    /** Sets the volume of the voices (0 to 1) and keeps it for the next run. */
    public void setVoicesVolume(float volume) {
        voicesVolume = clamp(volume);
        save("voicesVolume", voicesVolume);
    }

    private static float savedVoices() {
        try {
            float stored = Settings.node().getFloat("voicesVolume", -1);
            return stored < 0 ? -1 : clamp(stored);
        } catch (Exception | Error e) {
            return -1;
        }
    }

    /** The lines, the shouts in the capture scenes and the films; not the slams and slashes round them. */
    static boolean isVoice(String clip) {
        return clip.startsWith("lines/") || clip.startsWith("films/") || clip.endsWith("-taunt") || clip.endsWith("-no");
    }

    static float clamp(float v) {
        return Float.isNaN(v) ? DEFAULT_VOLUME : Math.max(0f, Math.min(1f, v));
    }

    private static float saved(String key) {
        try {
            return clamp(Settings.node().getFloat(key, DEFAULT_VOLUME));
        } catch (Exception | Error e) {
            return DEFAULT_VOLUME; // no place to keep settings: start at half
        }
    }

    private static void save(String key, float value) {
        try {
            Settings.node().putFloat(key, value);
        } catch (Exception | Error e) {
            // can't keep it; it still works for this run
        }
    }

    public void setMusicOn(boolean on) {
        musicOn = on;
    }

    public void play(Sound sound) {
        play(sound, 1f, 1f);
    }

    /**
     * Plays a sound.
     *
     * @param gain  volume, 1 = as made
     * @param pitch playback speed, 1 = as made, 2 = an octave higher
     */
    public void play(Sound sound, float gain, float pitch) {
        if (!ready || !effectsOn) {
            return;
        }
        float[] data = bank.get(sound);
        synchronized (voices) {
            if (data != null && voices.size() < MAX_VOICES) {
                voices.add(new Voice(data, gain * effectsVolume, pitch));
            }
        }
    }

    /** Reads these clips now, so they play without a delay later. */
    public void loadClips(List<String> names) {
        for (String name : names) {
            clip(name);
        }
    }

    /** Plays the file /sounds/name.wav, for example a voice of an anime scene. */
    public void playClip(String name, float gain) {
        playClip(name, gain, 0);
    }

    /** The same, but without the first {@code from} seconds, for a film that is already on. False if it can't play yet. */
    public boolean playClip(String name, float gain, double from) {
        if (!ready || !effectsOn) {
            return false;
        }
        float[] data = clip(name);
        synchronized (voices) {
            if (data.length > 1 && voices.size() < MAX_VOICES) {
                Voice voice = new Voice(data, gain * (isVoice(name) ? voicesVolume() : effectsVolume), 1);
                voice.pos = from * RATE;
                voices.add(voice);
            }
        }
        return true;
    }

    /** Stops all clips that are playing. Other sounds go on. */
    public void stopClips() {
        synchronized (voices) {
            voices.removeIf(v -> clips.containsValue(v.data));
        }
    }

    /** Lets all clips that are playing die away in about half a second. */
    public void fadeClips() {
        synchronized (voices) {
            for (Voice voice : voices) {
                voice.fading |= clips.containsValue(voice.data);
            }
        }
    }

    /** Lets one clip die away, for example the rain. */
    public void fadeClip(String name) {
        float[] data = clips.get(name);
        synchronized (voices) {
            for (Voice voice : voices) {
                voice.fading |= voice.data == data;
            }
        }
    }

    private float[] clip(String name) {
        return clips.computeIfAbsent(name, n -> {
            float[] data = sample(n, 1f);
            return data == null ? new float[0] : data;
        });
    }

    /** One step of a moving piece; the tone climbs a scale as the piece goes on. */
    public void step(int index) {
        int[] scale = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};
        int semitones = scale[Math.min(index, scale.length - 1)];
        play(Sound.STEP, 0.55f, (float) Math.pow(2, semitones / 12.0));
    }

    // ------------------------------------------------------------------ mixer

    private void run() {
        SourceDataLine line = openLine();
        if (line == null) {
            loaded = true;
            return; // no audio device: stay silent
        }
        makeSounds();
        recordedSounds();
        ready = true;
        loaded = true;
        readScore();

        final int frames = 512;
        byte[] out = new byte[frames * 4];
        float[] mix = new float[frames];
        while (true) {
            Arrays.fill(mix, 0);
            mixVoices(mix);
            mixMusic(mix);
            toBytes(mix, out);
            line.write(out, 0, out.length);
        }
    }

    /** The way to the loudspeakers, or null when there is none. */
    private static SourceDataLine openLine() {
        try {
            AudioFormat format = new AudioFormat(RATE, 16, 2, true, false);
            SourceDataLine line = AudioSystem.getSourceDataLine(format);
            line.open(format, 4096 * 4);
            line.start();
            return line;
        } catch (Exception | LinkageError e) {
            return null;
        }
    }

    /** The music is long, so it is read next to the first sounds. */
    private void readScore() {
        Thread score = new Thread(() -> {
            Track track = Track.read("music", 0.7f);
            music = track != null ? track : Track.of(Synth.ambientScore(RATE), RATE);
        }, "ludo-music");
        score.setDaemon(true);
        score.start();
    }

    /** Adds everything that is playing, and forgets what has ended. */
    private void mixVoices(float[] mix) {
        synchronized (voices) {
            for (int v = voices.size() - 1; v >= 0; v--) {
                if (voices.get(v).mixInto(mix)) {
                    voices.remove(v);
                }
            }
        }
    }

    /** Adds the music; it goes over to another track only when the old one has died away. */
    private void mixMusic(float[] mix) {
        Track wanted = this.score != null ? this.score : System.nanoTime() < breathUntil ? null : music;
        if (playing != wanted && (playing == null || musicGain < 0.004f)) {
            playing = wanted;
            musicPos = 0;
        }
        Track m = playing;
        if (m == null) {
            return;
        }
        double step = m.rate() / (double) RATE;
        float target = musicOn && !musicHeld && m == wanted ? MUSIC_VOLUME * musicVolume : 0f;
        for (int i = 0; i < mix.length; i++) {
            musicGain += (target - musicGain) * 0.00008f; // slow fade in and out
            if (musicGain > 0.0005f) {
                mix[i] += m.at(musicPos) * musicGain;
            }
            musicPos += step;
            if (musicPos >= m.length()) {
                musicPos -= m.length();
            }
        }
    }

    /** The mix as 16-bit numbers, the same on the left and on the right. */
    private static void toBytes(float[] mix, byte[] out) {
        for (int i = 0; i < mix.length; i++) {
            float s = (float) Math.tanh(mix[i] * 0.9f); // soft limit, no clipping when sounds pile up
            short v = (short) (s * 30000);
            int o = i * 4;
            out[o] = (byte) v;
            out[o + 1] = (byte) (v >> 8);
            out[o + 2] = (byte) v;
            out[o + 3] = (byte) (v >> 8);
        }
    }

    /** One sound that is playing. */
    private static final class Voice {
        private final float[] data;
        private final float gain;
        private final float rate;
        private double pos;
        /** Gets quieter with every sample until it is gone. */
        private boolean fading;
        private float left = 1;

        Voice(float[] data, float gain, float rate) {
            this.data = data;
            this.gain = gain;
            this.rate = rate;
        }

        /** Adds the next samples to the mix; true when the sound has ended. */
        boolean mixInto(float[] mix) {
            for (int i = 0; i < mix.length; i++) {
                int p = (int) pos;
                if (p >= data.length - 1 || left <= 0) {
                    return true;
                }
                double f = pos - p;
                mix[i] += (float) ((data[p] * (1 - f) + data[p + 1] * f) * gain * left);
                pos += rate;
                if (fading) {
                    left -= 1f / (RATE * FADE_SECONDS);
                }
            }
            return false;
        }
    }

    // ------------------------------------------------------------------ the sounds

    private void makeSounds() {
        Random rnd = new Random(7);
        bank.put(Sound.CLICK, Synth.mix(Synth.tone(RATE, 1650, 0.035, 0.001, 0.03, 0.35, 0),
                Synth.noise(RATE, rnd, 0.012, 0.25, 0.6)));
        bank.put(Sound.HOVER, Synth.tone(RATE, 2600, 0.02, 0.001, 0.018, 0.08, 0));
        bank.put(Sound.DICE_RATTLE, diceRattle(rnd));
        bank.put(Sound.DICE_LAND, Synth.mix(Synth.knock(RATE, rnd, 180, 0.6), Synth.knock(RATE, rnd, 420, 0.25)));
        bank.put(Sound.STEP, Synth.bell(RATE, 523.25, 0.16, 0.5, 3.0));
        bank.put(Sound.ENTER, Synth.mix(Synth.sweep(RATE, rnd, 0.35, 300, 3200, 0.35),
                Synth.chord(RATE, new double[]{523.25, 783.99}, 0.45, 0.35)));
        bank.put(Sound.CAPTURE, Synth.mix(Synth.drop(RATE, 260, 55, 0.45, 0.9),
                Synth.noise(RATE, rnd, 0.18, 0.55, 0.92), Synth.bell(RATE, 1244, 0.5, 0.18, 5.1)));
        bank.put(Sound.SAFE, Synth.bell(RATE, 1046.5, 0.6, 0.3, 2.0));
        bank.put(Sound.QUESTION, Synth.concat(Synth.bell(RATE, 880, 0.18, 0.35, 2.0),
                Synth.bell(RATE, 1318.5, 0.5, 0.35, 2.0)));
        bank.put(Sound.CORRECT, Synth.arpeggio(RATE, new double[]{659.25, 783.99, 1046.5, 1318.5}, 0.075, 0.55, 0.42));
        bank.put(Sound.WRONG, Synth.concat(Synth.buzz(RATE, 233, 0.16, 0.35), Synth.buzz(RATE, 175, 0.32, 0.35)));
        bank.put(Sound.SURPRISE, sparkle(rnd));
        bank.put(Sound.PIECE_HOME, Synth.arpeggio(RATE, new double[]{523.25, 659.25, 783.99, 1046.5, 1568},
                0.06, 0.8, 0.4));
        bank.put(Sound.WIN, Synth.mix(
                Synth.arpeggio(RATE, new double[]{392, 523.25, 659.25, 783.99, 1046.5, 1318.5, 1568}, 0.09, 1.6, 0.4),
                Synth.delayed(RATE, Synth.chord(RATE, new double[]{523.25, 659.25, 783.99, 1046.5}, 1.8, 0.3), 0.62)));
        bank.put(Sound.TURN, Synth.mix(Synth.bell(RATE, 784, 0.45, 0.22, 2.0),
                Synth.delayed(RATE, Synth.bell(RATE, 1175, 0.5, 0.18, 2.0), 0.07)));
        bank.put(Sound.TICK, Synth.knock(RATE, rnd, 1400, 0.22));
        bank.put(Sound.BLOCKED, Synth.concat(Synth.knock(RATE, rnd, 260, 0.4), Synth.knock(RATE, rnd, 200, 0.4)));
        bank.put(Sound.SAND, Synth.sand(RATE, rnd, 1.7, 0.5));
    }

    /**
     * The recorded sounds in /sounds take the place of the made ones when they are there.
     * If a file is missing or can't be read, the made sound stays.
     */
    private void recordedSounds() {
        Map<Sound, String> files = new EnumMap<>(Sound.class);
        files.put(Sound.DICE_RATTLE, "dice");
        files.put(Sound.CAPTURE, "capture");
        files.put(Sound.QUESTION, "question");
        files.put(Sound.CORRECT, "correct");
        files.put(Sound.WRONG, "wrong");
        files.put(Sound.PIECE_HOME, "home");
        files.put(Sound.WIN, "win");
        files.forEach((sound, name) -> {
            float[] data = sample(name, 0.8f);
            if (data != null) {
                bank.put(sound, data);
            }
        });
    }

    /** Reads /sounds/name.wav (16-bit PCM) as one channel at our rate, or null. */
    static float[] sample(String name, float gain) {
        InputStream raw = Sfx.class.getResourceAsStream("/sounds/" + name + ".wav");
        if (raw == null) {
            return null;
        }
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(raw))) {
            AudioFormat f = in.getFormat();
            if (f.getSampleSizeInBits() != 16 || f.getEncoding() != AudioFormat.Encoding.PCM_SIGNED) {
                return null;
            }
            byte[] bytes = in.readAllBytes();
            int channels = f.getChannels();
            int frames = bytes.length / (2 * channels);
            float[] mono = new float[frames];
            for (int i = 0; i < frames; i++) {
                float sum = 0;
                for (int c = 0; c < channels; c++) {
                    int o = (i * channels + c) * 2;
                    int v = f.isBigEndian() ? (bytes[o] << 8) | (bytes[o + 1] & 0xFF) : (bytes[o + 1] << 8) | (bytes[o] & 0xFF);
                    sum += (short) v / 32768f;
                }
                mono[i] = sum / channels * gain;
            }
            return resample(mono, f.getSampleRate());
        } catch (Exception e) {
            return null;
        }
    }

    /** Changes the rate of a sound to ours with straight lines between the samples. */
    static float[] resample(float[] data, float rate) {
        if (Math.abs(rate - RATE) < 1 || data.length < 2) {
            return data;
        }
        double step = rate / (double) RATE;
        float[] out = new float[(int) ((data.length - 1) / step)];
        for (int i = 0; i < out.length; i++) {
            double pos = i * step;
            int p = (int) pos;
            double t = pos - p;
            out[i] = (float) (data[p] * (1 - t) + data[Math.min(p + 1, data.length - 1)] * t);
        }
        return out;
    }

    private static float[] diceRattle(Random rnd) {
        float[] out = new float[(int) (RATE * 0.55)];
        double t = 0.0;
        while (t < 0.45) {
            float[] k = Synth.knock(RATE, rnd, 380 + rnd.nextInt(700), 0.18 + rnd.nextDouble() * 0.28);
            Synth.addAt(out, k, (int) (t * RATE));
            t += 0.03 + rnd.nextDouble() * 0.06;
        }
        return out;
    }

    private static float[] sparkle(Random rnd) {
        float[] out = new float[(int) (RATE * 1.1)];
        double[] notes = {1046.5, 1318.5, 1568, 2093, 2637, 1760, 2349};
        for (int i = 0; i < 12; i++) {
            float[] b = Synth.bell(RATE, notes[rnd.nextInt(notes.length)], 0.35, 0.12 + rnd.nextDouble() * 0.1, 2.0);
            Synth.addAt(out, b, (int) (i * 0.055 * RATE));
        }
        return out;
    }
}
