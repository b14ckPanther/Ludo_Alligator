package View.ui;

import javax.swing.SwingUtilities;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Calls an action on the event thread a steady number of times a second,
 * for an animation. A Swing Timer waits its delay after each tick, so 16 ms
 * gives about 50 frames a second; this one keeps to the rate it was given.
 * When the event thread is busy the frames are not piled up: a tick is
 * skipped while the one before has not run yet. The action should work out
 * its frame from the clock (System.nanoTime), so a skipped tick doesn't
 * slow the animation down.
 */
public final class FrameClock {
    private static final ScheduledExecutorService TICKER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "frame-clock");
        t.setDaemon(true);
        return t;
    });

    private final Runnable action;
    private final AtomicBoolean waiting = new AtomicBoolean();
    private ScheduledFuture<?> ticks;
    private int fps;

    public FrameClock(int fps, Runnable action) {
        this.fps = fps;
        this.action = action;
    }

    /** Frames a second; takes effect at the next start. */
    public void setFps(int fps) {
        this.fps = fps;
    }

    public boolean isRunning() {
        return ticks != null;
    }

    public void start() {
        if (ticks != null) {
            return;
        }
        long period = 1_000_000_000L / Math.max(1, fps);
        ticks = TICKER.scheduleAtFixedRate(() -> {
            if (waiting.compareAndSet(false, true)) {
                SwingUtilities.invokeLater(() -> {
                    waiting.set(false);
                    if (ticks != null) {
                        action.run();
                    }
                });
            }
        }, period, period, TimeUnit.NANOSECONDS);
    }

    public void stop() {
        if (ticks != null) {
            ticks.cancel(false);
            ticks = null;
        }
    }
}
