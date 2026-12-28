package View.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The camera moves in, holds and comes back to exactly where it was. */
class CameraTest {

    @Test
    void movesInAndComesBack() {
        Camera camera = new Camera();
        assertTrue(camera.atRest());
        camera.push(100, 50, 1.3, 0.8);
        assertFalse(camera.atRest());
        for (int i = 0; i < 45; i++) {
            camera.update(1 / 60.0);
        }
        assertEquals(1, camera.closeness(), 0.05);
        for (int i = 0; i < 180; i++) {
            camera.update(1 / 60.0);
        }
        assertTrue(camera.atRest());
        assertEquals(0, camera.closeness());
    }

    @Test
    void aLateFrameDoesNotThrowItOut() {
        Camera camera = new Camera();
        camera.push(0, 0, 1.3, 5);
        camera.update(0.1);
        camera.update(0.1);
        camera.update(0.1);
        assertTrue(camera.closeness() > 0.2 && camera.closeness() <= 1);
    }

    @Test
    void restBringsItBackAtOnce() {
        Camera camera = new Camera();
        camera.push(10, 10, 1.3, 5);
        camera.update(0.4);
        assertFalse(camera.atRest());
        camera.rest();
        assertTrue(camera.atRest());
        camera.update(0.4);
        assertTrue(camera.atRest());
    }
}
