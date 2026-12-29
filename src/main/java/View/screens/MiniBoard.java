package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import View.ui.Theme;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * A small picture of the board of a difficulty, for the Setup screen. It is
 * drawn from the real board of the model, so it shows the right number of
 * rings, the castles and the special squares. The flat picture is made once
 * for each level; after that it is only turned and laid down like a board
 * on a table.
 */
final class MiniBoard {
    private static final Color SURPRISE = new Color(0x8B5CF6);
    /** Pixels for one square in the flat picture. */
    private static final int CELL = 14;
    /** See-through edge round the flat picture, so its border stays smooth when it is turned. */
    private static final int EDGE = 3;

    private static final Map<Difficulty, BufferedImage> FLAT = new EnumMap<>(Difficulty.class);
    private static final Map<Difficulty, Board> BOARDS = new EnumMap<>(Difficulty.class);

    private MiniBoard() { }

    /** The board of this level seen straight from above. */
    static synchronized BufferedImage flat(Difficulty level) {
        return FLAT.computeIfAbsent(level, MiniBoard::draw);
    }

    /** How many squares the shared track of this level has, all rings together. */
    static synchronized int trackSquares(Difficulty level) {
        return board(level).track().size();
    }

    private static Board board(Difficulty level) {
        // always the same board, so the picture does not change between two visits
        return BOARDS.computeIfAbsent(level, d -> BoardFactory.create(d, new Random(7)));
    }

    private static BufferedImage draw(Difficulty level) {
        Board board = board(level);
        int n = board.size();
        double rim = CELL * 0.55;
        int size = (int) Math.ceil(n * CELL + rim * 2) + EDGE * 2;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(img.createGraphics());
        g.translate(EDGE, EDGE);
        double side = n * CELL + rim * 2;
        g.setColor(Theme.SLAB);
        g.fill(new RoundRectangle2D.Double(0, 0, side, side, CELL * 1.6, CELL * 1.6));
        g.translate(rim, rim);

        paintCastles(g, n);

        // every square of the track and the home columns
        Map<PlayerColor, double[]> homeSide = new EnumMap<>(PlayerColor.class);
        double middle = (n - 1) / 2.0;
        for (Square square : board.squares()) {
            paintSquare(g, square);
            if (square.type() == SquareType.HOME) {
                double[] sum = homeSide.computeIfAbsent(square.owner(), c -> new double[2]);
                sum[0] += square.col() - middle;
                sum[1] += square.row() - middle;
            }
        }

        paintMiddle(g, (middle + 0.5) * CELL, homeSide);
        g.dispose();
        return img;
    }

    /** The four castles, each with the four places of its pieces. */
    private static void paintCastles(Graphics2D g, int n) {
        int off = (n - 15) / 2;
        for (PlayerColor color : PlayerColor.values()) {
            int q = color.quadrant();
            double x = (q == 0 || q == 3 ? off : n - off - 6) * CELL;
            double y = (q == 0 || q == 1 ? off : n - off - 6) * CELL;
            double s = 6 * CELL;
            g.setColor(Theme.player(color));
            g.fill(new RoundRectangle2D.Double(x + 1.5, y + 1.5, s - 3, s - 3, CELL * 1.3, CELL * 1.3));
            g.setColor(Theme.TILE);
            g.fill(new RoundRectangle2D.Double(x + CELL, y + CELL, s - CELL * 2, s - CELL * 2, CELL, CELL));
            g.setColor(Theme.player(color));
            for (int i = 0; i < 4; i++) {
                double px = x + s / 2 + (i % 2 == 0 ? -1 : 1) * CELL * 0.95;
                double py = y + s / 2 + (i < 2 ? -1 : 1) * CELL * 0.95;
                g.fill(new Ellipse2D.Double(px - CELL * 0.55, py - CELL * 0.55, CELL * 1.1, CELL * 1.1));
            }
        }
    }

    private static void paintSquare(Graphics2D g, Square square) {
        g.setColor(fill(square));
        g.fill(new RoundRectangle2D.Double(square.col() * CELL + 0.7, square.row() * CELL + 0.7, CELL - 1.4,
                CELL - 1.4, 3, 3));
        if (square.type() == SquareType.SAFE) {
            g.setColor(Theme.GOLD);
            g.fill(new Ellipse2D.Double(square.col() * CELL + CELL * 0.27, square.row() * CELL + CELL * 0.27,
                    CELL * 0.46, CELL * 0.46));
        }
    }

