package View.ui;

import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.text.JTextComponent;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager;
import java.awt.LayoutManager2;

/**
 * A layout from right to left: the real layout does its work, and then
 * every part goes to the other side. Everything inside is turned as well.
 */
public final class Turned implements LayoutManager2 {
    private final LayoutManager layout;

    private Turned(LayoutManager layout) { this.layout = layout; }

    /** Turns this part and all in it, when the language is written from right to left. */
    public static void round(Container part) {
        if (!Words.rightToLeft() || part instanceof JTextComponent) {
            return;
        }
        LayoutManager now = part.getLayout();
        if (now instanceof Turned) {
            return; // it looks after its own parts
        }
        // these three have to stay what they are, and a null layout places its parts by hand
        if (now == null || now instanceof CardLayout || part instanceof JScrollPane || part instanceof JViewport) {
            inside(part);
            return;
        }
        part.setLayout(new Turned(now));
    }

    private static void inside(Container part) {
        for (Component c : part.getComponents()) {
            if (c instanceof Container inner) {
                round(inner);
            }
        }
    }

    @Override
    public void layoutContainer(Container part) {
        inside(part); // also parts that were added later
        layout.layoutContainer(part);
        for (Component c : part.getComponents()) {
            c.setLocation(part.getWidth() - c.getX() - c.getWidth(), c.getY());
        }
    }

    @Override
    public void addLayoutComponent(String name, Component c) { layout.addLayoutComponent(name, c); }

    @Override
    public void addLayoutComponent(Component c, Object constraints) {
        if (layout instanceof LayoutManager2 two) {
            two.addLayoutComponent(c, constraints);
        } else if (constraints instanceof String name) {
            layout.addLayoutComponent(name, c);
        }
    }

    @Override
    public void removeLayoutComponent(Component c) { layout.removeLayoutComponent(c); }

    @Override
    public Dimension preferredLayoutSize(Container part) { return layout.preferredLayoutSize(part); }

    @Override
    public Dimension minimumLayoutSize(Container part) { return layout.minimumLayoutSize(part); }

    @Override
    public Dimension maximumLayoutSize(Container part) {
        return layout instanceof LayoutManager2 two ? two.maximumLayoutSize(part)
                : new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    @Override
    public float getLayoutAlignmentX(Container part) {
        return layout instanceof LayoutManager2 two ? two.getLayoutAlignmentX(part) : Component.CENTER_ALIGNMENT;
    }

    @Override
    public float getLayoutAlignmentY(Container part) {
        return layout instanceof LayoutManager2 two ? two.getLayoutAlignmentY(part) : Component.CENTER_ALIGNMENT;
    }

    @Override
    public void invalidateLayout(Container part) {
        if (layout instanceof LayoutManager2 two) {
            two.invalidateLayout(part);
        }
    }
}
