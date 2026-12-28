package View.screens;

import Model.Game;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import Model.ThousandGames;
import View.ui.Theme;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Draws all the games as small boards. What is the same on every board is drawn once and then copied. */
final class ThousandBoards {
    static final int COLUMNS = 40;
    /** The free place between two boards, in parts of the place of one. */
    private static final double GAP = 0.13;
    private static final int CELLS = 15;
    /** How much bigger than a square a piece is, so it can be seen on a board of 25 pixels. */
    private static final double DOT = 1.9;
    /** From this size of a board on it is the carved one of the game, and below the other size only plain colors. */
    private static final double CARVED = 210;
    private static final String CARVED_BOARD = "/damascus/board-above.jpg";
    private static final double PLAIN = 70;
    private static final Color GOLD = new Color(0xE9B65A);
    private static final Color WOOD = new Color(0x1C110A);
    private static final Color PATH = new Color(0xD6BE98);
    private static final Color CREAM = new Color(0xFFF0CD);
    private static final double[][] CROWN = {{3.2, 10.4}, {2.6, 4.4}, {5.4, 7}, {7.5, 3.4}, {9.6, 7}, {12.4, 4.4},
            {11.8, 10.4}};

    /** The pictures for boards of one size. */
    private int madeFor;
    private BufferedImage empty;
    private BufferedImage above;
    private final Map<PlayerColor, BufferedImage> won = new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, BufferedImage> dots = new EnumMap<>(PlayerColor.class);

    /**
     * @param place the size of the place of one board, in pixels
     * @param w     nothing right of this has to be drawn
     */
    void paint(Graphics2D g, ThousandGames games, double x, double y, double place, int w, int h) {
        int size = Math.max(4, (int) Math.round(place * (1 - GAP)));
        prepare(size);
        for (int i = 0; i < games.size(); i++) {
            int left = (int) Math.round(x + i % COLUMNS * place);
            int top = (int) Math.round(y + i / COLUMNS * place);
            if (left + size > 0 && top + size > 0 && left < w && top < h) {
                PlayerColor winner = games.winner(i);
                g.drawImage(winner == null ? empty : crowned(winner, size), left, top, null);
                if (winner == null) {
                    pieces(g, games.game(i), left, top, size / (double) CELLS);
                }
            }
        }
    }

    private void pieces(Graphics2D g, Game game, int left, int top, double cell) {
        for (Player player : game.players()) {
            BufferedImage dot = dots.get(player.color());
            int number = 0;
            for (Piece piece : player.pieces()) {
                double[] at = place(game, player.color(), piece, number++);
                g.drawImage(dot, (int) Math.round(left + at[0] * cell - dot.getWidth() / 2.0),
                        (int) Math.round(top + at[1] * cell - dot.getHeight() / 2.0), null);
            }
        }
    }

    /** Where a piece stands, in squares from the top left corner. */
    private static double[] place(Game game, PlayerColor color, Piece piece, int number) {
        Square square = piece.inCastle() ? null : game.squareOf(piece);
        if (square != null) {
            return new double[] {square.col() + 0.5, square.row() + 0.5};
        }
        double[] corner = corner(color);
        return new double[] {corner[0] + 2 + number % 2 * 2, corner[1] + 2 + number / 2 * 2};
    }

    private static double[] corner(PlayerColor color) {
        return switch (color) {
            case RED -> new double[] {0, 0};
            case GREEN -> new double[] {9, 0};
            case YELLOW -> new double[] {9, 9};
            case BLUE -> new double[] {0, 9};
        };
    }

