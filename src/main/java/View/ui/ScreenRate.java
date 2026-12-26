package View.ui;

import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Window;

/** How many pictures a second the screen with the game shows. Asked again now and then: the window can move to another screen. */
final class ScreenRate {
    private static final long KEEP = 3_000_000_000L;
    private static int hertz;
    private static long askedAt;

    private ScreenRate() { }

    /** 0 when the system doesn't say. Use from the event thread. */
    static int hertz() {
        long now = System.nanoTime();
        if (askedAt == 0 || now - askedAt > KEEP) {
            askedAt = now;
            hertz = ask();
        }
        return hertz;
    }

    private static int ask() {
        if (GraphicsEnvironment.isHeadless()) {
            return 0;
        }
        Window window = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        GraphicsDevice screen = window != null ? window.getGraphicsConfiguration().getDevice()
                : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        return screen.getDisplayMode().getRefreshRate();
    }
}
