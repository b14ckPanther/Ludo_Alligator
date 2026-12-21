package View.game;

import Model.Board;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Draws the parts of the board that never move: the cream slab, the four
 * castles, the squares and the finish in the middle. They are drawn once into
 * an image, and the image is only drawn again when the size changes.
 */
final class BoardPainter {
    private final BoardView view;
    private final Board board;
    private final int n;
    private final int off;

    private BufferedImage cache;
    private double cacheScale;
    private int cacheW;
    private int cacheH;

    BoardPainter(BoardView view) {
        this.view = view;
        this.board = view.board;
        this.n = view.n;
        this.off = view.off;
    }

    /** The board image for the current size, made again only when the size or the screen scale changed. */
    BufferedImage image(double scale) {
        if (cache == null || cacheW != view.getWidth() || cacheH != view.getHeight() || cacheScale != scale) {
            cache = renderBoard(scale);
            cacheW = view.getWidth();
            cacheH = view.getHeight();
            cacheScale = scale;
        }
        return cache;
    }

    private double px(double gx) {
        return view.px(gx);
    }

    private double py(double gy) {
        return view.py(gy);
    }

    /** Draws everything that doesn't move into an image (at screen resolution, so it stays sharp). */
    private BufferedImage renderBoard(double scale) {
        int w = (int) Math.ceil(view.getWidth() * scale);
        int h = (int) Math.ceil(view.getHeight() * scale);
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(img.getGraphics());
        g.scale(scale, scale);
        paintSlab(g);
        for (PlayerColor c : PlayerColor.values()) {
            paintCastle(g, c);
        }
        for (Square sq : board.squares()) {
            paintSquare(g, sq);
        }
        paintCenter(g);
        g.dispose();
        return img;
    }

