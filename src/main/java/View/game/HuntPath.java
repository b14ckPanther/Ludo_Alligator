package View.game;

import java.awt.geom.Point2D;

/**
 * The way of the alligator: round the board on its frame, always clockwise, and from the frame onto the board when it
 * attacks. Places are lengths in squares from its resting place at the top side; a side is {@link #SIDE} long.
 */
final class HuntPath {
    private static final double BOARD = 15;
    /** How far outside the squares it walks. */
    private static final double OUT = 1.12;
    private static final double CORNER = 2.7;
    /** At rest its nose is here, just before the three lanes of its side. */
    private static final double REST = 5.2;
    private static final double BEFORE = BOARD + OUT - CORNER - REST;
    private static final double BEND = CORNER * Math.PI / 2;
    /** From the resting place of one side to that of the next. */
    static final double SIDE = BEFORE + BEND + REST + OUT - CORNER;
    private static final int PARTS = 48;

    private final double from;
    private final Point2D.Double[] points = new Point2D.Double[PARTS + 1];
    private final double[] lengths = new double[PARTS + 1];

    /**
     * The way from a resting place to the middle of a square at that side.
     *
     * @param side sides walked since the start at the top; it goes on after 3, because places only grow
     */
    HuntPath(int side, Point2D.Double target) {
        from = side * SIDE;
        Point2D.Double goal = turned(target, -side);
        // in along the empty middle lane, and only at the end to the side
        double deep = Math.max(goal.y - 1.8, -0.4);
        for (int i = 0; i <= PARTS; i++) {
            double t = i / (double) PARTS;
            points[i] = turned(new Point2D.Double(curve(t, REST, 7.3, 7.5, goal.x),
                    curve(t, -OUT, -OUT, deep, goal.y)), side);
            lengths[i] = i == 0 ? 0 : lengths[i - 1] + points[i].distance(points[i - 1]);
        }
    }

    double length() {
        return lengths[PARTS];
    }

    /** A place on the frame, and after the resting place a place on the way to the target. */
    Point2D.Double at(double place) {
        double left = place - from;
        if (left <= 0) {
            return round(place);
        }
        int i = 1;
        while (i < PARTS && lengths[i] < left) {
            i++;
        }
        double t = (left - lengths[i - 1]) / (lengths[i] - lengths[i - 1]);
        Point2D.Double a = points[i - 1];
        Point2D.Double b = points[i];
        return new Point2D.Double(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t);
    }

    /** A place on the frame. */
    static Point2D.Double round(double place) {
        int side = (int) Math.floor(place / SIDE);
        double s = place - side * SIDE;
        double turnX = BOARD + OUT - CORNER;
        Point2D.Double p;
        if (s <= BEFORE) {
            p = new Point2D.Double(REST + s, -OUT);
        } else if (s <= BEFORE + BEND) {
            double a = (s - BEFORE) / CORNER;
            p = new Point2D.Double(turnX + Math.sin(a) * CORNER, CORNER - OUT - Math.cos(a) * CORNER);
        } else {
            p = new Point2D.Double(BOARD + OUT, CORNER - OUT + s - BEFORE - BEND);
        }
        return turned(p, side);
    }

    /** The same place seen from another side of the board. */
    private static Point2D.Double turned(Point2D.Double p, int quarters) {
        return switch (Math.floorMod(quarters, 4)) {
            case 1 -> new Point2D.Double(BOARD - p.y, p.x);
            case 2 -> new Point2D.Double(BOARD - p.x, BOARD - p.y);
            case 3 -> new Point2D.Double(p.y, BOARD - p.x);
            default -> p;
        };
    }

    private static double curve(double t, double a, double b, double c, double d) {
        double u = 1 - t;
        return u * u * u * a + 3 * u * u * t * b + 3 * u * t * t * c + t * t * t * d;
    }
}