    private void prepare(int size) {
        if (size == madeFor) {
            return;
        }
        madeFor = size;
        won.clear();
        double cell = size / (double) CELLS;
        empty = picture(size, Transparency.OPAQUE);
        Graphics2D g = pen(empty);
        g.scale(cell, cell);
        board(g);
        double carved = carved(size);
        if (carved > 0) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) carved));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(above(size), 0, 0, CELLS, CELLS, null);
        }
        g.dispose();
        for (PlayerColor color : PlayerColor.values()) {
            dots.put(color, dot(cell, Theme.player(color), carved(size)));
        }
    }

    /** 0 = plain colors, 1 = the carved board. */
    private static double carved(int size) {
        return Math.max(0, Math.min(1, (size - PLAIN) / (CARVED - PLAIN)));
    }

    /** The carved board from above, halved until it is near the wanted size, so its lines don't flicker. */
    private BufferedImage above(int size) {
        if (above == null) {
            try {
                above = ImageIO.read(Objects.requireNonNull(ThousandBoards.class.getResource(CARVED_BOARD)));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        while (above.getWidth() / 2 >= size) { // the boards only get smaller
            int half = above.getWidth() / 2;
            BufferedImage img = picture(half, Transparency.OPAQUE);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(above, 0, 0, half, half, null);
            g.dispose();
            above = img;
        }
        return above;
    }

    private BufferedImage crowned(PlayerColor winner, int size) {
        return won.computeIfAbsent(winner, c -> crown(size, size / (double) CELLS, Theme.player(c)));
    }

    private static void board(Graphics2D g) {
        fill(g, WOOD, 0, 0, CELLS, CELLS);
        fill(g, PATH, 6, 0, 3, CELLS);
        fill(g, PATH, 0, 6, CELLS, 3);
        for (PlayerColor color : PlayerColor.values()) {
            double[] c = corner(color);
            Color strong = Theme.player(color);
            fill(g, Theme.mix(strong, Color.BLACK, 0.42f), c[0], c[1], 6, 6);
            fill(g, Theme.mix(strong, Color.BLACK, 0.72f), c[0] + 1, c[1] + 1, 4, 4);
        }
        fill(g, Theme.player(PlayerColor.RED), 1, 7, 5, 1);
        fill(g, Theme.player(PlayerColor.GREEN), 7, 1, 1, 5);
        fill(g, Theme.player(PlayerColor.YELLOW), 9, 7, 5, 1);
        fill(g, Theme.player(PlayerColor.BLUE), 7, 9, 1, 5);
        fill(g, WOOD, 6, 6, 3, 3);
    }

    private static void fill(Graphics2D g, Color color, double x, double y, double w, double h) {
        g.setColor(color);
        g.fill(new Rectangle2D.Double(x, y, w, h));
    }

    private static BufferedImage crown(int size, double cell, Color color) {
        BufferedImage img = picture(size, Transparency.OPAQUE);
        Graphics2D g = pen(img);
        g.setColor(Theme.mix(color, Color.BLACK, 0.12f));
        g.fillRect(0, 0, size, size);
        g.scale(cell, cell);
        Path2D shape = new Path2D.Double();
        shape.moveTo(CROWN[0][0], CROWN[0][1]);
        for (double[] p : CROWN) {
            shape.lineTo(p[0], p[1]);
        }
        shape.closePath();
        g.setColor(CREAM);
        g.fill(shape);
        g.fill(new Rectangle2D.Double(3.2, 11, 8.6, 1));
        g.dispose();
        return img;
    }

    /** A piece from above: glass in a gold ring. On a small board it is bigger and plain. */
    private static BufferedImage dot(double cell, Color color, double carved) {
        double wide = cell * (DOT - (DOT - 1) * carved);
        int size = (int) Math.ceil(wide) + 2;
        double middle = size / 2.0;
        BufferedImage img = picture(size, Transparency.TRANSLUCENT);
        Graphics2D g = pen(img);
        double r = wide / 2 - cell * 0.13;
        Ellipse2D round = new Ellipse2D.Double(middle - r, middle - r, 2 * r, 2 * r);
        g.setColor(color);
        g.fill(round);
        if (carved > 0) {
            g.setPaint(new RadialGradientPaint((float) (middle - r * 0.3), (float) (middle - r * 0.35), (float) (r * 1.5),
                    new float[] {0, 0.35f, 1}, new Color[] {Theme.alpha(Color.WHITE, (float) (0.75 * carved)),
                            Theme.alpha(color, 0), Theme.alpha(Color.BLACK, (float) (0.62 * carved))}));
            g.fill(round);
        }
        g.setColor(Theme.mix(CREAM, GOLD, (float) carved));
        g.setStroke(new BasicStroke((float) (cell * (0.26 - 0.12 * carved))));
        g.draw(round);
        g.dispose();
        return img;
    }

    private static BufferedImage picture(int size, int kind) {
        return new BufferedImage(size, size,
                kind == Transparency.OPAQUE ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB_PRE);
    }

    private static Graphics2D pen(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }
}
