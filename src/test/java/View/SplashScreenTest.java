package View;

import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.event.KeyEvent;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The keys while the film of the loading screen plays. */
class SplashScreenTest {
    private final SplashScreen splash = new SplashScreen();

    private boolean send(int id, int code, int modifiers) {
        return splash.key(new KeyEvent(new JPanel(), id, System.currentTimeMillis(), modifiers, code,
                KeyEvent.CHAR_UNDEFINED));
    }

    @Test
    void spaceBeforeTheMenuIsReadyIsRemembered() throws Exception {
        Thread.sleep(350);
        assertTrue(send(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE, 0), "the menu under the film must not get it");
        assertTrue(splash.isSkipped());
    }

    @Test
    void spaceHeldSinceTheIntroDoesNotSkipTheFilmToo() throws Exception {
        send(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE, 0);
        Thread.sleep(350);
        send(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE, 0);
        assertFalse(splash.isSkipped());
        send(KeyEvent.KEY_RELEASED, KeyEvent.VK_SPACE, 0);
        send(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE, 0);
        assertTrue(splash.isSkipped());
    }

    @Test
    void fullScreenAndQuitKeysStillWork() {
        assertFalse(send(KeyEvent.KEY_PRESSED, KeyEvent.VK_F11, 0));
        assertFalse(send(KeyEvent.KEY_PRESSED, KeyEvent.VK_Q, KeyEvent.META_DOWN_MASK));
        assertFalse(splash.isSkipped());
    }
}
