package View.screens;

import javax.swing.JPanel;
import javax.swing.Scrollable;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;

/** The rows under each other. A row is as wide as the list and as high as its text needs at that width. */
final class QuestionRows extends JPanel implements Scrollable {
    private static final int GAP = 8;
    /** Room between the rows and the scroll bar. */
    private static final int RIGHT = 12;

    QuestionRows() {
        super(null);
        setOpaque(false);
    }

    private int heightOf(Component c, int width) {
        return c instanceof QuestionRow row ? row.heightFor(width) : c.getPreferredSize().height;
    }

    @Override
    public void doLayout() {
        int width = Math.max(0, getWidth() - RIGHT);
        int y = 0;
        for (Component c : getComponents()) {
            int h = heightOf(c, width);
            c.setBounds(0, y, width, h);
            y += h + GAP;
        }
    }

    @Override
    public Dimension getPreferredSize() {
        int width = getWidth() > 0 ? getWidth() : getParent() == null ? 600 : getParent().getWidth();
        int rowWidth = Math.max(0, width - RIGHT);
        int y = 0;
        for (Component c : getComponents()) {
            y += heightOf(c, rowWidth) + GAP;
        }
        return new Dimension(width, Math.max(0, y - GAP));
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(60, visible.height - 60);
    }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
