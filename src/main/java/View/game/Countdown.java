package View.game;

import View.ui.Anim;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;

/**
 * The last three seconds of a turn in Blitz: 3, 2, 1 on the wall over the board, and the edge of the window
 * turns red. The board and the side panel stay free, and clicks go through it.
 */
final class Countdown extends JComponent {
    /** The free wall over the board in a window of this size. */
    interface Wall {
        Rectangle2D.Double in(int w, int h);
    }

    static final int FROM = 3;
    private static final int EDGE = 56;

    private final Wall wall;
    private int number;
    /** 0 when a new number slams in, 1 when it stands. */
    private double landed = 1;

    Countdown(Wall wall) {
        this.wall = wall;
        setVisible(false);
    }

    int number() {
        return number;
    }

    /** Shows the seconds that are left. More than three, or none, shows nothing. */
    void show(int seconds) {
        int next = seconds > FROM ? 0 : Math.max(0, seconds);
        if (next == number) {
            return;
        }
        number = next;
        setVisible(number > 0);
        if (number > 0) {
            repaint();
            Anim.run(220, Anim.Ease.OUT_CUBIC, t -> {
                landed = t;
                repaint(place());
            });
        }
    }

    /** The mouse doesn't see it. */
    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    /** Where the number can be, also while it is still big. */
    private Rectangle place() {
        Rectangle2D.Double free = wall.in(getWidth(), getHeight());
        double side = free.height * 1.7;
        return new Rectangle2D.Double(free.getCenterX() - side / 2, free.getCenterY() - side / 2, side, side).getBounds();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        for (int i = 0; i < EDGE; i++) {
            g.setColor(new Color(215, 30, 16, (int) (150 * Math.pow(1 - i / (double) EDGE, 2))));
            g.drawRect(i, i, w - 1 - 2 * i, h - 1 - 2 * i);
        }
        if (number > 0) {
            paintNumber(g, wall.in(w, h));
        }
        g.dispose();
    }

    private void paintNumber(Graphics2D g, Rectangle2D.Double free) {
        Font font = Theme.display(900, 100f);
        Shape shape = font.createGlyphVector(g.getFontRenderContext(), String.valueOf(number)).getOutline();
        Rectangle2D box = shape.getBounds2D();
        double k = free.height * 0.66 / box.getHeight() * (1.45 - 0.45 * landed);
        AffineTransform at = AffineTransform.getTranslateInstance(free.getCenterX(), free.getCenterY());
        at.scale(k, k);
        at.translate(-box.getCenterX(), -box.getCenterY());
        Shape big = at.createTransformedShape(shape);
        float line = (float) (free.height * 0.07);
        g.setStroke(new BasicStroke(line, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(20, 5, 3, 225));
        g.draw(big);
        g.setStroke(new BasicStroke(line / 3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xF0B84C));
        g.draw(big);
        g.setColor(new Color(0xD8261C));
        g.fill(big);
    }
}
