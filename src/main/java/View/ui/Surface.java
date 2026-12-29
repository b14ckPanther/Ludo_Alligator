package View.ui;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Shape;
import java.util.Arrays;

/** Rounded see-through panel with a thin border. Used as a card behind content. */
public class Surface extends JPanel {
    private final int radius;
    private final StillFrame still = new StillFrame();
    private Color tint;

    public Surface(LayoutManager layout, int radius) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
    }

    /** Optional color on top, for example the current player's color. */
    public void setTint(Color tint) {
        this.tint = tint;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        still.paint(g0, getWidth(), getHeight(), Arrays.asList(tint, Quality.low()), this::paintPlate);
    }

    private void paintPlate(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        Shape shape = DamascusCard.plate(1, 1, w - 2, h - 2, Math.min(12, radius));
        g.setColor(OldLook.or(new Color(6, 23, 27, 150), new Color(27, 13, 6, 150)));
        g.fill(shape);
        if (!Quality.low()) {
            // a soft light from the top, like glass; Low quality keeps the flat fill
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 20), 0, h, new Color(255, 255, 255, 6)));
            g.fill(shape);
        }
        if (tint != null) {
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(tint, 0.22f), 0, h * 0.8f, Theme.alpha(tint, 0f)));
            g.fill(shape);
        }
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(tint != null ? Theme.alpha(tint, 0.45f) : Theme.alpha(DamascusCard.BRASS, 0.55f));
        g.draw(shape);
        g.dispose();
    }
}
