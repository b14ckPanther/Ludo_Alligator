package View.screens;

import View.ui.Anim;

import javax.swing.JPanel;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.LayoutManager;

/** A row whose content slides up and fades in. */
final class RisingRow extends JPanel {
    private double t = 1;

    RisingRow(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    /** How far the row has come up: 0 is hidden, 1 is in its place. */
    void rise(double part) {
        t = part;
        repaint();
    }

    @Override
    protected void paintChildren(Graphics g0) {
        if (t >= 1) {
            super.paintChildren(g0);
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(t)));
        g.translate(0, (1 - t) * 26);
        super.paintChildren(g);
        g.dispose();
    }
}
