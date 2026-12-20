package View.ui;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The one clock of the animations: 60 times a second it calls everything
 * that listens, on the event thread, all in the same go. So everything that
 * moves asks to be repainted at the same moment and Swing paints it as one
 * frame. A Swing Timer waits its delay after each tick, which gives about 50
 * frames a second; this clock keeps to the rate. When the event thread is
 * busy, ticks are not piled up: one is skipped while the one before has not
 * run yet. Listeners work out their frame from System.nanoTime, so a skipped
 * tick doesn't slow anything down. The clock stops when nobody listens.
 */
public final class FrameClock {
    public static final int FPS = 60;

    private static final ScheduledExecutorService TICKER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "frame-clock");
        t.setDaemon(true);
        return t;
    });
    private static final List<FrameClock> LISTENING = new ArrayList<>();
    private static final AtomicBoolean WAITING = new AtomicBoolean();
    private static ScheduledFuture<?> ticks;

    private final Runnable action;
    private boolean running;

    /** A listener of the clock; it starts listening with {@link #start()}. Use from the event thread. */
    public FrameClock(Runnable action) {
        this.action = action;
    }

    public boolean isRunning() {
        return running;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        LISTENING.add(this);
        if (ticks == null) {
            long period = 1_000_000_000L / FPS;
            ticks = TICKER.scheduleAtFixedRate(FrameClock::post, period, period, TimeUnit.NANOSECONDS);
        }
    }

    public void stop() {
        if (!running) {
            return;
        }
        running = false;
        LISTENING.remove(this);
        if (LISTENING.isEmpty() && ticks != null) {
            ticks.cancel(false);
            ticks = null;
        }
    }

    private static void post() {
        if (WAITING.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(FrameClock::tick);
        }
    }

    private static void tick() {
        WAITING.set(false);
        for (FrameClock clock : LISTENING.toArray(new FrameClock[0])) {
            if (clock.running) {
                clock.action.run();
            }
        }
    }
}
