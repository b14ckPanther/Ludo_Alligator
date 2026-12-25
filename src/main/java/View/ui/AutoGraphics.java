package View.ui;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;

/**
 * The Auto choice of the Graphics option. The main menu moves over the whole window, so it is the
 * hardest screen to draw: it reports its frames here, and if they come too slowly the big
 * backgrounds stand still from then on. What was found out is kept for the next start, for this
 * size of the screen. Choosing Auto again in Options measures again.
 *
 * <p>It measures instead of asking what is in the computer: a fast processor doesn't help when
 * Java can't use the graphics card, as with Intel graphics on Windows.
 */
public final class AutoGraphics {
    private static final String KEY = "autoSlow";
    private static SpeedCheck check = new SpeedCheck();
    private static Boolean slow;
    private static boolean held;

    private AutoGraphics() { }

    /** True when Auto is on and this computer was too slow for moving backgrounds. */
    public static synchronized boolean light() {
        if (Settings.graphics() != Settings.Graphics.AUTO) {
            return false;
        }
        if (slow == null) {
            slow = screen().equals(kept());
        }
        return slow;
    }

    /** While something else is drawn over the menu (the loading screen) its frames don't count. */
    public static synchronized void hold(boolean on) {
        held = on;
        if (!on) {
            check = new SpeedCheck();
        }
    }

    /** The menu drew a frame. If this one shows that the computer is too slow, everybody is told. */
    public static void frame(long now) {
        if (!measuring()) {
            return;
        }
        // some systems only note down what to draw and go on: wait until it is really drawn
        Toolkit.getDefaultToolkit().sync();
        synchronized (AutoGraphics.class) {
            if (check.frame(now) != SpeedCheck.Result.SLOW) {
                return;
            }
            slow = true;
            keep(screen());
        }
        Settings.changed();
    }

    private static synchronized boolean measuring() {
        return !held && Settings.graphics() == Settings.Graphics.AUTO && !light() && !check.isDone();
    }

    /** Forgets what was found out, so it is measured again. */
    static synchronized void again() {
        slow = false;
        check = new SpeedCheck();
        keep("");
    }

    /** As if the game was opened again (for tests). */
    static synchronized void reload() {
        slow = null;
        held = false;
        check = new SpeedCheck();
    }

    private static String screen() {
        if (GraphicsEnvironment.isHeadless()) {
            return "none";
        }
        Dimension size = Toolkit.getDefaultToolkit().getScreenSize();
        return size.width + "x" + size.height;
    }

    private static String kept() {
        try {
            return Settings.node().get(KEY, "");
        } catch (RuntimeException | Error e) {
            return ""; // no place to keep settings
        }
    }

    private static void keep(String value) {
        try {
            Settings.node().put(KEY, value);
            Settings.node().flush();
        } catch (Exception | Error e) {
            // can't keep it; it still works for this run
        }
    }
}
