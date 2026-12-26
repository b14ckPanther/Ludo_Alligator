package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Text size, contrast, scenes and tips: at first everything is as it always was, and a choice is kept. */
class LookSettingsTest {
    private static final String NODE = "/ludo-alligator-tests/look";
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
    }

    @Test
    void nothingIsDifferentUntilSomebodyChooses() {
        assertEquals(Settings.TextSize.NORMAL, Settings.textSize());
        assertTrue(Settings.on(Settings.Flag.SCENES));
        assertTrue(Settings.on(Settings.Flag.TRAILER));
        assertTrue(Settings.on(Settings.Flag.SUBTITLES));
        assertTrue(Settings.on(Settings.Flag.TIPS));
        assertFalse(Settings.on(Settings.Flag.HIGH_CONTRAST));
        assertEquals(15f, Theme.ui(500, 15f).getSize2D());
        assertEquals(0xF7ECD8, Theme.CHALK.getRGB() & 0xFFFFFF);
    }

    @Test
    void everySwitchIsKept() {
        for (Settings.Flag flag : Settings.Flag.values()) {
            boolean first = Settings.on(flag);
            Settings.set(flag, !first);
            Settings.reload();
            assertEquals(!first, Settings.on(flag), flag.name());
        }
    }

    @Test
    void largeTextGrowsButTitlesStay() {
        float title = Theme.display(700, 40f).getSize2D();
        Settings.setTextSize(Settings.TextSize.EXTRA);
        Settings.reload();
        assertEquals(Settings.TextSize.EXTRA, Settings.textSize());
        assertEquals(15f * 1.28f, Theme.ui(500, 15f).getSize2D(), 0.01);
        assertEquals(22f, Theme.ui(500, 20f).getSize2D(), 0.01, "it never passes the size of big text");
        assertEquals(30f, Theme.ui(500, 30f).getSize2D(), 0.01);
        assertEquals(title, Theme.display(700, 40f).getSize2D());
    }

    @Test
    void highContrastMakesTheSameColorsBrighterAtOnce() {
        int faint = Theme.CHALK_FAINT.getRed() + Theme.CHALK_FAINT.getGreen() + Theme.CHALK_FAINT.getBlue();
        int line = Theme.LINE.getAlpha();
        Settings.set(Settings.Flag.HIGH_CONTRAST, true);
        assertTrue(Theme.CHALK_FAINT.getRed() + Theme.CHALK_FAINT.getGreen() + Theme.CHALK_FAINT.getBlue() > faint + 150);
        assertTrue(Theme.LINE.getAlpha() > line * 3);
        Settings.set(Settings.Flag.HIGH_CONTRAST, false);
        assertEquals(line, Theme.LINE.getAlpha());
    }

    @Test
    void scenesCanBeTurnedOffAlone() {
        boolean effects = Quality.particles();
        assertEquals(effects, Quality.scenes());
        Settings.set(Settings.Flag.SCENES, false);
        assertFalse(Quality.scenes());
        assertEquals(effects, Quality.particles(), "sparks and confetti stay");
    }

    @Test
    void aTipIsNewOnlyOnceUntilTheyAreForgotten() {
        assertTrue(Settings.firstTime("ROLL"));
        assertFalse(Settings.firstTime("ROLL"));
        assertTrue(Settings.firstTime("MOVE"));
        Settings.forgetTips(List.of("ROLL"));
        assertTrue(Settings.firstTime("ROLL"));
        assertFalse(Settings.firstTime("MOVE"));
    }

    @Test
    void onlyWhatTheMenSayIsAVoice() {
        for (String voice : List.of("lines/red-turn", "films/final", "cutin/blue-taunt", "cutin/green-no")) {
            assertTrue(Sfx.isVoice(voice), voice);
        }
        for (String effect : List.of("cutin/slam", "cutin/slash", "cutin/shatter", "dice")) {
            assertFalse(Sfx.isVoice(effect), effect);
        }
    }
}
