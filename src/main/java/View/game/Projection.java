package View.game;

import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;

/**
 * Turns places on the board (in squares: x = column, y = row) into pixels and
 * back. The board is seen at an angle, so squares far away are smaller; the
 * eight numbers for it follow from where the four corners of the board are in
 * the picture.
 */
final class Projection {
    /** x = (a gx + b gy + c) / w, y = (d gx + e gy + f) / w, w = g gx + h gy + 1. */
    private final double a;
    private final double b;
    private final double c;
    private final double d;
    private final double e;
    private final double f;
    private final double g;
    private final double h;

    private Projection(double a, double b, double c, double d, double e, double f, double g, double h) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
        this.e = e;
        this.f = f;
        this.g = g;
        this.h = h;
    }

    /** Straight from above: every square is {@code cell} pixels, the board starts at (ox, oy). */
    static Projection flat(double ox, double oy, double cell) {
        return new Projection(cell, 0, ox, 0, cell, oy, 0, 0);
    }

    /**
     * A board of n x n squares seen at an angle.
     *
     * @param q the corners as x, y: top left, top right, bottom right, bottom left
     */
    static Projection through(double[] q, int n) {
        double dx1 = q[2] - q[4];
        double dx2 = q[6] - q[4];
        double dy1 = q[3] - q[5];
        double dy2 = q[7] - q[5];
        double sx = q[0] - q[2] + q[4] - q[6];
        double sy = q[1] - q[3] + q[5] - q[7];
        double det = dx1 * dy2 - dx2 * dy1;
        double g = (sx * dy2 - dx2 * sy) / det;
        double h = (dx1 * sy - sx * dy1) / det;
        return new Projection((q[2] - q[0] + g * q[2]) / n, (q[6] - q[0] + h * q[6]) / n, q[0],
                (q[3] - q[1] + g * q[3]) / n, (q[7] - q[1] + h * q[7]) / n, q[1], g / n, h / n);
    }

    boolean isFlat() {
        return g == 0 && h == 0;
    }

    Point2D.Double at(double gx, double gy) {
        double w = g * gx + h * gy + 1;
        return new Point2D.Double((a * gx + b * gy + c) / w, (d * gx + e * gy + f) / w);
    }

    /**
     * The same camera with heights: three rows of four numbers that turn (x, y, height, 1) into (x w, y w, w).
     * Heights are in squares too. The board fixes everything but the row of the horizon line in the middle of the picture.
     *
     * @param middle y of the middle of the picture, in pixels
     */
    double[][] withHeight(double middle) {
        if (Math.abs(h) < 1e-9) {
            return new double[][]{{a, b, 0, c}, {d, e, -a * 0.6, f}, {0, 0, 0, 1}};
        }
        double side = b / h;
        double slope = e - middle * h;
        double zoom = Math.sqrt(Math.max(1e-9, a * a - slope * slope)) / Math.abs(h);
        double nearer = -slope / zoom;
        return new double[][]{{a, b, side * nearer, c}, {d, e, zoom * h + middle * nearer, f}, {g, h, nearer, 1}};
    }

    /** How wide a square is on the screen at this place. */
    double cell(double gx, double gy) {
        return at(gx + 0.5, gy).x - at(gx - 0.5, gy).x;
    }

    /** The place on the board under this pixel. */
    Point2D.Double toBoard(double x, double y) {
        double m1 = a - g * x;
        double m2 = b - h * x;
        double m3 = d - g * y;
        double m4 = e - h * y;
        double det = m1 * m4 - m2 * m3;
        double r1 = x - c;
        double r2 = y - f;
        return new Point2D.Double((r1 * m4 - m2 * r2) / det, (m1 * r2 - r1 * m3) / det);
    }

    /** A shape given in squares, as it lies on the board. */
    Shape lay(Shape shape) {
        if (isFlat()) {
            return new AffineTransform(a, d, b, e, c, f).createTransformedShape(shape);
        }
        Path2D.Double out = new Path2D.Double();
        double[] p = new double[6];
        for (PathIterator it = new FlatteningPathIterator(shape.getPathIterator(null), 0.004); !it.isDone(); it.next()) {
            int type = it.currentSegment(p);
            Point2D.Double q = at(p[0], p[1]);
            switch (type) {
                case PathIterator.SEG_MOVETO -> out.moveTo(q.x, q.y);
                case PathIterator.SEG_LINETO -> out.lineTo(q.x, q.y);
                default -> out.closePath();
            }
        }
        return out;
    }
}
