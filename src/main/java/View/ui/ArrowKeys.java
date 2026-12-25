package View.ui;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.FocusTraversalPolicy;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * The arrow keys go from one button to the next on every screen, like in the
 * menu of a console game; Space or Enter presses it. They reach what Tab
 * reaches. A part that uses an arrow itself (a text field, a volume bar, the
 * list of games) keeps it.
 */
public final class ArrowKeys implements KeyEventDispatcher {
    /** Something to the side of the way counts as this much further away. */
    private static final double ASIDE = 2.5;

    /** Where an arrow key points. */
    enum Way {
        LEFT(-1, 0), RIGHT(1, 0), UP(0, -1), DOWN(0, 1);

        private final int dx;
        private final int dy;

        Way(int dx, int dy) {
            this.dx = dx;
            this.dy = dy;
        }

        static Way of(int keyCode) {
            return switch (keyCode) {
                case KeyEvent.VK_LEFT -> LEFT;
                case KeyEvent.VK_RIGHT -> RIGHT;
                case KeyEvent.VK_UP -> UP;
                case KeyEvent.VK_DOWN -> DOWN;
                default -> null;
            };
        }
    }

    private final Window window;

    private ArrowKeys(Window window) {
        this.window = window;
    }

    /** Turns the arrow keys on for everything in this window. */
    public static void on(Window window) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new ArrowKeys(window));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        Way way = Way.of(e.getKeyCode());
        if (way == null || e.getID() != KeyEvent.KEY_PRESSED || e.getModifiersEx() != 0) {
            return false;
        }
        Component from = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (from == null || SwingUtilities.getWindowAncestor(from) != window || keeps(from, way)) {
            return false;
        }
        Component next = next(from, way);
        if (next == null) {
            return false; // nothing there: a list may still scroll
        }
        next.requestFocusInWindow();
        if (next instanceof JComponent part) {
            part.scrollRectToVisible(new Rectangle(0, 0, part.getWidth(), part.getHeight()));
        }
        return true;
    }

    /** True if this part, or the card or screen it is on, does something else with the arrow. */
    static boolean keeps(Component part, Way way) {
        if (part instanceof JTextComponent && (way.dy == 0 || part instanceof javax.swing.JTextArea)) {
            return true;
        }
        KeyStroke key = KeyStroke.getKeyStroke(way.name());
        if (part instanceof JComponent c && c.getInputMap().get(key) != null || part instanceof VolumeSlider && way.dy == 0) {
            return true;
        }
        for (Component c = part; c instanceof JComponent in; c = c.getParent()) {
            if (in.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(key) != null) {
                return true;
            }
            if (in.isFocusCycleRoot()) {
                return false; // an open card: the screen under it does not get the arrows
            }
        }
        return false;
    }

    private static Component next(Component from, Way way) {
        Container root = from.getFocusCycleRootAncestor();
        if (root == null) {
            return null;
        }
        FocusTraversalPolicy tab = root.getFocusTraversalPolicy();
        List<Component> parts = new ArrayList<>();
        List<Rectangle> places = new ArrayList<>();
        Component first = tab.getFirstComponent(root);
        for (Component c = first; c != null && !parts.contains(c); c = tab.getComponentAfter(root, c)) {
            parts.add(c);
            places.add(SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), root));
        }
        if (!parts.contains(from) || parts.stream().anyMatch(p -> SwingUtilities.isDescendingFrom(p, from) && p != from)) {
            // nothing is chosen yet, the screen itself has the keys: start at its first button
            return parts.stream().filter(p -> p != from).findFirst().orElse(null);
        }
        int at = nearest(places.get(parts.indexOf(from)), places, way);
        return at < 0 ? null : parts.get(at);
    }

    /** The closest place in this direction, or -1. What lies straight ahead comes before what lies to the side. */
    static int nearest(Rectangle from, List<Rectangle> places, Way way) {
        int best = -1;
        double shortest = Double.MAX_VALUE;
        for (int i = 0; i < places.size(); i++) {
            Rectangle to = places.get(i);
            double ahead = (to.getCenterX() - from.getCenterX()) * way.dx + (to.getCenterY() - from.getCenterY()) * way.dy;
            // it must begin after the middle of the place we come from
            double edge = way.dx != 0 ? (way.dx > 0 ? to.getMinX() - from.getCenterX() : from.getCenterX() - to.getMaxX())
                    : (way.dy > 0 ? to.getMinY() - from.getCenterY() : from.getCenterY() - to.getMaxY());
            if (to.equals(from) || ahead <= 0 || edge < 0) {
                continue;
            }
            double aside = way.dx != 0 ? gap(from.getMinY(), from.getMaxY(), to.getMinY(), to.getMaxY())
                    : gap(from.getMinX(), from.getMaxX(), to.getMinX(), to.getMaxX());
            double distance = ahead + aside * ASIDE;
            if (distance < shortest) {
                shortest = distance;
                best = i;
            }
        }
        return best;
    }

    /** The space between two stretches, 0 if they overlap. */
    private static double gap(double a, double b, double c, double d) {
        return Math.max(0, Math.max(c - b, a - d));
    }
}
