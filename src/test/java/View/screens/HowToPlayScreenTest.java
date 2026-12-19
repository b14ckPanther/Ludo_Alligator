package View.screens;

import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.event.ActionEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Going through the guide with the keyboard: arrows, Home and End, the number keys, Enter and Esc. */
class HowToPlayScreenTest {
    private static boolean effectsWereOn;
    private int back;
    private int play;

    @BeforeAll
    static void quiet() {
        System.setProperty("java.awt.headless", "true");
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
    }

    @AfterAll
    static void soundBack() {
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    private HowToPlayScreen screen() {
        return new HowToPlayScreen(() -> back++, () -> play++);
    }

    private static void press(HowToPlayScreen screen, String key) {
        screen.getActionMap().get(key).actionPerformed(new ActionEvent(screen, ActionEvent.ACTION_PERFORMED, key));
    }

    @Test
    void opensOnTheFirstChapter() {
        HowToPlayScreen screen = screen();
        assertEquals(GuideChapter.GOAL, screen.chapter());
        assertEquals("Next", screen.nextText());
    }

    @Test
    void arrowsTurnThePageAndStopAtTheEnds() {
        HowToPlayScreen screen = screen();
        press(screen, "LEFT");
        assertEquals(GuideChapter.GOAL, screen.chapter());
        press(screen, "RIGHT");
        press(screen, "RIGHT");
        assertEquals(GuideChapter.CAPTURE, screen.chapter());
        press(screen, "LEFT");
        assertEquals(GuideChapter.TURN, screen.chapter());
        press(screen, "END");
        press(screen, "RIGHT");
        assertEquals(GuideChapter.HELP, screen.chapter());
        press(screen, "HOME");
        assertEquals(GuideChapter.GOAL, screen.chapter());
    }

    @Test
    void numberKeysOpenTheirChapter() {
        HowToPlayScreen screen = screen();
        press(screen, "5");
        assertEquals(GuideChapter.LEVELS, screen.chapter());
        press(screen, "8");
        assertEquals(GuideChapter.HELP, screen.chapter());
    }

    @Test
    void enterGoesOnAndStartsAGameAfterTheLastChapter() {
        HowToPlayScreen screen = screen();
        for (int i = 1; i < GuideChapter.values().length; i++) {
            press(screen, "ENTER");
        }
        assertEquals(GuideChapter.HELP, screen.chapter());
        assertEquals("Play now", screen.nextText());
        assertEquals(0, play);
        press(screen, "ENTER");
        assertEquals(1, play);
        assertEquals(0, back);
    }

    @Test
    void escapeGoesBackToHome() {
        HowToPlayScreen screen = screen();
        press(screen, "ESCAPE");
        assertEquals(1, back);
    }

    @Test
    void withoutAGameToStartTheLastButtonGoesBack() {
        HowToPlayScreen screen = new HowToPlayScreen(() -> back++);
        press(screen, "END");
        assertEquals("Done", screen.nextText());
        press(screen, "ENTER");
        assertEquals(1, back);
    }
}
