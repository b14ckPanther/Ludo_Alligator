package View.ui;

import javax.swing.JScrollBar;
import javax.swing.JScrollPane;

/**
 * Makes a list glide to its new place when the mouse wheel turns, instead
 * of jumping there. A touchpad already sends many small steps, so those are
 * followed as they come.
 */
public final class SmoothScroll {
    /** How far one notch of the wheel moves the list, in pixels. */
    static final int STEP = 64;

    private final JScrollBar bar;
    private double target;
    private boolean gliding;
    private Anim.Tween tween;

    private SmoothScroll(JScrollPane pane) {
        bar = pane.getVerticalScrollBar();
        pane.setWheelScrollingEnabled(false);
        pane.addMouseWheelListener(e -> turned(e.getPreciseWheelRotation()));
    }

    public static void install(JScrollPane pane) {
        new SmoothScroll(pane);
    }

    private void turned(double rotation) {
        int max = bar.getMaximum() - bar.getVisibleAmount();
        // from where the list really is, unless it is still on its way to the last target
        target = aim(gliding ? target : bar.getValue(), rotation, max);
        if (tween != null) {
            tween.cancel();
        }
        if (Anim.reducedMotion() || Math.abs(rotation) < 0.5) {
            gliding = false;
            bar.setValue((int) Math.round(target));
            return;
        }
        gliding = true;
        double from = bar.getValue();
        tween = Anim.run(220, Anim.Ease.OUT_CUBIC, t -> bar.setValue((int) Math.round(Anim.lerp(from, target, t))),
                () -> gliding = false);
    }

    /** Where the list should go after the wheel turned: one step per notch, never past its ends. */
    static double aim(double from, double rotation, int max) {
        return Math.max(0, Math.min(Math.max(0, max), from + rotation * STEP));
    }
}
