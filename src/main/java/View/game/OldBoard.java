package View.game;

import Model.Piece;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import View.MainFrame;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collection;

/**
 * The board of iteration 3, seen from above: a cream board on dark teal, with
 * round pieces. It shows the same squares and the same pieces as
 * {@link DamascusBoard}; {@link BoardView} asks one of the two.
 *
 * <p>Nothing on it moves by itself, so it is drawn once into a picture and
 * only the pieces are drawn every time.
 */
final class OldBoard {
    private final BoardView view;
    private final int n;
    private final int off;
    private Projection projection = Projection.flat(0, 0, 1);
    private double cell;
    private double ox;
    private double oy;
    private BufferedImage board;
    private String boardOf = "";
    private BufferedImage room;
    private String roomOf = "";

    OldBoard(BoardView view) {
        this.view = view;
        this.n = view.n;
        this.off = view.off;
    }

    /** The board lies in the middle of its part of the window. */
    Projection projection() {
        int up = MainFrame.titleBarInset() + 10;
        int w = view.getWidth() - 18;
        int h = view.getHeight() - up - 18;
        cell = Math.max(1, Math.min(w, h) * 0.96 / (n + 0.7));
        ox = 18 + (w - cell * n) / 2;
        oy = up + (h - cell * n) / 2;
        projection = Projection.flat(ox, oy, cell);
        return projection;
    }