    /** The cream board under everything, with a soft shadow. */
    private void paintSlab(Graphics2D g) {
        double cell = view.cell();
        double m = cell * 0.32;
        double x = px(0) - m;
        double y = py(0) - m;
        double s = cell * n + m * 2;
        for (int i = 8; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 14));
            double spread = i * cell * 0.09;
            g.fill(new RoundRectangle2D.Double(x - spread * 0.6, y - spread * 0.2 + cell * 0.25, s + spread * 1.2,
                    s + spread * 1.2, cell * 1.2 + spread, cell * 1.2 + spread));
        }
        // the side of the board, seen a little from above
        double thick = cell * 0.2;
        g.setPaint(new GradientPaint((float) x, 0, new Color(0x8E8168), (float) (x + s), 0, new Color(0x6F644F)));
        g.fill(new RoundRectangle2D.Double(x, y + thick, s, s, cell * 1.1, cell * 1.1));
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 1, y + thick - 1, s - 2, s, cell * 1.1, cell * 1.1));
        RoundRectangle2D slab = new RoundRectangle2D.Double(x, y, s, s, cell * 1.1, cell * 1.1);
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(Theme.SLAB, Color.WHITE, 0.35f), (float) x,
                (float) (y + s), Theme.mix(Theme.SLAB, Theme.SLAB_EDGE, 0.5f)));
        g.fill(slab);
        g.setColor(Theme.alpha(Color.WHITE, 0.7f));
        g.setStroke(new BasicStroke((float) (cell * 0.04)));
        g.draw(new RoundRectangle2D.Double(x + cell * 0.04, y + cell * 0.04, s - cell * 0.08, s - cell * 0.08, cell, cell));
        g.setColor(Theme.alpha(Theme.SLAB_EDGE, 0.8f));
        g.setStroke(new BasicStroke(1f));
        g.draw(slab);

        // fine grain and a soft light from the top left, so the board looks like a real surface
        Graphics2D gs = (Graphics2D) g.create();
        gs.clip(slab);
        Random grain = new Random(11);
        for (int i = 0; i < 900; i++) {
            double gx = x + grain.nextDouble() * s;
            double gy = y + grain.nextDouble() * s;
            double gr = cell * (0.015 + grain.nextDouble() * 0.03);
            gs.setColor(grain.nextBoolean() ? new Color(120, 98, 60, 16) : new Color(255, 255, 255, 46));
            gs.fill(new Ellipse2D.Double(gx, gy, gr, gr));
        }
        gs.setPaint(new RadialGradientPaint(new Point2D.Double(x + s * 0.22, y + s * 0.16), (float) (s * 0.95),
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(255, 255, 255, 70), new Color(255, 255, 255, 0), new Color(90, 70, 40, 44)}));
        gs.fill(slab);
        // darker line inside the bottom edge: the board has some thickness
        gs.setColor(new Color(110, 90, 60, 70));
        gs.setStroke(new BasicStroke((float) (cell * 0.1)));
        gs.draw(new RoundRectangle2D.Double(x, y - cell * 0.07, s, s, cell * 1.1, cell * 1.1));
        gs.dispose();
    }

    /** A 6x6 castle in the player's corner (inside the outer rings) with 4 round places for the pieces. */
    private void paintCastle(Graphics2D g, PlayerColor color) {
        double cell = view.cell();
        Point2D.Double a = view.rot(off, off, color.quadrant());
        Point2D.Double b = view.rot(off + 6, off + 6, color.quadrant());
        double inset = 0.1;
        double x = px(Math.min(a.x, b.x) + inset);
        double y = py(Math.min(a.y, b.y) + inset);
        double s = cell * (6 - inset * 2);
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);
        // raised plate: soft shadow, dark side, then the top
        g.setColor(new Color(60, 40, 10, 40));
        g.fill(new RoundRectangle2D.Double(x - cell * 0.03, y + cell * 0.12, s + cell * 0.12, s + cell * 0.04, cell * 0.95, cell * 0.95));
        g.setColor(Theme.mix(deep, Color.BLACK, 0.3f));
        g.fill(new RoundRectangle2D.Double(x, y + cell * 0.09, s, s, cell * 0.9, cell * 0.9));
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(base, Color.WHITE, 0.12f), (float) (x + s),
                (float) (y + s), deep));
        g.fill(new RoundRectangle2D.Double(x, y, s, s, cell * 0.9, cell * 0.9));
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke((float) (cell * 0.03)));
        g.draw(new RoundRectangle2D.Double(x + cell * 0.05, y + cell * 0.05, s - cell * 0.1, s - cell * 0.1,
                cell * 0.8, cell * 0.8));
        // glossy band over the top of the castle
        Graphics2D gc = (Graphics2D) g.create();
        gc.clip(new RoundRectangle2D.Double(x, y, s, s, cell * 0.9, cell * 0.9));
        gc.setPaint(new GradientPaint((float) x, (float) y, new Color(255, 255, 255, 80), (float) x,
                (float) (y + s * 0.43), new Color(255, 255, 255, 0)));
        gc.fill(new Ellipse2D.Double(x - s * 0.3, y - s * 0.62, s * 1.6, s * 1.05));
        gc.setColor(new Color(0, 0, 0, 34));
        gc.setStroke(new BasicStroke((float) (cell * 0.12)));
        gc.draw(new RoundRectangle2D.Double(x, y - cell * 0.08, s, s, cell * 0.9, cell * 0.9));
        gc.dispose();

        double yi = cell * 0.9;
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new RoundRectangle2D.Double(x + yi, y + yi + cell * 0.06, s - yi * 2, s - yi * 2, cell * 0.8, cell * 0.8));
        g.setPaint(new GradientPaint((float) x, (float) (y + yi), Theme.TILE, (float) x, (float) (y + s - yi),
                Theme.mix(Theme.TILE, Theme.SLAB, 0.6f)));
        g.fill(new RoundRectangle2D.Double(x + yi, y + yi, s - yi * 2, s - yi * 2, cell * 0.8, cell * 0.8));

        for (int i = 0; i < 4; i++) {
            Point2D.Double p = view.castleSlot(color, i);
            double r = cell * 0.5;
            g.setColor(Theme.alpha(deep, 0.16f));
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r + cell * 0.04, r * 2, r * 2));
            // a shallow pit: darker at the top, lighter at the bottom
            g.setPaint(new GradientPaint(0, (float) (py(p.y) - r), Theme.mix(Theme.playerLight(color), deep, 0.22f), 0,
                    (float) (py(p.y) + r), Theme.mix(Theme.playerLight(color), Color.WHITE, 0.4f)));
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
            g.setColor(Theme.alpha(deep, 0.35f));
            g.setStroke(new BasicStroke((float) (cell * 0.04)));
            g.draw(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
        }
    }

    /**
     * One square. Special squares get a symbol and not only a color, so
     * color-blind players can tell them apart (P-BRD-6): # start, star safe,
     * arrow for the turn into the home column, ? with 1-3 dots for questions
     * and a gift for surprises.
     */
    private void paintSquare(Graphics2D g, Square sq) {
        double cell = view.cell();
        double pad = cell * 0.055;
        double x = px(sq.col()) + pad;
        double y = py(sq.row()) + pad;
        double s = cell - pad * 2;
        double arc = cell * 0.26;
        Color fill = switch (sq.type()) {
            case START -> Theme.player(sq.owner());
            case HOME -> Theme.mix(Theme.player(sq.owner()), Color.WHITE, 0.08f);
            case ARROW -> Theme.playerLight(sq.owner());
            case QUESTION -> BoardView.questionColor(sq.questionLevel());
            case SURPRISE -> BoardView.SURPRISE_FILL;
            default -> Theme.TILE;
        };
        // darker copy a bit lower, so the square looks pressed into the board
        g.setColor(Theme.mix(fill, Color.BLACK, 0.16f));
        g.fill(new RoundRectangle2D.Double(x, y + cell * 0.035, s, s, arc, arc));
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(fill, Color.WHITE, 0.18f), (float) x,
                (float) (y + s), fill));
        RoundRectangle2D tile = new RoundRectangle2D.Double(x, y, s, s, arc, arc);
        g.fill(tile);
        // glossy top and a soft shade at the bottom, like an enamel tile
        boolean plain = sq.owner() == null && sq.type() != SquareType.QUESTION && sq.type() != SquareType.SURPRISE;
        g.setPaint(new GradientPaint(0, (float) (y + s * 0.5), new Color(40, 30, 10, 0), 0, (float) (y + s),
                new Color(40, 30, 10, plain ? 20 : 44)));
        g.fill(tile);
        g.setPaint(new GradientPaint(0, (float) y, new Color(255, 255, 255, 96), 0, (float) (y + s * 0.5),
                new Color(255, 255, 255, 6)));
        g.fill(new RoundRectangle2D.Double(x + s * 0.07, y + s * 0.06, s * 0.86, s * 0.42, arc * 0.75, arc * 0.75));
        if (sq.owner() == null && sq.type() != SquareType.QUESTION && sq.type() != SquareType.SURPRISE) {
            g.setColor(Theme.TILE_LINE);
            g.setStroke(new BasicStroke(1f));
            g.draw(tile);
        }

        double is = s * 0.62;
        double ix = x + (s - is) / 2;
        double iy = y + (s - is) / 2;
        switch (sq.type()) {
            case SAFE -> {
                GeneralPath star = Icons.star(x + s / 2, y + s / 2 + s * 0.02, s * 0.36, s * 0.16);
                g.setColor(new Color(0xF6C54B));
                g.fill(star);
                g.setColor(new Color(0xA77A12));
                g.setStroke(new BasicStroke((float) (cell * 0.035), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(star);
            }
            case START -> Icons.draw(g, Icon.HASH, ix, iy, is, Color.WHITE);
            case ARROW -> {
                // the arrow points into the color's home column
                Graphics2D ga = (Graphics2D) g.create();
                ga.rotate(sq.owner().quadrant() * Math.PI / 2, x + s / 2, y + s / 2);
                Icons.draw(ga, Icon.ARROW, ix, iy, is, Theme.playerDeep(sq.owner()));
                ga.dispose();
            }
            case HOME -> {
                g.setColor(Theme.alpha(Color.WHITE, 0.35f));
                g.fill(new Ellipse2D.Double(x + s * 0.4, y + s * 0.4, s * 0.2, s * 0.2));
            }
            case QUESTION -> {
                // "?" and one dot per step (1 easy, 2 medium, 3 hard), so the level doesn't depend on color only
                double qs = s * 0.56;
                Icons.draw(g, Icon.QUESTION, x + (s - qs) / 2, y + s * 0.08, qs, Color.WHITE);
                int dots = sq.questionLevel().steps();
                double d = s * 0.11;
                double gap = s * 0.06;
                double startX = x + (s - dots * d - (dots - 1) * gap) / 2;
                g.setColor(Theme.alpha(Color.WHITE, 0.9f));
                for (int i = 0; i < dots; i++) {
                    g.fill(new Ellipse2D.Double(startX + i * (d + gap), y + s * 0.74, d, d));
                }
            }
            // the gift on a surprise square moves, so it is drawn in AmbientPainter
            default -> { }
        }
    }

    /** The finish in the middle: four triangles in the player colors and a crown. */
    private void paintCenter(Graphics2D g) {
        double cell = view.cell();
        double mid = n / 2.0;
        for (PlayerColor color : PlayerColor.values()) {
            Point2D.Double a = view.rot(off + 6, off + 6, color.quadrant());
            Point2D.Double b = view.rot(off + 6, off + 9, color.quadrant());
            GeneralPath tri = new GeneralPath();
            tri.moveTo(px(a.x), py(a.y));
            tri.lineTo(px(b.x), py(b.y));
            tri.lineTo(px(mid), py(mid));
            tri.closePath();
            Color base = Theme.player(color);
            g.setPaint(new GradientPaint((float) px((a.x + b.x) / 2), (float) py((a.y + b.y) / 2),
                    Theme.mix(base, Color.WHITE, 0.15f), (float) px(mid), (float) py(mid), Theme.playerDeep(color)));
            g.fill(tri);
            g.setColor(Theme.alpha(Color.WHITE, 0.6f));
            g.setStroke(new BasicStroke((float) (cell * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(tri);
        }
        double r = cell * 0.42;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px(mid) - r * 0.3, py(mid) - r * 0.3), (float) (r * 1.4),
                new float[]{0, 1}, new Color[]{Color.WHITE, Theme.SLAB}));
        g.fill(new Ellipse2D.Double(px(mid) - r, py(mid) - r, r * 2, r * 2));
        Icons.draw(g, Icon.CROWN, px(mid) - r * 0.62, py(mid) - r * 0.66, r * 1.24, new Color(0xC8952A));
        g.setColor(Theme.alpha(new Color(0xC8952A), 0.55f));
        g.setStroke(new BasicStroke((float) (cell * 0.035)));
        g.draw(new Ellipse2D.Double(px(mid) - r, py(mid) - r, r * 2, r * 2));
    }
}
