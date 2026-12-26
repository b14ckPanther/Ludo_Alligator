package View;

import java.awt.Window;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;

/**
 * The full screen of macOS itself, the one of the green button: the window
 * gets a space of its own, so three fingers up, swiping to another space and
 * Command-Tab work as in every other program.
 *
 * <p>Java has it only in a package for macOS. The jar opens that package in
 * its manifest; where it is closed or missing, {@link #of} gives null and the
 * window covers the screen in the plain way.
 */
final class MacFullScreen {
    private static final String PACKAGE = "com.apple.eawt.";

    private final Window window;
    private final Consumer<Boolean> changed;
    private boolean wanted;
    private boolean on;
    /** The window is on its way in or out; macOS ignores a second request meanwhile. */
    private boolean moving;
    /** This move was asked for by the game, not by the green button or a gesture. */
    private boolean asked;

    private MacFullScreen(Window window, Consumer<Boolean> changed) throws ReflectiveOperationException {
        this.window = window;
        this.changed = changed;
        Class<?> listener = Class.forName(PACKAGE + "FullScreenListener");
        Object ears = Proxy.newProxyInstance(MacFullScreen.class.getClassLoader(), new Class<?>[]{listener},
                (proxy, method, args) -> switch (method.getName()) {
                    case "windowEnteringFullScreen", "windowExitingFullScreen" -> {
                        moving = true;
                        yield null;
                    }
                    case "windowEnteredFullScreen" -> {
                        arrived(true);
                        yield null;
                    }
                    case "windowExitedFullScreen" -> {
                        arrived(false);
                        yield null;
                    }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> "full screen listener";
                });
        Class<?> tools = Class.forName(PACKAGE + "FullScreenUtilities");
        tools.getMethod("setWindowCanFullScreen", Window.class, boolean.class).invoke(null, window, true);
        tools.getMethod("addFullScreenListenerTo", Window.class, listener).invoke(null, window, ears);
    }

    /** The full screen of this window, or null if this system has none. {@code changed} hears every change. */
    static MacFullScreen of(Window window, Consumer<Boolean> changed) {
        try {
            return new MacFullScreen(window, changed);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Goes in or out. The window must be shown. */
    void set(boolean fullscreen) {
        wanted = fullscreen;
        if (moving || on == wanted) {
            return;
        }
        try {
            moving = true;
            asked = true;
            Class<?> application = Class.forName(PACKAGE + "Application");
            Object app = application.getMethod("getApplication").invoke(null);
            application.getMethod("requestToggleFullScreen", Window.class).invoke(app, window);
        } catch (ReflectiveOperationException | RuntimeException e) {
            moving = false; // it stays a window
            asked = false;
        }
    }

    private void arrived(boolean fullscreen) {
        boolean byGame = asked;
        asked = false;
        moving = false;
        on = fullscreen;
        if (!byGame) {
            wanted = fullscreen; // the player used the green button or a gesture
        }
        if (on == wanted) {
            changed.accept(fullscreen);
        } else {
            set(wanted); // the game wants to go back already: nobody needs to hear about this stop
        }
    }
}