    /** The nearest piece under the mouse, or null. */
    Piece pieceAt(int x, int y, Collection<Piece> all) {
        Piece best = null;
        double nearest = cell * 0.5;
        for (Piece piece : all) {
            Point2D.Double p = view.pointOf(piece);
            double d = Math.hypot(px(p.x) - x, py(p.y) - y);
            if (d < nearest) {
                nearest = d;
                best = piece;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ painting

    /** Dark teal with a soft light in every player color; the one whose turn it is shines more. */
    void paintRoom(Graphics2D g, int w, int h) {
        String now = w + "/" + h + "/" + view.turn;
        if (!now.equals(roomOf)) {
            // soft lights need few pixels
            room = new BufferedImage(Math.max(1, w / 3), Math.max(1, h / 3), BufferedImage.TYPE_INT_RGB);
            Graphics2D gr = Theme.quality(room.createGraphics());
            gr.scale(room.getWidth() / (double) w, room.getHeight() / (double) h);
            lights(gr, w, h);
            gr.dispose();
            roomOf = now;
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(room, 0, 0, w, h, null);
    }

    private void lights(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, Theme.INK_2, 0, h, Theme.INK));
        g.fillRect(0, 0, w, h);
        for (PlayerColor color : PlayerColor.values()) {
            int corner = color.quadrant();
            double x = corner == 0 || corner == 3 ? 0.12 : 0.88;
            double y = corner == 0 || corner == 1 ? 0.1 : 0.9;
            float strength = view.turn == null ? 0.13f : view.turn == color ? 0.32f : 0.06f;
            glow(g, w * x, h * y, Math.max(w, h) * 0.55, Theme.player(color), strength);
        }
        glow(g, w * 0.42, h * 0.48, Math.min(w, h) * 0.6, new Color(0x2A6A70), 0.22f);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), (float) (Math.hypot(w, h) * 0.62),
                new float[]{0.45f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 150)}));
        g.fillRect(0, 0, w, h);
    }

    private static void glow(Graphics2D g, double cx, double cy, double r, Color c, float alpha) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 0.5f, 1f},
                new Color[]{Theme.alpha(c, alpha), Theme.alpha(c, alpha * 0.3f), Theme.alpha(c, 0)}));
        g.fill(new Rectangle2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    /** Draws both big pictures and keeps them. */
    void ahead(int w, int h, double scale) {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        g.scale(scale, scale);
        paintRoom(g, w, h);
        paintBoard(g);
        g.dispose();
    }

    void paintBoard(Graphics2D g) {
        double scale = g.getTransform().getScaleX();
        double m = cell * 1.7;
        Rectangle place = new Rectangle2D.Double(ox - m, oy - m, cell * n + m * 2, cell * n + m * 2).getBounds();
        String now = place + "/" + scale;
        if (!now.equals(boardOf)) {
            board = new BufferedImage((int) Math.ceil(place.width * scale), (int) Math.ceil(place.height * scale),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D gb = Theme.quality(board.createGraphics());
            gb.scale(scale, scale);
            gb.translate(-place.x, -place.y);
            paintSlab(gb);
            for (PlayerColor color : PlayerColor.values()) {
                paintCastle(gb, color);
            }
            for (Square square : view.board.squares()) {
                paintSquare(gb, square);
            }
            paintCenter(gb);
            gb.dispose();
            boardOf = now;
        }
        g.drawImage(board, place.x, place.y, place.width, place.height, null);
    }

    void paintPieces(Graphics2D g, PiecePainter pieces) {
        pieces.paint(g, (gp, piece, x, y, d, alpha, lift) -> paintPiece(gp, piece.color(), x, y - lift, d, alpha));
    }

    /** A round piece with a shadow, a light spot and a ring. */
    private static void paintPiece(Graphics2D g0, PlayerColor color, double cx, double cy, double d, float alpha) {
        if (alpha <= 0 || d <= 0.5) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1, alpha)));
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - d * 0.5, cy + d * 0.1, d, d * 0.42));
        double r = d / 2;
        g.translate(cx, cy - d * 0.08);
        g.setColor(deep);
        g.fill(new Ellipse2D.Double(-r, -r + d * 0.1, d, d));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-r * 0.35, -r * 0.45), (float) (r * 1.6),
                new float[]{0f, 0.55f, 1f}, new Color[]{Theme.mix(base, Color.WHITE, 0.45f), base, deep}));
        g.fill(new Ellipse2D.Double(-r, -r, d, d));
        double in = r * 0.58;
        g.setColor(Theme.alpha(Color.WHITE, 0.92f));
        g.setStroke(new BasicStroke((float) (d * 0.07)));
        g.draw(new Ellipse2D.Double(-in, -in, in * 2, in * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-in * 0.3, -in * 0.3), (float) (in * 1.3),
                new float[]{0f, 1f}, new Color[]{Theme.mix(base, Color.WHITE, 0.3f), Theme.mix(base, deep, 0.3f)}));
        g.fill(new Ellipse2D.Double(-in * 0.8, -in * 0.8, in * 1.6, in * 1.6));
        g.setColor(Theme.alpha(Color.WHITE, 0.55f));
        g.fill(new Ellipse2D.Double(-r * 0.62, -r * 0.78, r * 0.62, r * 0.36));
        g.dispose();
    }

    /** The cream board under everything, with a soft shadow. */
    private void paintSlab(Graphics2D g) {
        double m = cell * 0.32;
        double x = ox - m;
        double y = oy - m;
        double s = cell * n + m * 2;
        for (int i = 8; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 14));
            double spread = i * cell * 0.09;
            g.fill(round(x - spread * 0.6, y - spread * 0.2 + cell * 0.25, s + spread * 1.2, cell * 1.2 + spread));
        }
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(Theme.SLAB, Color.WHITE, 0.35f), (float) x,
                (float) (y + s), Theme.mix(Theme.SLAB, Theme.SLAB_EDGE, 0.5f)));
        g.fill(round(x, y, s, cell * 1.1));
        g.setColor(Theme.alpha(Color.WHITE, 0.7f));
        g.setStroke(new BasicStroke((float) (cell * 0.04)));
        g.draw(round(x + cell * 0.04, y + cell * 0.04, s - cell * 0.08, cell));
        g.setColor(Theme.alpha(Theme.SLAB_EDGE, 0.8f));
        g.setStroke(new BasicStroke(1f));
        g.draw(round(x, y, s, cell * 1.1));
    }

    /** A castle of 6 x 6 squares in the corner of the player, with 4 round places for the pieces. */
    private void paintCastle(Graphics2D g, PlayerColor color) {
        Point2D.Double a = view.rot(off, off, color.quadrant());
        Point2D.Double b = view.rot(off + 6, off + 6, color.quadrant());
        double x = px(Math.min(a.x, b.x) + 0.1);
        double y = py(Math.min(a.y, b.y) + 0.1);
        double s = cell * 5.8;
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(base, Color.WHITE, 0.12f), (float) (x + s),
                (float) (y + s), deep));
        g.fill(round(x, y, s, cell * 0.9));
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke((float) (cell * 0.03)));
        g.draw(round(x + cell * 0.05, y + cell * 0.05, s - cell * 0.1, cell * 0.8));

        double in = cell * 0.9;
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(round(x + in, y + in + cell * 0.06, s - in * 2, cell * 0.8));
        g.setPaint(new GradientPaint((float) x, (float) (y + in), Theme.TILE, (float) x, (float) (y + s - in),
                Theme.mix(Theme.TILE, Theme.SLAB, 0.6f)));
        g.fill(round(x + in, y + in, s - in * 2, cell * 0.8));
        for (int i = 0; i < 4; i++) {
            Point2D.Double p = view.castleSlot(color, i);
            double r = cell * 0.5;
            Ellipse2D place = new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2);
            g.setColor(Theme.alpha(deep, 0.16f));
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r + cell * 0.04, r * 2, r * 2));
            g.setColor(Theme.playerLight(color));
            g.fill(place);
            g.setColor(Theme.alpha(deep, 0.35f));
            g.setStroke(new BasicStroke((float) (cell * 0.04)));
            g.draw(place);
        }
    }

    /** One square. Special squares have a sign and not only a color (P-BRD-6). */
    private void paintSquare(Graphics2D g, Square square) {
        double pad = cell * 0.055;
        double x = px(square.col()) + pad;
        double y = py(square.row()) + pad;
        double s = cell - pad * 2;
        double arc = cell * 0.26;
        Color fill = switch (square.type()) {
            case START -> Theme.player(square.owner());
            case HOME -> Theme.mix(Theme.player(square.owner()), Color.WHITE, 0.08f);
            case ARROW -> Theme.playerLight(square.owner());
            case QUESTION -> BoardView.questionColor(square.questionLevel());
            case SURPRISE -> BoardView.SURPRISE_FILL;
            default -> Theme.TILE;
        };
        // a darker copy a bit lower, so the square looks pressed into the board
        g.setColor(Theme.mix(fill, Color.BLACK, 0.16f));
        g.fill(round(x, y + cell * 0.035, s, arc));
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(fill, Color.WHITE, 0.18f), (float) x,
                (float) (y + s), fill));
        g.fill(round(x, y, s, arc));
        if (square.owner() == null && square.type() != SquareType.QUESTION && square.type() != SquareType.SURPRISE) {
            g.setColor(Theme.TILE_LINE);
            g.setStroke(new BasicStroke(1f));
            g.draw(round(x, y, s, arc));
        }
        paintSign(g, square, x, y, s);
    }

    private void paintSign(Graphics2D g, Square square, double x, double y, double s) {
        double size = s * 0.62;
        double sx = x + (s - size) / 2;
        double sy = y + (s - size) / 2;
        switch (square.type()) {
            case SAFE -> {
                GeneralPath star = Icons.star(x + s / 2, y + s * 0.52, s * 0.36, s * 0.16);
                g.setColor(new Color(0xF6C54B));
                g.fill(star);
                g.setColor(new Color(0xA77A12));
                g.setStroke(new BasicStroke((float) (cell * 0.035), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(star);
            }
            case START -> Icons.draw(g, Icon.HASH, sx, sy, size, Color.WHITE);
            case ARROW -> {
                // it points into the home column of its color
                Graphics2D ga = (Graphics2D) g.create();
                ga.rotate(square.owner().quadrant() * Math.PI / 2, x + s / 2, y + s / 2);
                Icons.draw(ga, Icon.ARROW, sx, sy, size, Theme.playerDeep(square.owner()));
                ga.dispose();
            }
            case HOME -> {
                g.setColor(Theme.alpha(Color.WHITE, 0.35f));
                g.fill(new Ellipse2D.Double(x + s * 0.4, y + s * 0.4, s * 0.2, s * 0.2));
            }
            case QUESTION -> {
                // one dot easy, two medium, three hard: the level doesn't depend on the color only
                Icons.draw(g, Icon.QUESTION, x + s * 0.22, y + s * 0.08, s * 0.56, Color.WHITE);
                int dots = square.questionLevel().steps();
                double d = s * 0.11;
                double gap = s * 0.06;
                double from = x + (s - dots * d - (dots - 1) * gap) / 2;
                g.setColor(Theme.alpha(Color.WHITE, 0.9f));
                for (int i = 0; i < dots; i++) {
                    g.fill(new Ellipse2D.Double(from + i * (d + gap), y + s * 0.74, d, d));
                }
            }
            case SURPRISE -> Icons.draw(g, Icon.GIFT, sx, sy, size, Color.WHITE);
            default -> { }
        }
    }

    /** The finish in the middle: four triangles in the colors of the players and a crown. */
    private void paintCenter(Graphics2D g) {
        double mid = n / 2.0;
        for (PlayerColor color : PlayerColor.values()) {
            Point2D.Double a = view.rot(off + 6, off + 6, color.quadrant());
            Point2D.Double b = view.rot(off + 6, off + 9, color.quadrant());
            GeneralPath part = new GeneralPath();
            part.moveTo(px(a.x), py(a.y));
            part.lineTo(px(b.x), py(b.y));
            part.lineTo(px(mid), py(mid));
            part.closePath();
            g.setPaint(new GradientPaint((float) px((a.x + b.x) / 2), (float) py((a.y + b.y) / 2),
                    Theme.mix(Theme.player(color), Color.WHITE, 0.15f), (float) px(mid), (float) py(mid),
                    Theme.playerDeep(color)));
            g.fill(part);
            g.setColor(Theme.alpha(Color.WHITE, 0.6f));
            g.setStroke(new BasicStroke((float) (cell * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(part);
        }
        double r = cell * 0.42;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px(mid) - r * 0.3, py(mid) - r * 0.3), (float) (r * 1.4),
                new float[]{0, 1}, new Color[]{Color.WHITE, Theme.SLAB}));
        g.fill(new Ellipse2D.Double(px(mid) - r, py(mid) - r, r * 2, r * 2));
        Icons.draw(g, Icon.CROWN, px(mid) - r * 0.62, py(mid) - r * 0.66, r * 1.24, new Color(0xC8952A));
    }

    private static RoundRectangle2D round(double x, double y, double s, double arc) {
        return new RoundRectangle2D.Double(x, y, s, s, arc, arc);
    }

    private double px(double gx) {
        return ox + gx * cell;
    }

    private double py(double gy) {
        return oy + gy * cell;
    }
}
