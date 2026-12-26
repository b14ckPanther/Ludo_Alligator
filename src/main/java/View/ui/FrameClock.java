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
 * The one clock of the animations: it calls everything that listens, on the
 * event thread, all in the same go. So everything that moves asks to be
 * repainted at the same moment and Swing paints it as one frame.
 *
 * <p>Calm things (lanterns, a moving room) get 60 frames a second. While
 * something quick moves, like a piece, a die or the camera, the clock goes as
 * fast as the screen shows, up to 144, and the calm things get every second
 * tick. So quick movement is smooth on a 120 Hz screen, and the processor
 * rests when the board is quiet.
 *
 * <p>A Swing Timer waits its delay after each tick, which gives about 50
 * frames a second; this clock keeps to the rate. When the event thread is
 * busy, ticks are not piled up: one is skipped while the one before has not
 * run yet. Listeners work out their frame from System.nanoTime, so a skipped
 * tick doesn't slow anything down. The clock stops when nobody listens.
 */
public final class FrameClock {
    /** The rate of calm things, and of everything on a normal screen or a slow computer. */
    public static final int FPS = 60;
    /** No screen gets more than this: nobody sees it, and it costs. */
    static final int MOST = 144;

    private static final ScheduledExecutorService TICKER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "frame-clock");
        t.setDaemon(true);
        return t;
    });
    private static final List<FrameClock> LISTENING = new ArrayList<>();
    private static final AtomicBoolean WAITING = new AtomicBoolean();
    private static ScheduledFuture<?> ticks;
    /** Ticks a second right now, and how many of them make one calm tick. */
    private static int rate = FPS;
    private static int calmEvery = 1;
    private static int count;

    private final Runnable action;
    private boolean running;
    private boolean quick;

    /** A listener of the clock; it starts listening with {@link #start()}. Use from the event thread. */
    public FrameClock(Runnable action) {
        this.action = action;
    }

    public boolean isRunning() {
        return running;
    }

    /** Quick things are called at the rate of the screen, calm ones 60 times a second. */
    public void setQuick(boolean quick) {
        if (this.quick != quick) {
            this.quick = quick;
            if (running) {
                keepRate();
            }
        }
    }

    public void start() {
        if (!running) {
            running = true;
            LISTENING.add(this);
            keepRate();
        }
    }

    public void stop() {
        if (running) {
            running = false;
            LISTENING.remove(this);
            keepRate();
        }
    }

    /** Starts, stops or changes the ticks, by who is listening now. */
    private static void keepRate() {
        if (LISTENING.isEmpty()) {
            if (ticks != null) {
                ticks.cancel(false);
                ticks = null;
            }
            return;
        }
        boolean quickNow = LISTENING.stream().anyMatch(c -> c.quick);
        int wanted = quickNow && !Quality.low() && !AutoGraphics.light() ? rateFor(ScreenRate.hertz()) : FPS;
        if (ticks != null && wanted == rate) {
            return;
        }
        if (ticks != null) {
            ticks.cancel(false);
        }
        rate = wanted;
        calmEvery = Math.max(1, wanted / FPS);
        long period = 1_000_000_000L / wanted;
        ticks = TICKER.scheduleAtFixedRate(FrameClock::post, period, period, TimeUnit.NANOSECONDS);
    }

    /**
     * Ticks a second for a screen that shows {@code hertz} pictures a second: the same number, so every
     * picture is a new one, or an even part of it on a very fast screen. An unknown screen counts as 60.
     */
    static int rateFor(int hertz) {
        int part = 1;
        while (hertz / part > MOST) {
            part++;
        }
        return Math.max(FPS, hertz / part);
    }

    private static void post() {
        if (WAITING.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(FrameClock::tick);
        }
    }

    private static void tick() {
        WAITING.set(false);
        count++;
        boolean calmToo = count % calmEvery == 0;
        for (FrameClock clock : LISTENING.toArray(new FrameClock[0])) {
            if (clock.running && (clock.quick || calmToo)) {
                clock.action.run();
            }
        }
    }
}
