package View.ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * A piece of music that plays round and round. It stays as it is in the file, 16 bits at its own rate,
 * because two minutes at the rate and the size the mixer uses would take four times the memory.
 */
final class Track {
    private final short[] data;
    private final float rate;
    private final float gain;

    private Track(short[] data, float rate, float gain) {
        this.data = data;
        this.rate = rate;
        this.gain = gain;
    }

    /** Reads /sounds/name.wav, which must have one channel of 16 bits, or gives null. */
    static Track read(String name, float gain) {
        InputStream raw = Track.class.getResourceAsStream("/sounds/" + name + ".wav");
        if (raw == null) {
            return null;
        }
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(raw))) {
            AudioFormat f = in.getFormat();
            if (f.getSampleSizeInBits() != 16 || f.getChannels() != 1 || f.isBigEndian()
                    || f.getEncoding() != AudioFormat.Encoding.PCM_SIGNED) {
                return null;
            }
            byte[] bytes = in.readAllBytes();
            short[] data = new short[bytes.length / 2];
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(data);
            return data.length == 0 ? null : new Track(data, f.getSampleRate(), gain);
        } catch (Exception e) {
            return null; // the game goes on with the music it has
        }
    }

    /** Music that was made in code. */
    static Track of(float[] samples, float rate) {
        short[] data = new short[samples.length];
        for (int i = 0; i < data.length; i++) {
            data[i] = (short) (Math.max(-1, Math.min(1, samples[i])) * Short.MAX_VALUE);
        }
        return new Track(data, rate, 1);
    }

    int length() {
        return data.length;
    }

    float rate() {
        return rate;
    }

    /** The sound at this place, also between two samples; after the last one comes the first one again. */
    float at(double position) {
        int i = (int) position;
        float part = (float) (position - i);
        int next = i + 1 < data.length ? i + 1 : 0;
        return (data[i] * (1 - part) + data[next] * part) / 32768f * gain;
    }
}
