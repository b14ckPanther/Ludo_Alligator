package View.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The recorded sounds and music are in the jar and can be read (US-20). */
class SfxSampleTest {
    private static final int RATE = 44_100;

    @Test
    void everyRecordedSoundIsInTheJar() {
        for (String name : new String[]{"dice", "capture", "question", "correct", "wrong", "home", "win", "music"}) {
            assertNotNull(Sfx.sample(name, 1f), name + ".wav is missing or can't be read");
        }
    }

    @Test
    void soundsAreTurnedToOurRate() {
        float[] dice = Sfx.sample("dice", 1f);
        // the dice file is a little under one second long
        assertTrue(dice.length > RATE * 0.8 && dice.length < RATE * 1.1, "length " + dice.length);
    }

    @Test
    void theMusicIsLongEnoughToLoop() {
        assertTrue(Sfx.sample("music", 1f).length > RATE * 60);
    }

    @Test
    void aMissingFileGivesNothing() {
        assertNull(Sfx.sample("no-such-sound", 1f));
    }

    @Test
    void resamplingDoublesTheSamplesFromHalfTheRate() {
        float[] half = new float[1000];
        assertEquals(1998, Sfx.resample(half, RATE / 2f).length);
    }

    @Test
    void ourOwnRateIsLeftAsItIs() {
        float[] same = {0f, 0.5f, 1f};
        assertEquals(same, Sfx.resample(same, RATE));
    }

    @Test
    void samplesStayBetweenMinusOneAndOne() {
        for (float v : Sfx.sample("capture", 1f)) {
            assertTrue(v >= -1f && v <= 1f);
        }
    }

    @Test
    void volumeStartsAtHalfAndStaysBetweenZeroAndOne() {
        assertEquals(0.5f, Sfx.DEFAULT_VOLUME);
        assertEquals(0f, Sfx.clamp(-2f));
        assertEquals(1f, Sfx.clamp(7f));
        assertEquals(0.3f, Sfx.clamp(0.3f));
        assertEquals(Sfx.DEFAULT_VOLUME, Sfx.clamp(Float.NaN));
    }
}
