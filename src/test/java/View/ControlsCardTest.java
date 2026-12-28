package View;

import View.ShowMenu.Extra;
import View.ui.Settings;
import View.ui.Theme;
import View.ui.Words;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The letters of the show menu and the card with the controls. */
class ControlsCardTest {
    private final List<Extra> picked = new ArrayList<>();
    private final ShowMenu menu = new ShowMenu(moment -> { }, picked::add);
    private final ControlsCard card = new ControlsCard();

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @AfterEach
    void closed() {
        menu.close();
        card.close();
        Settings.setLanguage(Settings.Language.ENGLISH);
    }

    private static boolean press(KeyCard on, int code) {
        return on.dispatchKeyEvent(new KeyEvent(on, KeyEvent.KEY_PRESSED, 0, 0, code, KeyEvent.CHAR_UNDEFINED));
    }

    @Test
    void everyLetterPicksItsMoment() {
        for (int code : new int[]{KeyEvent.VK_A, KeyEvent.VK_B, KeyEvent.VK_C, KeyEvent.VK_D, KeyEvent.VK_E, KeyEvent.VK_F,
                KeyEvent.VK_G, KeyEvent.VK_I, KeyEvent.VK_J, KeyEvent.VK_K}) {
            menu.open();
            assertTrue(press(menu, code));
            assertFalse(menu.isVisible());
        }
        assertEquals(List.of(Extra.values()), picked);
    }

    /** F5 and the other keys that mean nothing here pick nothing. */
    @Test
    void theFunctionKeysPickNothing() {
        menu.open();
        for (int code = KeyEvent.VK_F1; code <= KeyEvent.VK_F12; code++) {
            press(menu, code);
        }
        assertTrue(menu.isVisible());
        assertTrue(picked.isEmpty());
    }

    @Test
    void hGoesFromTheMenuToTheControls() {
        menu.onControls(card::open);
        menu.open();
        press(menu, KeyEvent.VK_H);
        assertFalse(menu.isVisible());
        assertTrue(card.isVisible());
        assertTrue(press(card, KeyEvent.VK_SPACE), "the dice stay where they are");
        assertTrue(card.isVisible());
        press(card, KeyEvent.VK_H);
        assertFalse(card.isVisible());
    }

    @Test
    void theBreakEndsOnce() {
        int[] ended = {0};
        card.open();
        card.whenClosed(() -> ended[0]++);
        press(card, KeyEvent.VK_ESCAPE);
        card.close();
        assertEquals(1, ended[0]);
    }

    /** Right to left the numbers are on the right side, for the mouse too. */
    @Test
    void theSidesChangeWithTheLanguage() {
        menu.setSize(1120, 700);
        int right = menu.rowAt(700, 200);
        int left = menu.rowAt(420, 200);
        assertEquals(10, right - left);
        Settings.setLanguage(Settings.Language.HEBREW);
        assertEquals(right, menu.rowAt(420, 200));
        assertEquals(left, menu.rowAt(700, 200));
    }

    /** Both cards fit in the smallest window. */
    @Test
    void bothFitInTheSmallestWindow() {
        for (KeyCard one : List.of(menu, card)) {
            one.setSize(1120, 700);
            assertTrue(one.left() >= 0 && one.top() >= 0, one.getClass().getSimpleName());
        }
    }

    /** Every text of the cards is there in the other languages. */
    @Test
    void everyTextIsTranslated() {
        Settings.setLanguage(Settings.Language.ARABIC);
        List<ControlsCard.Line> all = new ArrayList<>(ControlsCard.MOUSE);
        all.addAll(ControlsCard.GAME);
        all.addAll(ControlsCard.anywhere());
        for (ControlsCard.Line line : all) {
            assertFalse(Words.say(line.text()).equals(line.text()), line.text());
        }
        BufferedImage picture = new BufferedImage(1120, 700, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setFont(Theme.ui(600, 15f));
        card.setSize(1120, 700);
        card.paint(g);
        g.dispose();
        assertTrue(picture.getRGB(560, 40) != 0);
    }
}
