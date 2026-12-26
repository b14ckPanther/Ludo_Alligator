package View;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.swing.JPanel;
import java.awt.event.KeyEvent;
import java.io.DataInputStream;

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

    @Test
    void theSoundIsALittleLongerThanTheFilm() throws Exception {
        int fps;
        int pictures;
        try (DataInputStream film = new DataInputStream(getClass().getResourceAsStream("/damascus/movies/attack.reel"))) {
            fps = film.readInt();
            pictures = film.readInt();
        }
        try (AudioInputStream sound = AudioSystem.getAudioInputStream(
                getClass().getResource("/sounds/" + SplashScreen.SOUND + ".wav"))) {
            double heard = sound.getFrameLength() / sound.getFormat().getFrameRate();
            double seen = pictures / (double) fps;
            assertTrue(heard > seen && heard < seen + 1, heard + " s of sound for " + seen + " s of film");
        }
    }
}
