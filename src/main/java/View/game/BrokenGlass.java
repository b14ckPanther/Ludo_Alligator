package View.game;

import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

/** The broken glass of the game: the cracks that go out from one place, and the hole with its sharp edge. */
final class BrokenGlass {
    private static final Color ICE = new Color(0xDCEBF2);
    private static final int RAYS = 22;

    private final double[] far = new double[RAYS];
    private final double[] bend = new double[RAYS];

    BrokenGlass() {
        Random r = new Random(7);
        for (int i = 0; i < RAYS; i++) {
            far[i] = 0.78 + r.nextDouble() * 0.44;
            bend[i] = (r.nextDouble() - 0.5) * 0.16;
        }
    }

    /** @param size 1 is the whole hole, 0 is closed */
    Path2D edge(Rectangle2D hole, double size) {
        Path2D path = new Path2D.Double();
        for (int i = 0; i < RAYS; i++) {
            double angle = 2 * Math.PI * i / RAYS + bend[i];
            double x = hole.getCenterX() + Math.cos(angle) * hole.getWidth() / 2 * far[i] * size;
            double y = hole.getCenterY() + Math.sin(angle) * hole.getHeight() / 2 * far[i] * size;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    /** @param h the height of the game window, for the thickness of the line */
    void paintHole(Graphics2D g, Rectangle2D hole, double size, int h) {
        Path2D edge = edge(hole, size);
        g.setColor(Color.BLACK);
        g.fill(edge);
        g.setColor(ICE);
        g.setStroke(new BasicStroke(h / 260f));
        g.draw(edge);
    }

    /** Lines from the middle, or from the edge of the hole if it is open, this far out. */
    void paintCracks(Graphics2D g, Rectangle2D hole, boolean open, double length, double strength, int h) {
        for (int i = 0; i < RAYS; i++) {
            double angle = 2 * Math.PI * i / RAYS + bend[i];
            double from = open ? hole.getHeight() / 2 * far[i] : 0;
            Path2D line = new Path2D.Double();
            line.moveTo(hole.getCenterX() + Math.cos(angle) * from, hole.getCenterY() + Math.sin(angle) * from);
            for (int k = 1; k <= 5; k++) {
                double d = from + (length * far[i] - from) * k / 5;
                double a = angle + bend[(i + k * 5) % RAYS] * (k % 2 == 0 ? 1 : -1);
                line.lineTo(hole.getCenterX() + Math.cos(a) * d, hole.getCenterY() + Math.sin(a) * d);
            }
            g.setStroke(new BasicStroke(h / 300f));
            g.setColor(Theme.alpha(Color.BLACK, (float) (0.55 * strength)));
            g.translate(1.5, 1.5);
            g.draw(line);
            g.translate(-1.5, -1.5);
            g.setStroke(new BasicStroke(h / 520f));
            g.setColor(Theme.alpha(ICE, (float) (0.9 * strength)));
            g.draw(line);
        }
    }
}