    /** The middle: one triangle for each color, on the side of its home column. */
    private static void paintMiddle(Graphics2D g, double cx, Map<PlayerColor, double[]> homeSide) {
        double half = CELL * 1.5;
        for (Map.Entry<PlayerColor, double[]> e : homeSide.entrySet()) {
            double dx = e.getValue()[0];
            double dy = e.getValue()[1];
            boolean flat = Math.abs(dx) > Math.abs(dy);
            double sx = flat ? Math.signum(dx) : 0;
            double sy = flat ? 0 : Math.signum(dy);
            Path2D.Double tri = new Path2D.Double();
            tri.moveTo(cx, cx);
            tri.lineTo(cx + sx * half - sy * half, cx + sy * half - sx * half);
            tri.lineTo(cx + sx * half + sy * half, cx + sy * half + sx * half);
            tri.closePath();
            g.setColor(Theme.player(e.getKey()));
            g.fill(tri);
        }
    }

    private static Color fill(Square square) {
        return switch (square.type()) {
            case START, HOME, FINISH -> Theme.player(square.owner());
            case ARROW -> Theme.playerLight(square.owner());
            case QUESTION -> Theme.level(square.questionLevel());
            case SURPRISE -> SURPRISE;
            default -> Theme.TILE;
        };
    }

    /**
     * Draws the board lying down, with its middle at (cx, cy).
     *
     * @param half  half the side of the board before it is laid down, in pixels
     * @param turn  how far the board is turned, in radians
     * @param tilt  how flat it looks: 1 is straight from above
     * @param thick thickness of the board in pixels
     * @param light color of the light on the table under the board, or null for none
     */
    static void paint(Graphics2D g0, Difficulty level, double cx, double cy, double half, double turn, double tilt,
                      double thick, Color light, float alpha) {
        BufferedImage top = flat(level);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        SetupScreen.fade(g, alpha);

        // light and shadow on the table
        double reach = half * 1.75;
        double ground = cy + thick + half * 0.16;
        if (light != null) {
            g.setPaint(new RadialGradientPaint(new Rectangle2D.Double(cx - reach, ground - reach * tilt, reach * 2,
                    reach * 2 * tilt), new float[]{0f, 1f}, new Color[]{Theme.alpha(light, 0.5f),
                        Theme.alpha(light, 0f)}, RadialGradientPaint.CycleMethod.NO_CYCLE));
            g.fill(new Ellipse2D.Double(cx - reach, ground - reach * tilt, reach * 2, reach * 2 * tilt));
        }
        double dark = half * 1.45;
        g.setPaint(new RadialGradientPaint(new Rectangle2D.Double(cx - dark, ground - dark * tilt, dark * 2,
                dark * 2 * tilt), new float[]{0.45f, 1f}, new Color[]{new Color(0, 0, 0, 150), new Color(0, 0, 0, 0)},
                RadialGradientPaint.CycleMethod.NO_CYCLE));
        g.fill(new Ellipse2D.Double(cx - dark, ground - dark * tilt, dark * 2, dark * 2 * tilt));

        AffineTransform lay = new AffineTransform();
        lay.translate(cx, cy);
        lay.scale(1, tilt);
        lay.rotate(turn);

        // the sides we can see: the ones that face down the screen
        double inner = half * (1 - (double) EDGE * 2 / top.getWidth());
        Point2D.Double[] corner = corners(lay, inner * 0.97);
        for (int i = 0; i < 4; i++) {
            Point2D.Double a = corner[i];
            Point2D.Double b = corner[(i + 1) % 4];
            if ((a.y + b.y) / 2 <= cy) {
                continue;
            }
            // the side that looks more to the left gets more light
            double left = (a.x + b.x) / 2 < cx ? 0.22 : 0.42;
            g.setColor(Theme.mix(Theme.SLAB_EDGE, Color.BLACK, (float) left));
            g.fill(wall(a, b, thick));
        }

        lay.translate(-half, -half);
        lay.scale(half * 2 / top.getWidth(), half * 2 / top.getHeight());
        g.drawImage(top, lay, null);
        g.dispose();
    }

    /** Where the four corners of the board are once it is laid down. */
    private static Point2D.Double[] corners(AffineTransform lay, double half) {
        Point2D.Double[] corner = new Point2D.Double[4];
        double[][] at = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            corner[i] = new Point2D.Double();
            lay.transform(new Point2D.Double(at[i][0] * half, at[i][1] * half), corner[i]);
        }
        return corner;
    }

    /** One side of the board, from corner a to corner b. */
    private static Path2D.Double wall(Point2D.Double a, Point2D.Double b, double thick) {
        Path2D.Double wall = new Path2D.Double();
        wall.moveTo(a.x, a.y);
        wall.lineTo(b.x, b.y);
        wall.lineTo(b.x, b.y + thick);
        wall.lineTo(a.x, a.y + thick);
        wall.closePath();
        return wall;
    }
}
