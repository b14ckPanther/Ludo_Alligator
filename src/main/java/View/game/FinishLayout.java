package View.game;

import Model.PlayerColor;

import java.awt.geom.Point2D;

/**
 * Where the pieces that reached the finish stand, inside the triangle of
 * their color in the middle of the board. The place depends on how many of
 * that color are there: one stands in the middle of the triangle, two side by
 * side, three in a small triangle and four in a square of two by two, a bit
 * smaller, so they never stand on each other. They keep away from the tip,
 * so the tall pieces don't cover the crown in the middle.
 *
 * <p>The places are worked out for Red's triangle, which has its long side on
 * the left (from (6, 6) to (6, 9) of the middle 15 x 15 part of the board) and
 * its tip in the middle of the board, and are turned for the other colors.
 * Measured in squares, so they are the same on every board size.
 */
final class FinishLayout {
    /** How wide a piece is, in squares, at its normal size. */
    static final double PIECE = 0.74;

    /** Places as (u, v): u from the long side towards the tip, v along the long side from its middle. */
    private static final double[][][] SPOTS = {
        {{0.55, 0}},
        {{0.5, -0.27}, {0.5, 0.27}},
        {{0.35, -0.3}, {0.35, 0.3}, {0.8, 0}},
        {{0.3, -0.26}, {0.3, 0.26}, {0.72, -0.26}, {0.72, 0.26}},
    };
    /** How big a finished piece is drawn, for 1 to 4 pieces in the triangle. */
    private static final double[] SCALES = {0.62, 0.6, 0.58, 0.55};

    private FinishLayout() { }

    /** How big the pieces are drawn when count of them are in the triangle. */
    static double scale(int count) {
        return SCALES[clamp(count) - 1];
    }

    /**
     * The middle of the place of piece number index (0 based) when count
     * pieces of the color are in the finish, on a board of n x n squares.
     */
    static Point2D.Double spot(PlayerColor color, int index, int count, int n) {
        double[] uv = SPOTS[clamp(count) - 1][Math.max(0, Math.min(index, clamp(count) - 1))];
        double off = (n - 15) / 2.0;
        return turn(off + 6 + uv[0], off + 7.5 + uv[1], color.quadrant(), n);
    }

    /** The middle of the triangle, where the sparks fly when a piece arrives. */
    static Point2D.Double middle(PlayerColor color, int n) {
        return spot(color, 0, 1, n);
    }

    /** Turns a point 90 degrees clockwise around the middle of the board, once per turn. */
    static Point2D.Double turn(double x, double y, int turns, int n) {
        for (int i = 0; i < turns; i++) {
            double nx = n - y;
            y = x;
            x = nx;
        }
        return new Point2D.Double(x, y);
    }

    private static int clamp(int count) {
        return Math.max(1, Math.min(4, count));
    }
}
