package View.ui;

import javax.swing.JComponent;

/** A short shake from side to side, to point at the field with a mistake in it. */
public final class Shake {
    private static final String HOME = "shake.home";

    private Shake() { }

    /** Shakes the component around the place it has now; nothing moves with reduced motion. */
    public static void run(JComponent c) {
        if (Anim.reducedMotion() || c.getParent() == null) {
            return;
        }
        // a second shake before the first has ended starts from the same place
        Object kept = c.getClientProperty(HOME);
        int home = kept instanceof Integer x ? x : c.getX();
        c.putClientProperty(HOME, home);
        Anim.run(420, Anim.Ease.LINEAR, t -> c.setLocation(home + offset(t), c.getY()), () -> {
            if (Integer.valueOf(home).equals(c.getClientProperty(HOME))) {
                c.putClientProperty(HOME, null);
                c.setLocation(home, c.getY());
            }
        });
    }

    /** How far from its place the component is at time t (0 to 1): four swings that get smaller, back at 0 at the end. */
    static int offset(double t) {
        return (int) Math.round(Math.sin(t * Math.PI * 4) * (1 - t) * 6);
    }
}
