package View.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The long music: it is in the jar, long enough, and goes round without a click. */
class TrackTest {
    private static final String[] ALL = {"music", "score/begin", "score/battle", "score/podium", "hunt/calm", "hunt/fury"};

    @Test
    void everyMusicIsInTheJar() {
        for (String name : ALL) {
            assertNotNull(Track.read(name, 1), name);
        }
        assertNull(Track.read("score/no-such-music", 1));
    }

    @Test
    void theNewMusicIsLongSoItDoesNotComeBackEveryMinute() {
        for (String name : new String[]{"music", "score/begin", "score/battle", "score/podium"}) {
            Track track = Track.read(name, 1);
            assertTrue(track.length() / track.rate() > 80, name);
        }
    }

    @Test
    void theNewMusicGoesRoundWithoutAClick() {
        for (String name : new String[]{"music", "score/begin", "score/battle", "score/podium"}) {
            Track track = Track.read(name, 1);
            int second = (int) track.rate();
            double steepest = 0;
            for (int i = 1; i < second; i++) {
                steepest = Math.max(steepest, Math.abs(track.at(i) - track.at(i - 1)));
            }
            // a click is a jump that is bigger than the steps inside of the music next to it
            assertTrue(Math.abs(track.at(0) - track.at(track.length() - 1)) <= steepest, name);
        }
    }

    @Test
    void theGameBeginsSmallAndTheBattleIsLouder() {
        assertTrue(level(Track.read("score/begin", 1), 20) * 1.4 < level(Track.read("score/battle", 1), 20));
    }

    private static double level(Track track, int seconds) {
        double sum = 0;
        int n = (int) (seconds * track.rate());
        for (int i = 0; i < n; i++) {
            sum += track.at(i) * track.at(i);
        }
        return Math.sqrt(sum / n);
    }

    @Test
    void betweenTwoSamplesIsTheirMiddleAndTheEndGoesOverToTheBeginning() {
        Track track = Track.of(new float[]{0f, 0.5f, 1f}, 10);
        assertEquals(3, track.length());
        assertEquals(0.25, track.at(0.5), 0.001);
        assertEquals(0.5, track.at(2.5), 0.001);
    }
}
