package View.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.swing.SwingUtilities;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The clock of the animations follows the screen, and only while something quick moves. */
class FrameClockTest {

    @ParameterizedTest(name = "a {0} Hz screen gets {1} ticks a second")
    @CsvSource({"0, 60", "50, 60", "59, 60", "60, 60", "75, 75", "90, 90", "120, 120", "144, 144",
            "145, 72", "165, 82", "240, 120", "360, 120"})
    void theRateFitsTheScreen(int hertz, int ticks) {
        assertEquals(ticks, FrameClock.rateFor(hertz));
    }

    @Test
    void aStoppedClockIsNotCalledAnyMore() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        FrameClock[] clock = new FrameClock[1];
        SwingUtilities.invokeAndWait(() -> {
            clock[0] = new FrameClock(calls::incrementAndGet);
            clock[0].setQuick(true);
            clock[0].start();
        });
        waitFor(calls);
        int[] before = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            clock[0].setQuick(false);
            clock[0].stop();
            before[0] = calls.get();
        });
        Thread.sleep(100);
        assertFalse(clock[0].isRunning());
        assertEquals(before[0], calls.get());
    }

    @Test
    void theClockGoesOnWhenItsSpeedChanges() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        FrameClock[] clock = new FrameClock[1];
        SwingUtilities.invokeAndWait(() -> {
            clock[0] = new FrameClock(calls::incrementAndGet);
            clock[0].start();
            clock[0].setQuick(true);
        });
        waitFor(calls);
        SwingUtilities.invokeAndWait(() -> clock[0].setQuick(false));
        calls.set(0);
        waitFor(calls);
        assertTrue(clock[0].isRunning());
        SwingUtilities.invokeAndWait(clock[0]::stop);
    }

    private static void waitFor(AtomicInteger calls) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (calls.get() < 3 && System.nanoTime() < end) {
            Thread.sleep(5);
        }
        assertTrue(calls.get() >= 3, "the clock stands still");
    }
}
