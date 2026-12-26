package View.game;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * Where the escape of the die happens, in pixels: the hole in the glass, the floor on which the die bounces and the
 * place where it stops.
 *
 * @param game   the game window
 * @param side   -1 if everything comes out to the left, 1 to the right
 * @param hole   the hole in the glass; next to the window only half of it is inside the game
 * @param floor  how low the middle of the die can go
 * @param rest   where the die stops
 * @param size   how wide the die is
 */
record EscapePlace(Rectangle game, int side, Rectangle2D hole, double floor, double rest, double size) {
    /** How high the die still jumps after each time it hits the floor. */
    private static final double[] JUMPS = {1, 0.34, 0.12, 0.03};
    /** So much of the screen must be free next to the game. */
    private static final double ROOM = 0.17;
    /** The camera looks down on the alligator from this angle. */
    private static final double TILT = Math.toRadians(40);
    private static final double NEARER = 0.03;

    /** Out of the window, onto the free part of the screen. */
    static EscapePlace beside(Rectangle game, Rectangle screen, int side) {
        double h = game.height;
        double size = size(h);
        double edge = side < 0 ? game.getMinX() : game.getMaxX();
        double room = side < 0 ? edge - screen.getMinX() : screen.getMaxX() - edge;
        double floor = Math.min(game.getMaxY(), screen.getMaxY()) - size * 1.1;
        return new EscapePlace(game, side, hole(edge, game.y + h * 0.54, h), floor,
                edge + side * Math.min(room * 0.7, h * 0.62), size);
    }

    /** Where there is no room outside: the die comes through the glass and lies on top of the game. */
    static EscapePlace inside(Rectangle game) {
        double h = game.height;
        double edge = game.x + game.width * 0.62;
        return new EscapePlace(game, -1, hole(edge, game.y + h * 0.45, h), game.getMaxY() - h * 0.16,
                edge - Math.min(game.width * 0.42, h * 0.62), size(h));
    }

    /** The side with enough free screen: -1 left, 1 right, 0 none. */
    static int freeSide(Rectangle game, Rectangle screen) {
        double left = game.getMinX() - screen.getMinX();
        double right = screen.getMaxX() - game.getMaxX();
        return Math.max(left, right) < screen.width * ROOM ? 0 : left >= right ? -1 : 1;
    }

    private static double size(double h) {
        return Math.max(64, Math.min(150, h * 0.13));
    }

    private static Rectangle2D hole(double x, double y, double h) {
        return new Rectangle2D.Double(x - h * 0.13, y - h * 0.17, h * 0.26, h * 0.34);
    }

    /** The middle of the falling die. {@code t} goes from 0 in the hole to 1 where it lies still. */
    Point2D.Double falling(double t) {
        double out = 1 - Math.pow(1 - t, 1.7);
        return new Point2D.Double(hole.getCenterX() + (rest - hole.getCenterX()) * out,
                floor - (floor - hole.getCenterY()) * height(t));
    }

    /** The moments, from 0 to 1, when the falling die hits the floor. */
    static double[] hits() {
        double[] hits = new double[JUMPS.length];
        double at = 0;
        for (int i = 0; i < hits.length; i++) {
            at += Math.sqrt(JUMPS[i]) * (i == 0 ? 1 : 2);
            hits[i] = at;
        }
        for (int i = 0; i < hits.length; i++) {
            hits[i] /= at;
        }
        return hits;
    }

    /** How high it is over the floor: 1 is the hole. */
    static double height(double t) {
        double[] hits = hits();
        if (t <= hits[0]) {
            double k = Math.max(0, t) / hits[0];
            return 1 - k * k;
        }
        for (int i = 1; i < hits.length; i++) {
            if (t <= hits[i]) {
                double k = 2 * (t - hits[i - 1]) / (hits[i] - hits[i - 1]) - 1;
                return JUMPS[i] * (1 - k * k);
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ the alligator

    /** Pixels for one square of the alligator, so that the die fits between its jaws. */
    private double square() {
        return size * 1.2;
    }

    /** From the middle of the hole to the die, in squares: to the side and towards us. */
    private Point2D.Double toDie() {
        return new Point2D.Double((rest - hole.getCenterX()) / square(),
                (floor - hole.getCenterY() - size * 0.25) / (square() * Math.sin(TILT)));
    }

    /** How far the nose comes out of the hole to reach the die, in squares. */
    double reach() {
        return toDie().distance(0, 0) - 0.3;
    }

    /** Its way goes straight to the die, so its head keeps its shape. */
    Point2D.Double way(double out) {
        Point2D.Double die = toDie();
        double far = die.distance(0, 0);
        return new Point2D.Double(die.x / far * out, die.y / far * out);
    }

    /** For {@link AlligatorPainter}: its squares, with 0 in the middle of the hole, on the screen. */
    double[][] camera() {
        double k = square();
        double cx = hole.getCenterX();
        double cy = hole.getCenterY() + size * 0.25;
        double back = -NEARER * Math.cos(TILT);
        double up = -NEARER * Math.sin(TILT);
        return new double[][]{{k, cx * back, cx * up, cx},
            {0, k * Math.sin(TILT) + cy * back, -k * Math.cos(TILT) + cy * up, cy}, {0, back, up, 1}};
    }

    /** The place on the screen in front of its nose, where it holds the die. */
    Point2D.Double mouth(double out) {
        Point2D.Double p = way(out + 0.05);
        double[][] m = camera();
        double z = 0.35;
        double w = m[2][1] * p.y + m[2][2] * z + 1;
        return new Point2D.Double((m[0][0] * p.x + m[0][1] * p.y + m[0][2] * z + m[0][3]) / w,
                (m[1][1] * p.y + m[1][2] * z + m[1][3]) / w);
    }
}
