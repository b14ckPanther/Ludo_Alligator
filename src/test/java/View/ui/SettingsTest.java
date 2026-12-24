package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The options: what they are the first time, that they are kept, and what Low quality changes. */
class SettingsTest {
    private static final String NODE = "/ludo-alligator-tests/settings";
    private String before;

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
        Anim.setReducedMotion(false);
    }

    @Test
    void theFirstRunIsFullscreenWithHighGraphicsAndFullMotion() {
        assertEquals(Settings.Window.FULLSCREEN, Settings.window());
        assertEquals(Settings.Graphics.HIGH, Settings.graphics());
        assertEquals(Settings.Motion.FULL, Settings.motion());
        assertFalse(Quality.low());
    }

    @Test
    void theClassicBoardIsTheFirstOneAndTheChoiceIsKept() {
        assertEquals(Settings.Board.CLASSIC, Settings.board());
        Settings.setBoard(Settings.Board.DAMASCUS);
        Settings.reload();
        assertEquals(Settings.Board.DAMASCUS, Settings.board());
    }

    @Test
    void theChoicesAreKeptForTheNextRun() {
        Settings.setWindow(Settings.Window.WINDOWED);
        Settings.setGraphics(Settings.Graphics.LOW);
        Settings.setMotion(Settings.Motion.REDUCED);
        assertEquals(Settings.Window.WINDOWED, Settings.window()); // a window for this run
        Settings.reload(); // as if the game was opened again
        assertEquals(Settings.Window.FULLSCREEN, Settings.window()); // every start is fullscreen
        assertEquals(Settings.Graphics.LOW, Settings.graphics());
        assertEquals(Settings.Motion.REDUCED, Settings.motion());
        assertNull(Settings.node().get("window", null));
    }

    @Test
    void aBrokenStoredValueFallsBackToTheDefault() {
        Settings.node().put("window", "SIDEWAYS");
        Settings.node().put("graphics", "");
        Settings.reload();
        assertEquals(Settings.Window.FULLSCREEN, Settings.window());
        assertEquals(Settings.Graphics.HIGH, Settings.graphics());
    }

    @Test
    void listenersHearAChangeOnlyWhenSomethingChanged() {
        AtomicInteger heard = new AtomicInteger();
        Runnable listener = heard::incrementAndGet;
        Settings.onChange(listener);
        try {
            Settings.setGraphics(Settings.Graphics.LOW);
            Settings.setGraphics(Settings.Graphics.LOW);
            Settings.setWindow(Settings.Window.FULLSCREEN); // already fullscreen
            assertEquals(1, heard.get());
        } finally {
            Settings.removeListener(listener);
        }
    }

    @Test
    void lowGraphicsTurnsOffTheExtrasAtOnce() {
        assertTrue(Quality.glass());
        assertTrue(Quality.particles());
        Settings.setGraphics(Settings.Graphics.LOW);
        assertTrue(Quality.low());
        assertTrue(Quality.still());
        assertFalse(Quality.glass());
        assertFalse(Quality.particles());
        Settings.setGraphics(Settings.Graphics.HIGH);
        assertFalse(Quality.still());
    }

    @Test
    void reducedAnimationsIsTheSameSwitchAsReducedMotion() {
        Settings.setMotion(Settings.Motion.REDUCED);
        assertTrue(Anim.reducedMotion());
        assertTrue(Quality.still());
        assertTrue(Quality.glass(), "reduced motion alone keeps the glass");
        Settings.setMotion(Settings.Motion.FULL);
        assertFalse(Anim.reducedMotion());
    }

    @Test
    void longAnimationsAreShorterInLowQuality() {
        assertEquals(900, Quality.duration(900, false, false));
        assertEquals(Quality.LOW_LONGEST, Quality.duration(900, true, false));
        assertEquals(120, Quality.duration(120, true, false), "short ones stay as they are");
        assertEquals(Quality.REDUCED_LONGEST, Quality.duration(900, false, true));
        assertEquals(Quality.REDUCED_LONGEST, Quality.duration(900, true, true));
    }
}
