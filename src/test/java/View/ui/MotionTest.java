package View.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers behind two small movements: the shake of a field with a mistake, and the gliding list. */
class MotionTest {

    @Test
    void theShakeStartsAndEndsInPlace() {
        assertEquals(0, Shake.offset(0));
        assertEquals(0, Shake.offset(1));
    }

    @Test
    void theShakeGoesBothWaysAndGetsSmaller() {
        assertTrue(Shake.offset(0.125) > 0);
        assertTrue(Shake.offset(0.375) < 0);
        assertTrue(Math.abs(Shake.offset(0.875)) < Math.abs(Shake.offset(0.125)));
        for (double t = 0; t <= 1; t += 0.01) {
            assertTrue(Math.abs(Shake.offset(t)) <= 6, "at " + t);
        }
    }

    @Test
    void oneNotchOfTheWheelMovesTheListOneStep() {
        assertEquals(100 + SmoothScroll.STEP, SmoothScroll.aim(100, 1, 1000), 1e-9);
        assertEquals(100 - SmoothScroll.STEP, SmoothScroll.aim(100, -1, 1000), 1e-9);
        assertEquals(100 + SmoothScroll.STEP / 4.0, SmoothScroll.aim(100, 0.25, 1000), 1e-9);
    }

    @Test
    void theListNeverGoesPastItsEnds() {
        assertEquals(0, SmoothScroll.aim(20, -3, 1000), 1e-9);
        assertEquals(1000, SmoothScroll.aim(990, 2, 1000), 1e-9);
        // a list that fits in its window has nowhere to go
        assertEquals(0, SmoothScroll.aim(0, 1, 0), 1e-9);
        assertEquals(0, SmoothScroll.aim(0, 1, -40), 1e-9);
    }
}
