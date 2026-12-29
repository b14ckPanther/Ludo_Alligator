package View;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.Timer;
import java.awt.event.MouseAdapter;

/**
 * Takes the clicks for a moment after the screen changed. The second half of a double click would otherwise
 * press whatever the new screen has at that place.
 */
final class ClickGuard extends JComponent {
    static final int MILLIS = 300;

    private ClickGuard() {
        MouseAdapter nothing = new MouseAdapter() { };
        addMouseListener(nothing);
        addMouseMotionListener(nothing);
    }

    static void over(JLayeredPane window) {
        ClickGuard guard = new ClickGuard();
        guard.setBounds(0, 0, window.getWidth(), window.getHeight());
        window.add(guard, JLayeredPane.DRAG_LAYER);
        Timer end = new Timer(MILLIS, e -> window.remove(guard));
        end.setRepeats(false);
        end.start();
    }
}
