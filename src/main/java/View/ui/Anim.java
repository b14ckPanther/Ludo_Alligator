package View.ui;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.DoubleConsumer;

/**
 * Small helper for animations. All animations run on the {@link FrameClock}
 * at the rate of the screen, in the same frame as everything else that moves;
 * it stops when nothing is animating.
 */
public final class Anim {
    /** Read and changed at the same time when an animation begins on another thread than the clock's. */
    private static final List<Tween> ACTIVE = new CopyOnWriteArrayList<>();
    private static final FrameClock TIMER = new FrameClock(Anim::tick);
    private static boolean reducedMotion = Settings.motion() == Settings.Motion.REDUCED;

    /** When the animations were stopped, or 0; and how long they stood still so far. */
    private static long heldAt;
    private static long lost;

    private Anim() { }

    public static boolean reducedMotion() { return reducedMotion; }

    public static void setReducedMotion(boolean value) { reducedMotion = value; }

    /** Calls update with t going from 0 to 1 during the given time, then calls done. */
    public static Tween run(int millis, Ease ease, DoubleConsumer update, Runnable done) {
        return start(Quality.duration(millis), ease, update, done, true);
    }

    private static Tween start(int millis, Ease ease, DoubleConsumer update, Runnable done, boolean moves) {
        Tween t = new Tween(millis, ease, update, done, moves);
        ACTIVE.add(t);
        update.accept(0);
        keepRate();
        return t;
    }

    public static Tween run(int millis, Ease ease, DoubleConsumer update) {
        return run(millis, ease, update, null);
    }

    /** Runs done after a delay. */
    public static Tween delay(int millis, Runnable done) {
        // Low graphics shortens animations, not waits (the computer still takes its time)
        return start(reducedMotion ? Math.min(millis, Quality.REDUCED_LONGEST) : millis, Ease.LINEAR, t -> { }, done,
                false);
    }

    /** While held, everything that moves by this clock stands still, and then goes on from there. */
    public static void hold(boolean on) {
        if (on == (heldAt != 0)) {
            return;
        }
        long now = System.nanoTime();
        if (on) {
            heldAt = now;
        } else {
            lost += now - heldAt;
            heldAt = 0;
        }
    }

    /** The time of this clock in milliseconds: it stands still while the animations are held. */
    public static double millis() {
        return now() / 1e6;
    }

    private static long now() {
        return (heldAt != 0 ? heldAt : System.nanoTime()) - lost;
    }

    private static void tick() {
        if (heldAt != 0) {
            return;
        }
        long now = now();
        for (Tween t : ACTIVE) {
            if (t.cancelled) {
                ACTIVE.remove(t);
                continue;
            }
            double p = Math.min(1, (now - t.start) / 1e6 / Math.max(1, t.millis));
            t.update.accept(t.ease.apply(p));
            if (p >= 1) {
                ACTIVE.remove(t);
                if (t.done != null) t.done.run();
            }
        }
        keepRate();
    }

    /** Only waiting needs no quick clock. */
    private static void keepRate() {
        if (ACTIVE.isEmpty()) {
            TIMER.stop();
            return;
        }
        TIMER.setQuick(ACTIVE.stream().anyMatch(t -> t.moves));
        if (!TIMER.isRunning()) TIMER.start();
    }

    public static final class Tween {
        private final long start = now();
        private final int millis;
        private final Ease ease;
        private final DoubleConsumer update;
        private final Runnable done;
        /** False for a wait: nothing on the screen changes until it is over. */
        private final boolean moves;
        private boolean cancelled;

        Tween(int millis, Ease ease, DoubleConsumer update, Runnable done, boolean moves) {
            this.millis = millis;
            this.ease = ease;
            this.update = update;
            this.done = done;
            this.moves = moves;
        }

        public void cancel() { cancelled = true; }
    }

    /** Easing curves (how fast t moves at the start and end). */
    public enum Ease {
        LINEAR {
            public double apply(double t) { return t; }
        },
        OUT_CUBIC {
            public double apply(double t) { return 1 - Math.pow(1 - t, 3); }
        },
        IN_OUT_CUBIC {
            public double apply(double t) {
                return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
            }
        },
        OUT_BACK {
            public double apply(double t) {
                double c1 = 1.70158;
                double c3 = c1 + 1;
                return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
            }
        },
        OUT_EXPO {
            public double apply(double t) { return t >= 1 ? 1 : 1 - Math.pow(2, -10 * t); }
        };

        public abstract double apply(double t);
    }

    public static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    public static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }
}
