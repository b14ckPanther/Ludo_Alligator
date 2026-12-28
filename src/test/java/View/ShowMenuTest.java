package View;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShowMenuTest {
    private final List<ShowMenu.Moment> picked = new ArrayList<>();
    private final ShowMenu menu = new ShowMenu(picked::add);

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @AfterEach
    void closed() {
        menu.close();
    }

    private boolean press(int code, int modifiers) {
        return menu.dispatchKeyEvent(new KeyEvent(menu, KeyEvent.KEY_PRESSED, 0, modifiers, code, KeyEvent.CHAR_UNDEFINED));
    }

    @Test
    void aNumberPicksItsMomentAndCloses() {
        for (int i = 0; i < ShowMenu.Moment.values().length; i++) {
            menu.open();
            assertTrue(press((i % 2 == 0 ? KeyEvent.VK_1 : KeyEvent.VK_NUMPAD1) + i, 0));
            assertFalse(menu.isVisible());
        }
        assertEquals(List.of(ShowMenu.Moment.values()), picked);
    }

    /** Space must not roll the dice under the open list, but Cmd+J and Cmd+Q still reach the window. */
    @Test
    void otherKeysStayAwayFromTheGame() {
        menu.open();
        assertTrue(press(KeyEvent.VK_SPACE, 0));
        assertTrue(press(KeyEvent.VK_0, 0));
        assertFalse(press(KeyEvent.VK_1, InputEvent.META_DOWN_MASK));
        assertTrue(menu.isVisible());
        assertTrue(press(KeyEvent.VK_ESCAPE, 0));
        assertFalse(menu.isVisible());
        assertTrue(picked.isEmpty());
    }

    /** There is no number for the tenth, so it has a letter. */
    @Test
    void theThousandGamesHaveALetter() {
        menu.open();
        assertTrue(press(KeyEvent.VK_T, 0));
        assertEquals(List.of(ShowMenu.Moment.THOUSAND), picked);
        assertFalse(menu.isVisible());
    }
}
