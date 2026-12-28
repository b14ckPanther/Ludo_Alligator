package View.ui;

import java.util.Random;

/** Sound building blocks for {@link Sfx}: tones, bells, knocks, noise and the background music. */
final class Synth {
    private Synth() { }

    /** Sine tone with a linear attack and exponential-ish release. */
    static float[] tone(int rate, double freq, double seconds, double attack, double release, double gain, double vibrato) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / rate;
            double env = Math.min(1, t / Math.max(attack, 1e-4)) * Math.max(0, 1 - Math.max(0, t - (seconds - release)) / release);
            phase += 2 * Math.PI * freq * (1 + vibrato * Math.sin(2 * Math.PI * 5 * t)) / rate;
            out[i] = (float) (Math.sin(phase) * env * gain);
        }
        return out;
    }

    /** Inharmonic bell / mallet: fundamental plus a bright partial, exponential decay. */
    static float[] bell(int rate, double freq, double seconds, double gain, double partial) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = (double) i / rate;
            double env = Math.exp(-t * 6 / seconds) * Math.min(1, t / 0.002);
            double s = Math.sin(2 * Math.PI * freq * t) + 0.35 * Math.sin(2 * Math.PI * freq * partial * t) * Math.exp(-t * 18)
                    + 0.15 * Math.sin(2 * Math.PI * freq * 2 * t);
            out[i] = (float) (s * env * gain);
        }
        return out;
    }

    /** Short wooden knock: a pitched click with a noisy transient. */
    static float[] knock(int rate, Random rnd, double freq, double gain) {
        int n = (int) (rate * 0.07);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = (double) i / rate;
            double env = Math.exp(-t * 70);
            double s = Math.sin(2 * Math.PI * freq * t) * 0.8 + (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 300) * 0.6;
            out[i] = (float) (s * env * gain);
        }
        return out;
    }

    /** Low-passed white noise burst. */
    static float[] noise(int rate, Random rnd, double seconds, double gain, double smooth) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        double y = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            y = y * smooth + (rnd.nextDouble() * 2 - 1) * (1 - smooth);
            out[i] = (float) (y * gain * 3 * Math.pow(1 - t, 2));
        }
        return out;
    }

    /** A soft gust of wind that carries sand: low air that swells and goes, and thousands of tiny grains in it. */
    static float[] sand(int rate, Random rnd, double seconds, double gain) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        double air = 0;
        double low = 0;
        double grain = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double swell = Math.pow(Math.sin(Math.PI * Math.pow(t, 0.7)), 1.6);
            double white = rnd.nextDouble() * 2 - 1;
            double open = 0.02 + 0.10 * swell; // the wind gets brighter when it is strong
            air += (white - air) * open;
            low += (air - low) * 0.012;
            if (rnd.nextDouble() < 0.05 * swell) {
                grain = (rnd.nextDouble() * 2 - 1) * (0.3 + rnd.nextDouble());
            }
            grain *= 0.72;
            out[i] = (float) (((air - low) * 1.9 + grain * 0.16) * swell * gain);
        }
        return out;
    }

    /** Filtered noise whose brightness sweeps between two frequencies. */
    static float[] sweep(int rate, Random rnd, double seconds, double fromHz, double toHz, double gain) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        double low = 0;
        double band = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double f = fromHz * Math.pow(toHz / fromHz, t);
            double k = 2 * Math.sin(Math.PI * f / rate);
            double x = rnd.nextDouble() * 2 - 1;
            low += k * band;
            double high = x - low - 0.5 * band;
            band += k * high;
            out[i] = (float) (band * gain * Math.sin(Math.PI * t));
        }
        return out;
    }

    /** Pitch drop, the body of an impact. */
    static float[] drop(int rate, double fromHz, double toHz, double seconds, double gain) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            phase += 2 * Math.PI * (fromHz * Math.pow(toHz / fromHz, t)) / rate;
            out[i] = (float) (Math.sin(phase) * Math.exp(-t * 4) * gain);
        }
        return out;
    }

    /** Soft square-ish buzz for "wrong". */
    static float[] buzz(int rate, double freq, double seconds, double gain) {
        int n = (int) (rate * seconds);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = (double) i / rate;
            double env = Math.min(1, t / 0.01) * Math.max(0, 1 - t / seconds);
            double s = Math.tanh(3 * Math.sin(2 * Math.PI * freq * t)) * 0.6 + Math.sin(2 * Math.PI * freq * 1.01 * t) * 0.4;
            out[i] = (float) (s * env * gain);
        }
        return out;
    }

    static float[] chord(int rate, double[] freqs, double seconds, double gain) {
        float[][] parts = new float[freqs.length][];
        for (int i = 0; i < freqs.length; i++) parts[i] = bell(rate, freqs[i], seconds, gain / freqs.length * 1.6, 2.0);
        return mix(parts);
    }

    static float[] arpeggio(int rate, double[] freqs, double gap, double tail, double gain) {
        float[] out = new float[(int) (rate * (gap * freqs.length + tail))];
        for (int i = 0; i < freqs.length; i++) {
            addAt(out, bell(rate, freqs[i], tail, gain, 2.0), (int) (i * gap * rate));
        }
        return out;
    }

    static float[] delayed(int rate, float[] src, double seconds) {
        int offset = (int) (rate * seconds);
        float[] out = new float[src.length + offset];
        System.arraycopy(src, 0, out, offset, src.length);
        return out;
    }

    static float[] concat(float[]... parts) {
        int n = 0;
        for (float[] p : parts) n += p.length;
        float[] out = new float[n];
        int o = 0;
        for (float[] p : parts) {
            System.arraycopy(p, 0, out, o, p.length);
            o += p.length;
        }
        return out;
    }

    static float[] mix(float[]... parts) {
        int n = 0;
        for (float[] p : parts) n = Math.max(n, p.length);
        float[] out = new float[n];
        for (float[] p : parts) addAt(out, p, 0);
        return out;
    }

    static void addAt(float[] out, float[] src, int offset) {
        for (int i = 0; i < src.length && offset + i < out.length; i++) out[offset + i] += src[i];
    }

    /**
     * A 32-second seamless ambient loop: four slow, detuned pad chords
     * (Am9, Fmaj7, Cmaj9, G6) with a sparse mallet arpeggio on top.
     */
    static float[] ambientScore(int rate) {
        double chordLen = 8.0;
        double[][] chords = {
                {110.00, 164.81, 196.00, 246.94, 261.63},
                {87.31, 174.61, 220.00, 261.63, 329.63},
                {130.81, 196.00, 246.94, 293.66, 329.63},
                {98.00, 146.83, 196.00, 246.94, 329.63},
        };
        int n = (int) (rate * chordLen * chords.length);
        float[] out = new float[n];
        for (int c = 0; c < chords.length; c++) {
            int start = (int) (c * chordLen * rate);
            int len = (int) ((chordLen + 2) * rate);
            for (double f : chords[c]) {
                for (double detune : new double[]{-0.0035, 0.0035}) {
                    double phase = 0;
                    for (int i = 0; i < len; i++) {
                        double t = (double) i / rate;
                        double env = Math.sin(Math.PI * Math.min(1, t / (chordLen + 2)));
                        env = env * env;
                        phase += 2 * Math.PI * f * (1 + detune) / rate;
                        double s = Math.sin(phase) + 0.18 * Math.sin(2 * phase) + 0.06 * Math.sin(3 * phase);
                        int idx = (start + i) % n;
                        out[idx] += (float) (s * env * 0.045);
                    }
                }
            }
            // sparse mallet notes from the chord, an octave up
            Random rnd = new Random(31 + c);
            for (int k = 0; k < 5; k++) {
                double f = chords[c][1 + rnd.nextInt(chords[c].length - 1)] * 2;
                float[] note = bell(rate, f, 2.6, 0.05, 3.0);
                int at = start + (int) ((0.6 + k * 1.45 + rnd.nextDouble() * 0.3) * rate);
                for (int i = 0; i < note.length; i++) out[(at + i) % n] += note[i];
            }
        }
        // gentle one-pole low-pass to round it off, done twice for seamless wrap
        float y = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                y += (out[i] - y) * 0.18f;
                if (pass == 1) out[i] = y;
            }
        }
        return out;
    }
}
