package View.game;

import Model.PlayerColor;
import View.ui.Movie;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HuntCutInTest {
    @Test
    void everyPictureAndSoundIsThere() {
        for (HuntCutIn.Scene scene : HuntCutIn.Scene.values()) {
            assertNotNull(getClass().getResource(scene.picturesPath()), scene.name());
        }
        for (String clip : HuntCutIn.clips()) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }

    @Test
    void theFilmsCanBeRead() throws InterruptedException {
        for (HuntCutIn.Scene scene : HuntCutIn.Scene.values()) {
            Movie movie = new Movie(scene.picturesPath());
            for (int i = 0; i < 200 && !movie.isReady(); i++) {
                Thread.sleep(20);
            }
            assertTrue(movie.isReady() && !movie.isBroken(), scene.name());
            movie.close();
        }
    }

    @Test
    void skippingGoesOnWithTheHuntOnce() {
        for (HuntCutIn.Scene which : HuntCutIn.Scene.values()) {
            HuntCutIn scene = new HuntCutIn();
            scene.setSize(400, 250);
            AtomicInteger done = new AtomicInteger();
            scene.play(which, PlayerColor.GREEN, done::incrementAndGet);
            scene.paint(new BufferedImage(400, 250, BufferedImage.TYPE_INT_RGB).createGraphics());
            scene.skip();
            scene.skip();
            assertEquals(1, done.get());
            assertFalse(scene.isOpen());
            assertFalse(scene.isVisible());
        }
    }

    @Test
    void leavingTheHuntForgetsWhatComesAfterTheScene() {
        HuntCutIn scene = new HuntCutIn();
        AtomicInteger done = new AtomicInteger();
        scene.play(HuntCutIn.Scene.BITE, PlayerColor.RED, done::incrementAndGet);
        boolean played = scene.isOpen();
        scene.close();
        scene.skip();
        assertEquals(played ? 0 : 1, done.get()); // without effects there is no scene and the hunt goes on at once
    }
}
