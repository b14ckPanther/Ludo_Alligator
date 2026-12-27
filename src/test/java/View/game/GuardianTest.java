package View.game;

import Model.PlayerColor;
import View.ui.Settings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every color has its guardian, and the game goes on after it. */
class GuardianTest {

    @AfterEach
    void backOn() {
        Settings.set(Settings.Flag.GUARDIANS, true);
        Settings.set(Settings.Flag.SCENES, true);
    }

    @Test
    void theOptionTurnsThemOff() {
        assertTrue(Guardian.on());
        Settings.set(Settings.Flag.GUARDIANS, false);
        assertFalse(Guardian.on());
    }

    @Test
    void withoutScenesTheyStayAway() {
        Settings.set(Settings.Flag.SCENES, false);
        assertFalse(Guardian.on());
    }

    @Test
    void everyPictureAndSoundIsThere() {
        for (PlayerColor color : PlayerColor.values()) {
            for (int i = 0; i < Guardian.PICTURES; i++) {
                BufferedImage picture = Guardian.picture(color, i);
                assertEquals(1280, picture.getWidth());
                assertEquals(800, picture.getHeight());
            }
        }
        for (String clip : Guardian.clips(List.of(PlayerColor.values()))) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }

    @Test
    void bothScenesShowTheWholeMovement() {
        assertEquals(0, Guardian.pictureAt(0, false));
        assertEquals(Guardian.PICTURES - 1, Guardian.pictureAt(Guardian.SECONDS, false));
        assertEquals(0, Guardian.pictureAt(0, true));
        assertEquals(Guardian.PICTURES / Guardian.STEP - 1, Guardian.pictureAt(Guardian.BRIEF, true));
    }

    @Test
    void aSkippedSceneGoesOnWithTheGameOnce() {
        Guardian guardian = new Guardian();
        AtomicInteger went = new AtomicInteger();
        guardian.play(PlayerColor.BLUE, false, went::incrementAndGet);
        assertTrue(guardian.isOpen());
        guardian.skip();
        guardian.skip();
        assertFalse(guardian.isOpen());
        assertEquals(1, went.get());
    }

    @Test
    void aClosedSceneForgetsTheGame() {
        Guardian guardian = new Guardian();
        AtomicInteger went = new AtomicInteger();
        guardian.play(PlayerColor.RED, true, went::incrementAndGet);
        guardian.close();
        assertFalse(guardian.isOpen());
        assertEquals(0, went.get());
    }
}
