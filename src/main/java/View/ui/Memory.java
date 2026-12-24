package View.ui;

import com.sun.management.HotSpotDiagnosticMXBean;

import java.lang.management.ManagementFactory;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Asks Java to give memory it doesn't need back to the computer while the game
 * runs. Without this it keeps everything it ever took. The game is started with
 * a double click on the jar, so there is no command line for these settings.
 */
public final class Memory {
    /** How often Java may look for memory to give back, in milliseconds, if nothing else made it look. */
    private static final int LOOK_EVERY = 10_000;

    private static final ScheduledExecutorService CLEANER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "memory");
        t.setDaemon(true);
        return t;
    });
    private static ScheduledFuture<?> next;

    private Memory() { }

    /**
     * Throws away what is not used any more, a moment from now. Call it after big
     * pictures were let go: Java alone waits until its memory is nearly full, and
     * by then half of it is old pictures. Asking again before it ran moves it back,
     * so several calls clean up once.
     */
    public static synchronized ScheduledFuture<?> tidy(int millis) {
        if (next != null) {
            next.cancel(false);
        }
        next = CLEANER.schedule(System::gc, millis, TimeUnit.MILLISECONDS);
        return next;
    }

    /** Call once at the start. A Java that doesn't know a setting goes on without it. */
    public static void giveBack() {
        set("MinHeapFreeRatio", 10);
        set("MaxHeapFreeRatio", 25);
        set("G1PeriodicGCInterval", LOOK_EVERY);
    }

    private static void set(String option, int value) {
        try {
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).setVMOption(option, String.valueOf(value));
        } catch (RuntimeException | LinkageError e) {
            // only saves memory, so the game runs without it too
        }
    }
}
