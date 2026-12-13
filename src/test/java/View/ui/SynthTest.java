package View.ui;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The sounds made in code (US-20): right length, no clicks at the ends, never too loud. */
class SynthTest {
    private static final int RATE = 44_100;

    private static float peak(float[] s) {
        float max = 0;
        for (float v : s) {
            max = Math.max(max, Math.abs(v));
        }
        return max;
    }

    @Test
    void toneHasTheAskedLength() {
        assertEquals(RATE / 2, Synth.tone(RATE, 440, 0.5, 0.01, 0.1, 0.5, 0).length);
    }

    @Test
    void toneStartsAndEndsSilent() {
        float[] t = Synth.tone(RATE, 440, 0.5, 0.01, 0.1, 0.5, 0);
        assertEquals(0f, t[0], 1e-6);
        assertTrue(Math.abs(t[t.length - 1]) < 0.01, "a sound that stops loud makes a click");
    }

    @Test
    void toneStaysUnderItsGain() {
        assertTrue(peak(Synth.tone(RATE, 440, 0.3, 0.01, 0.1, 0.4, 0)) <= 0.4f + 1e-6);
    }

    @Test
    void bellFadesOut() {
        float[] b = Synth.bell(RATE, 880, 0.5, 0.3, 2.0);
        float[] start = java.util.Arrays.copyOfRange(b, 0, RATE / 20);
        float[] end = java.util.Arrays.copyOfRange(b, b.length - RATE / 20, b.length);
        assertTrue(peak(end) < peak(start) / 10);
    }

    @Test
    void sameSeedSameKnock() {
        assertArrayEquals(Synth.knock(RATE, new Random(3), 400, 0.5), Synth.knock(RATE, new Random(3), 400, 0.5));
    }

    @Test
    void concatPutsPartsOneAfterTheOther() {
        float[] joined = Synth.concat(new float[]{1, 2}, new float[]{3});
        assertArrayEquals(new float[]{1, 2, 3}, joined);
    }

    @Test
    void mixIsAsLongAsTheLongestPartAndAddsThem() {
        float[] mixed = Synth.mix(new float[]{1, 1, 1}, new float[]{0.5f});
        assertArrayEquals(new float[]{1.5f, 1, 1}, mixed);
    }

    @Test
    void addAtStopsAtTheEnd() {
        float[] out = new float[3];
        Synth.addAt(out, new float[]{1, 1, 1}, 2);
        assertArrayEquals(new float[]{0, 0, 1}, out);
    }

    @Test
    void delayedStartsWithSilence() {
        float[] d = Synth.delayed(RATE, new float[]{1}, 0.5);
        assertEquals(RATE / 2 + 1, d.length);
        assertEquals(1f, d[d.length - 1]);
        assertEquals(0f, d[0]);
    }

    @Test
    void arpeggioFitsEveryNote() {
        double gap = 0.1;
        double tail = 0.4;
        float[] a = Synth.arpeggio(RATE, new double[]{440, 550, 660}, gap, tail, 0.3);
        assertEquals((int) (RATE * (gap * 3 + tail)), a.length);
    }

    @Test
    void musicIsThirtyTwoSecondsAndQuiet() {
        float[] m = Synth.ambientScore(RATE);
        assertEquals(RATE * 32, m.length);
        assertTrue(peak(m) < 1f, "the music must not clip");
    }
}
