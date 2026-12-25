package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Graphics Auto: when a computer counts as slow, what changes then, and that it is remembered. */
class AutoGraphicsTest {
    private static final String NODE = "/ludo-alligator-tests/auto";
    private String before;
    private long now = 5_000_000_000L;

    @BeforeEach
    void freshPlace() throws Exception {
        before = System.getProperty("ludo.prefs");
        System.setProperty("ludo.prefs", NODE);
        Preferences.userRoot().node(NODE).clear();
        Settings.reload();
    }

    @AfterEach
    void cleanUp() throws Exception {
        Preferences.userRoot().node(NODE).removeNode();
        if (before == null) {
            System.clearProperty("ludo.prefs");
        } else {
            System.setProperty("ludo.prefs", before);
        }
        Settings.reload();
    }

    private SpeedCheck.Result run(SpeedCheck check, double seconds, int fps) {
        SpeedCheck.Result result = SpeedCheck.Result.MEASURING;
        for (int i = 0; i < seconds * fps; i++) {
            now += 1_000_000_000L / fps;
            result = check.frame(now);
        }
        return result;
    }

    private void menu(double seconds, int fps) {
        for (int i = 0; i < seconds * fps; i++) {
            now += 1_000_000_000L / fps;
            AutoGraphics.frame(now);
        }
    }

    @Test
    void sixtyFramesAreSmoothAndTwentyAreSlow() {
        assertEquals(SpeedCheck.Result.SMOOTH, run(new SpeedCheck(), 4, 60));
        assertEquals(SpeedCheck.Result.SLOW, run(new SpeedCheck(), 4, 20));
        assertEquals(SpeedCheck.Result.SLOW, run(new SpeedCheck(), 6, 3), "a very slow one too");
    }

    @Test
    void aSlowStartOrOneBadSecondIsNotASlowComputer() {
        SpeedCheck warm = new SpeedCheck();
        run(warm, 0.9, 10);
        assertEquals(SpeedCheck.Result.SMOOTH, run(warm, 3, 60));
        SpeedCheck busy = new SpeedCheck();
        run(busy, 1.05, 60);
        run(busy, 0.9, 20);
        assertEquals(SpeedCheck.Result.SMOOTH, run(busy, 3, 60));
    }

    @Test
    void aBreakStartsTheMeasureAgain() {
        SpeedCheck check = new SpeedCheck();
        assertEquals(SpeedCheck.Result.MEASURING, run(check, 2.5, 20));
        now += 10_000_000_000L; // the computer slept
        assertEquals(SpeedCheck.Result.MEASURING, run(check, 1.5, 20));
        assertEquals(SpeedCheck.Result.SMOOTH, run(check, 3, 60));
    }

    @Test
    void onASlowComputerOnlyTheRoomsStandStill() {
        AtomicInteger told = new AtomicInteger();
        Runnable listener = told::incrementAndGet;
        Settings.onChange(listener);
        try {
            menu(6, 20);
        } finally {
            Settings.removeListener(listener);
        }
        assertEquals(1, told.get());
        assertTrue(Quality.roomsStill());
        assertTrue(Quality.particles(), "the scenes, the films and the sparks stay");
        assertTrue(Quality.glass());
        assertFalse(Quality.still());
        assertEquals(900, Quality.duration(900));
        Settings.reload(); // as if the game was opened again
        assertTrue(Quality.roomsStill(), "remembered for the next start");
    }

    @Test
    void onAFastComputerNothingChanges() {
        menu(6, 60);
        assertFalse(Quality.roomsStill());
        Settings.reload();
        assertFalse(Quality.roomsStill());
    }

    @Test
    void thePlayersOwnChoiceIsNeverChanged() {
        Settings.setGraphics(Settings.Graphics.HIGH);
        menu(6, 20);
        assertFalse(Quality.roomsStill());
        assertEquals(Settings.Graphics.HIGH, Settings.graphics());
    }

    @Test
    void choosingAutoAgainMeasuresAgain() {
        menu(6, 20);
        Settings.setGraphics(Settings.Graphics.HIGH);
        assertFalse(Quality.roomsStill());
        Settings.setGraphics(Settings.Graphics.AUTO);
        assertFalse(Quality.roomsStill());
        menu(6, 20);
        assertTrue(Quality.roomsStill());
    }

    @Test
    void framesUnderTheLoadingScreenDoNotCount() {
        AutoGraphics.hold(true);
        menu(6, 20);
        assertFalse(Quality.roomsStill());
        AutoGraphics.hold(false);
        menu(6, 60);
        assertFalse(Quality.roomsStill());
    }
}
