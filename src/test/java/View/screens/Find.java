package View.screens;

import View.ui.GameButton;

import javax.swing.JComponent;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

/** Finds the buttons, fields and labels of a screen by what a screen reader would call them, for the screen tests. */
final class Find {
    private Find() { }

    static <T> List<T> all(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(root, type, found);
        return found;
    }

    private static <T> void collect(Container c, Class<T> type, List<T> found) {
        for (Component k : c.getComponents()) {
            if (type.isInstance(k)) {
                found.add(type.cast(k));
            }
            if (k instanceof Container kc) {
                collect(kc, type, found);
            }
        }
    }

    /** Every component with this accessible name, in the order of the screen. */
    static List<JComponent> named(Container root, String name) {
        List<JComponent> found = new ArrayList<>();
        for (JComponent c : all(root, JComponent.class)) {
            if (name.equals(nameOf(c))) {
                found.add(c);
            }
        }
        return found;
    }

    /** The accessible name, or null for a component that has none (a plain painted panel). */
    static String nameOf(JComponent c) {
        return c.getAccessibleContext() == null ? null : c.getAccessibleContext().getAccessibleName();
    }

    static JTextComponent field(Container root, String name) {
        for (JTextComponent c : all(root, JTextComponent.class)) {
            if (name.equals(c.getAccessibleContext().getAccessibleName())) {
                return c;
            }
        }
        throw new AssertionError("no field " + name);
    }

    /** The accessible names of all the buttons. */
    static List<String> buttons(Container root) {
        List<String> names = new ArrayList<>();
        for (GameButton b : all(root, GameButton.class)) {
            names.add(b.getAccessibleContext().getAccessibleName());
        }
        return names;
    }

    /** Presses the n-th button with this name, the way Space does. */
    static void press(Container root, String name, int n) {
        List<JComponent> found = named(root, name);
        found.removeIf(c -> !(c instanceof GameButton));
        if (n >= found.size()) {
            throw new AssertionError("no button " + name + " #" + n);
        }
        act(found.get(n), "press");
    }

    static void press(Container root, String name) {
        press(root, name, 0);
    }

    /** Runs one of a component's key actions. */
    static void act(JComponent c, String action) {
        c.getActionMap().get(action).actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, action));
    }

    /** The names of the components whose class name ends with this, e.g. the notes or the counts of a screen. */
    static List<String> namesOf(Container root, String classEnd) {
        List<String> names = new ArrayList<>();
        for (JComponent c : all(root, JComponent.class)) {
            if (c.getClass().getName().endsWith(classEnd)) {
                names.add(nameOf(c));
            }
        }
        return names;
    }
}
