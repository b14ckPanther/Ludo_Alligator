package View.screens;

import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;

/** The list in its scroll pane; what it holds fades into the glass under its top and bottom edge. */
final class FadingList extends JPanel {
    private final JScrollPane scroll;

    FadingList(JScrollPane scroll) {
        super(new BorderLayout());
        this.scroll = scroll;
        setOpaque(false);
        add(scroll, BorderLayout.CENTER);
        scroll.getVerticalScrollBar().addAdjustmentListener(e -> repaint());
    }

    @Override
    protected void paintChildren(Graphics g0) {
        super.paintChildren(g0);
        JScrollBar bar = scroll.getVerticalScrollBar();
        int w = getWidth() - 12;
        int h = getHeight();
        Graphics2D g = (Graphics2D) g0.create();
        Color dark = new Color(27, 13, 7, 170);
        Color clear = new Color(27, 13, 7, 0);
        if (bar.getValue() > 0) {
            g.setPaint(new GradientPaint(0, 0, dark, 0, 22, clear));
            g.fillRect(0, 0, w, 22);
        }
        if (bar.getValue() < bar.getMaximum() - bar.getVisibleAmount()) {
            g.setPaint(new GradientPaint(0, h - 22, clear, 0, h, dark));
            g.fillRect(0, h - 22, w, 22);
        }
        g.dispose();
    }
}
