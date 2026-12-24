package View.screens;

import Model.PlayerColor;
import View.game.Piece3D;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The drawing kit of the guide. Its pictures use the same things the player
 * sees in a game: the cream board, the glossy squares with their symbols,
 * the 3D pawns and the dice. Here they can be drawn anywhere and at any
 * moment of a small animation.
 */
final class GuideArt {
    /** The board pieces of the guide are turned a little and seen from above, like a board on a table. */
    private static final double TURN = Math.toRadians(-11);
    private static final double FLAT = 0.72;
    /** A pawn is this much of a square wide, as on the game board. */
    private static final double PAWN = 0.74;

    static final Color SURPRISE = new Color(0x8B5CF6);
    static final Color BOOST = new Color(0x9B7BFF);
    private static final Color STAR_FILL = new Color(0xF6C54B);
    private static final Color STAR_LINE = new Color(0xA77A12);

    /** What is printed on a square. */
    enum Mark { NONE, START, STAR, ARROW, HOME, QUESTION, GIFT }

    private GuideArt() { }

    // ------------------------------------------------------------ the board

    /**
     * A flat piece of board on the screen. Things on it are placed in squares:
     * (0, 0) is its top left corner and every square is 1 wide and 1 high.
     */
    static final class Plane {
        private final AffineTransform toScreen = new AffineTransform();
        private final double cell;

        /** A board of cols x rows squares with its middle at (cx, cy); cell is the width of one square. */
        Plane(double cx, double cy, double cell, double cols, double rows) {
            this.cell = cell;
            toScreen.translate(cx, cy);
            toScreen.scale(1, FLAT);
            toScreen.rotate(TURN);
            toScreen.scale(cell, cell);
            toScreen.translate(-cols / 2, -rows / 2);
        }

        /** The biggest square size with which a cols x rows board fits into width x height. */
        static double fit(double cols, double rows, double width, double height) {
            double c = Math.abs(Math.cos(TURN));
            double s = Math.abs(Math.sin(TURN));
            return Math.min(width / (cols * c + rows * s), height / (FLAT * (cols * s + rows * c)));
        }

        /** How wide a cols x rows board is on the screen with squares of this size. */
        static double width(double cols, double rows, double cell) {
            return cell * (cols * Math.abs(Math.cos(TURN)) + rows * Math.abs(Math.sin(TURN)));
        }

        /** How high it is on the screen. */
        static double height(double cols, double rows, double cell) {
            return cell * FLAT * (cols * Math.abs(Math.sin(TURN)) + rows * Math.abs(Math.cos(TURN)));
        }

        double cell() {
            return cell;
        }

        /** Where a point of the board is on the screen. */
        Point2D.Double at(double gx, double gy) {
            Point2D.Double p = new Point2D.Double(gx, gy);
            toScreen.transform(p, p);
            return p;
        }

        /** Graphics that draw on the board, in squares. Dispose it after use. */
        Graphics2D on(Graphics2D g) {
            Graphics2D gp = (Graphics2D) g.create();
            gp.transform(toScreen);
            return gp;
        }

        Shape onScreen(Shape inSquares) {
            return toScreen.createTransformedShape(inSquares);
        }
    }

    /** A pool of light on the table under a board of cols x rows squares, in the chapter's color. */
    static void light(Graphics2D g, Plane p, double cols, double rows, Color light, double strength) {
        if (strength <= 0.01) {
            return;
        }
        Point2D.Double c = p.at(cols / 2, rows / 2);
        double r = Math.max(Plane.width(cols, rows, p.cell()), Plane.height(cols, rows, p.cell())) * 0.66;
        c.y += p.cell() * 0.4;
        g.setPaint(new RadialGradientPaint(c, (float) r, new float[]{0f, 0.55f, 1f},
                new Color[]{Theme.alpha(light, (float) (0.30 * strength)), Theme.alpha(light, (float) (0.10 * strength)),
                    Theme.alpha(light, 0f)}));
        g.fill(new Ellipse2D.Double(c.x - r, c.y - r * 0.62, r * 2, r * 1.24));
    }

    /** The cream slab under the squares, with its side and a soft shadow on the table. */
    static void slab(Graphics2D g, Plane p, double x, double y, double w, double h, double round) {
        slab(g, p, new RoundRectangle2D.Double(x, y, w, h, round, round));
    }

    /** The same for a slab of any shape, given in squares. */
    static void slab(Graphics2D g, Plane p, Shape inSquares) {
        Shape top = p.onScreen(inSquares);
        double thick = Math.max(5, p.cell() * 0.2);
        java.awt.geom.Rectangle2D box = top.getBounds2D();
        // shadow on the table: the same shape a bit lower, drawn wider and wider
        Graphics2D gs = (Graphics2D) g.create();
        gs.translate(thick * 0.5, thick * 2.2);
        gs.setColor(new Color(0, 0, 0, 16));
        for (int i = 7; i >= 1; i--) {
            gs.setStroke(new BasicStroke((float) (i * thick * 0.55), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            gs.draw(top);
        }
        gs.setColor(new Color(0, 0, 0, 70));
        gs.fill(top);
        gs.dispose();
        // the side of the board
        for (int k = (int) Math.round(thick); k >= 1; k--) {
            Graphics2D gk = (Graphics2D) g.create();
            gk.translate(0, k);
            gk.setColor(Theme.mix(new Color(0x9A8D73), new Color(0x5F553F), (float) (k / thick)));
            gk.fill(top);
            gk.dispose();
        }
        g.setPaint(new GradientPaint((float) box.getMinX(), (float) box.getMinY(), Theme.mix(Theme.SLAB, Color.WHITE, 0.4f),
                (float) box.getMaxX(), (float) box.getMaxY(), Theme.mix(Theme.SLAB, Theme.SLAB_EDGE, 0.45f)));
        g.fill(top);
        g.setColor(Theme.alpha(Color.WHITE, 0.75f));
        g.setStroke(new BasicStroke(1.3f));
        g.draw(top);
    }

    /**
     * One square, drawn like on the game board: a glossy tile pressed into
     * the slab, with its symbol. gp must come from {@link Plane#on}.
     *
     * @param extra the color of the owner for an arrow (its direction is turns x 90 degrees),
     *              and the number of dots under the ? of a question square
     */
    static void tile(Graphics2D gp, double col, double row, Color fill, Mark mark, Color extra, int turnsOrDots) {
        double pad = 0.055;
        double x = col + pad;
        double y = row + pad;
        double s = 1 - pad * 2;
        double arc = 0.26;
        boolean plain = fill.equals(Theme.TILE);
        gp.setColor(Theme.mix(fill, Color.BLACK, 0.16f));
        gp.fill(new RoundRectangle2D.Double(x, y + 0.035, s, s, arc, arc));
        gp.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(fill, Color.WHITE, 0.18f), (float) x,
                (float) (y + s), fill));
        RoundRectangle2D tile = new RoundRectangle2D.Double(x, y, s, s, arc, arc);
        gp.fill(tile);
        gp.setPaint(new GradientPaint(0, (float) (y + s * 0.5), new Color(40, 30, 10, 0), 0, (float) (y + s),
                new Color(40, 30, 10, plain ? 20 : 44)));
        gp.fill(tile);
        gp.setPaint(new GradientPaint(0, (float) y, new Color(255, 255, 255, 96), 0, (float) (y + s * 0.5),
                new Color(255, 255, 255, 6)));
        gp.fill(new RoundRectangle2D.Double(x + s * 0.07, y + s * 0.06, s * 0.86, s * 0.42, arc * 0.75, arc * 0.75));
        if (plain) {
            gp.setColor(Theme.TILE_LINE);
            gp.setStroke(new BasicStroke(0.02f));
            gp.draw(tile);
        }
        double is = s * 0.62;
        double ix = x + (s - is) / 2;
        double iy = y + (s - is) / 2;
        switch (mark) {
            case STAR -> {
                GeneralPath star = Icons.star(x + s / 2, y + s / 2 + s * 0.02, s * 0.36, s * 0.16);
                gp.setColor(STAR_FILL);
                gp.fill(star);
                gp.setColor(STAR_LINE);
                gp.setStroke(new BasicStroke(0.035f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                gp.draw(star);
            }
            case START -> Icons.draw(gp, Icon.HASH, ix, iy, is, Color.WHITE);
            case ARROW -> {
                Graphics2D ga = (Graphics2D) gp.create();
                ga.rotate(turnsOrDots * Math.PI / 2, x + s / 2, y + s / 2);
                Icons.draw(ga, Icon.ARROW, ix, iy, is, extra);
                ga.dispose();
            }
            case HOME -> {
                gp.setColor(Theme.alpha(Color.WHITE, 0.35f));
                gp.fill(new Ellipse2D.Double(x + s * 0.4, y + s * 0.4, s * 0.2, s * 0.2));
            }
            case QUESTION -> {
                double qs = s * 0.56;
                Icons.draw(gp, Icon.QUESTION, x + (s - qs) / 2, y + s * 0.08, qs, Color.WHITE);
                double d = s * 0.11;
                double gap = s * 0.06;
                double startX = x + (s - turnsOrDots * d - (turnsOrDots - 1) * gap) / 2;
                gp.setColor(Theme.alpha(Color.WHITE, 0.9f));
                for (int i = 0; i < turnsOrDots; i++) {
                    gp.fill(new Ellipse2D.Double(startX + i * (d + gap), y + s * 0.74, d, d));
                }
            }
            case GIFT -> Icons.draw(gp, Icon.GIFT, ix, iy, is, Color.WHITE);
            default -> { }
        }
    }

    static void tile(Graphics2D gp, double col, double row, Color fill, Mark mark) {
        tile(gp, col, row, fill, mark, null, 0);
    }

    /**
     * A castle: the raised plate in the player's color with four round places
     * for the pieces. It covers size x size squares from (x, y); the places are
     * given by {@link #castleSlot}.
     */
    static void castle(Graphics2D gp, PlayerColor color, double x, double y, double size) {
        double u = size / 6;
        double in = 0.1 * u;
        x += in;
        y += in;
        double s = size - in * 2;
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);
        gp.setColor(Theme.mix(deep, Color.BLACK, 0.3f));
        gp.fill(new RoundRectangle2D.Double(x, y + u * 0.09, s, s, u * 0.9, u * 0.9));
        gp.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(base, Color.WHITE, 0.12f), (float) (x + s),
                (float) (y + s), deep));
        gp.fill(new RoundRectangle2D.Double(x, y, s, s, u * 0.9, u * 0.9));
        gp.setColor(Theme.alpha(Color.WHITE, 0.35f));
        gp.setStroke(new BasicStroke((float) (u * 0.03)));
        gp.draw(new RoundRectangle2D.Double(x + u * 0.05, y + u * 0.05, s - u * 0.1, s - u * 0.1, u * 0.8, u * 0.8));
        double yi = u * 0.9;
        gp.setPaint(new GradientPaint((float) x, (float) (y + yi), Theme.TILE, (float) x, (float) (y + s - yi),
                Theme.mix(Theme.TILE, Theme.SLAB, 0.6f)));
        gp.fill(new RoundRectangle2D.Double(x + yi, y + yi, s - yi * 2, s - yi * 2, u * 0.8, u * 0.8));
        for (int i = 0; i < 4; i++) {
            double[] slot = castleSlot(x - in, y - in, size, i);
            double r = u * 0.5;
            gp.setPaint(new GradientPaint(0, (float) (slot[1] - r), Theme.mix(Theme.playerLight(color), deep, 0.22f), 0,
                    (float) (slot[1] + r), Theme.mix(Theme.playerLight(color), Color.WHITE, 0.4f)));
            gp.fill(new Ellipse2D.Double(slot[0] - r, slot[1] - r, r * 2, r * 2));
            gp.setColor(Theme.alpha(deep, 0.35f));
            gp.setStroke(new BasicStroke((float) (u * 0.04)));
            gp.draw(new Ellipse2D.Double(slot[0] - r, slot[1] - r, r * 2, r * 2));
        }
    }

    /** The middle of place 0 to 3 of a castle drawn at (x, y) with this size. */
    static double[] castleSlot(double x, double y, double size, int slot) {
        double[][] slots = {{1.9, 1.9}, {4.1, 1.9}, {1.9, 4.1}, {4.1, 4.1}};
        return new double[]{x + slots[slot][0] * size / 6, y + slots[slot][1] * size / 6};
    }

    /** The thick ring round a Double Block; grown is 0 (nothing) to 1 (the whole ring). */
    static void blockRing(Graphics2D gp, double col, double row, PlayerColor color, double grown) {
        if (grown <= 0) {
            return;
        }
        double pad = 0.02;
        RoundRectangle2D ring = new RoundRectangle2D.Double(col + pad, row + pad, 1 - pad * 2, 1 - pad * 2, 0.3, 0.3);
        float all = 3.7f;
        gp.setColor(Theme.playerDeep(color));
        gp.setStroke(grown >= 1 ? new BasicStroke(0.09f)
                : new BasicStroke(0.09f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f,
                        new float[]{(float) (all * grown), all}, 0f));
        gp.draw(ring);
    }

    /** A ring on a square: where a piece will land, or a wave after it landed. */
    static void squareRing(Graphics2D gp, double col, double row, Color color, double grow, double alpha, boolean dashed) {
        if (alpha <= 0) {
            return;
        }
        double m = 0.06 - grow;
        gp.setColor(Theme.alpha(color, (float) Anim.clamp01(alpha)));
        gp.setStroke(dashed
                ? new BasicStroke(0.07f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{0.16f, 0.16f}, 0f)
                : new BasicStroke(0.07f));
        gp.draw(new RoundRectangle2D.Double(col + m, row + m, 1 - m * 2, 1 - m * 2, 0.3 + grow, 0.3 + grow));
    }

    // --------------------------------------------------------------- pieces

    /**
     * A 3D pawn standing on the board at (gx, gy), counted in squares. Its
     * shadow stays on the board when it is lifted.
     *
     * @param lift   how high it is in the air, in squares
     * @param size   1 for a normal piece, smaller when two share a square
     * @param squash more than 0 makes it wider and flatter, as right after landing
     * @param pixels screen pixels for one unit of g, so the picture stays sharp
     */
    static void pawn(Graphics2D g, Plane p, Color color, double gx, double gy, double lift, double size, double alpha,
                     double squash, double pixels) {
        if (alpha <= 0.01) {
            return;
        }
        Graphics2D ga = (Graphics2D) g.create();
        ga.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(alpha)));
        double near = 1 / (1 + lift * 1.1);
        Graphics2D gp = p.on(ga);
        double r = 0.62 * size * (0.75 + 0.25 * near);
        Point2D.Double far = new Point2D.Double(gx + 0.16 * size, gy + 0.1 * size);
        gp.setPaint(new RadialGradientPaint(far, (float) r, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(20, 12, 0, (int) (96 * near)), new Color(20, 12, 0, (int) (40 * near)),
                    new Color(20, 12, 0, 0)}));
        gp.fill(new Ellipse2D.Double(far.x - r, far.y - r, r * 2, r * 2));
        double c = PAWN * 0.5 * size * 0.98;
        gp.setColor(new Color(10, 6, 0, (int) (70 * near)));
        gp.fill(new Ellipse2D.Double(gx - c, gy - c, c * 2, c * 2));
        gp.dispose();

        Point2D.Double at = p.at(gx, gy);
        double foot = p.cell() * PAWN * 0.5 * size;
        double fy = at.y + foot * 0.12 - lift * p.cell();
        Piece3D.Sprite sprite = Piece3D.pawn(color, (int) Math.round(p.cell() * PAWN * 0.5 * pixels));
        if (squash != 0) {
            ga.translate(at.x, fy);
            ga.scale(1 + squash, 1 - squash);
            ga.translate(-at.x, -fy);
        }
        Piece3D.draw(ga, sprite, at.x, fy, foot);
        ga.dispose();
    }

    /**
     * A piece that hops from point to point. u counts the hops: 1.5 is half
     * way through the second one. Gives {x, y, lift, squash}.
     */
    static double[] hop(double[][] points, double u, double height) {
        int last = points.length - 1;
        if (u <= 0) {
            return new double[]{points[0][0], points[0][1], 0, 0};
        }
        if (u >= last) {
            // wide and flat for a moment after the last hop, then back to normal
            double a = Math.min(1, (u - last) / 0.9);
            double k = a >= 1 ? 0 : Math.exp(-3.5 * a) * Math.cos(a * Math.PI * 2.5) * 0.2;
            return new double[]{points[last][0], points[last][1], 0, k};
        }
        int i = (int) Math.floor(u);
        double f = u - i;
        double e = Anim.Ease.IN_OUT_CUBIC.apply(f);
        return new double[]{Anim.lerp(points[i][0], points[i + 1][0], e), Anim.lerp(points[i][1], points[i + 1][1], e),
            Math.sin(Math.PI * f) * height, 0};
    }

    // ----------------------------------------------------------------- dice

    private static final double[][][] DOTS = {
        {{0, 0}}, {{-1, -1}, {1, 1}}, {{-1, -1}, {0, 0}, {1, 1}}, {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}},
        {{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}}, {{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}}};

    /** The faces that flash by while a die tumbles. */
    private static final int[] TUMBLE = {3, 1, 5, 2, 6, 4, 1, 6, 2, 5, 3, 4};

    /**
     * The step die of the side panel, with its middle at (cx, cy).
     *
     * @param rolling 1 while it tumbles, down to 0 when it lies still
     * @param t       time in seconds, picks the faces that flash by while it tumbles
     */
    static void die(Graphics2D g0, double cx, double cy, double s, int face, double rolling, double t) {
        Graphics2D g = (Graphics2D) g0.create();
        int shown = rolling > 0.08 ? TUMBLE[Math.floorMod((int) Math.floor(t * 14), TUMBLE.length)] : face;
        g.translate(cx, cy - rolling * s * 0.22);
        g.rotate(rolling * rolling * Math.PI * 2.4);
        double r = s * 0.24;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(-s / 2 + s * 0.04, -s / 2 + s * 0.1 + rolling * s * 0.2, s, s, r, r));
        g.setPaint(new GradientPaint((float) (-s / 2), (float) (-s / 2), new Color(0xFFFDF8), (float) (s / 2),
                (float) (s / 2), new Color(0xE3D9C6)));
        g.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, r, r));
        g.setColor(new Color(255, 255, 255, 150));
        g.setStroke(new BasicStroke((float) Math.max(1, s * 0.025)));
        g.draw(new RoundRectangle2D.Double(-s / 2 + s * 0.03, -s / 2 + s * 0.03, s * 0.94, s * 0.94, r * 0.9, r * 0.9));
        double pr = s * 0.085;
        double o = s * 0.25;
        for (double[] d : DOTS[shown - 1]) {
            // a six gets red dots once the die has stopped
            g.setColor(shown == 6 && rolling <= 0.08 ? new Color(0xC2263A) : Theme.INK_3);
            g.fill(new Ellipse2D.Double(d[0] * o - pr, d[1] * o - pr, pr * 2, pr * 2));
        }
        g.dispose();
    }

    /** The violet second die (Boost or UltraBoost), which shows its face as a number. */
    static void numberDie(Graphics2D g0, double cx, double cy, double s, String face, double rolling) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(cx, cy - rolling * s * 0.22);
        g.rotate(-rolling * rolling * Math.PI * 2.4);
        double r = s * 0.24;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(-s / 2 + s * 0.04, -s / 2 + s * 0.1 + rolling * s * 0.2, s, s, r, r));
        g.setPaint(new GradientPaint((float) (-s / 2), (float) (-s / 2), Theme.mix(BOOST, Color.WHITE, 0.25f),
                (float) (s / 2), (float) (s / 2), Theme.mix(BOOST, Color.BLACK, 0.25f)));
        g.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, r, r));
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke((float) Math.max(1, s * 0.025)));
        g.draw(new RoundRectangle2D.Double(-s / 2 + s * 0.03, -s / 2 + s * 0.03, s * 0.94, s * 0.94, r * 0.9, r * 0.9));
        g.setFont(Theme.display(900, (float) (s * (face.length() > 1 ? 0.3 : 0.48))));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.WHITE);
        g.drawString(face, (float) (-fm.stringWidth(face) / 2.0), (float) (fm.getAscent() / 2.0 - fm.getDescent() / 2.0));
        g.dispose();
    }

    /** How much a die that is thrown at {@code from} and lies still at {@code to} tumbles at time t (1 to 0). */
    static double rolling(double t, double from, double to) {
        if (t < from) {
            return 0;
        }
        return 1 - Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((t - from) / (to - from)));
    }

    // --------------------------------------------------------- small things

    /** 0 before a, 1 after b, and a straight line between them. */
    static double span(double t, double a, double b) {
        return Anim.clamp01((t - a) / (b - a));
    }

    /** Something that comes in at a, stays and goes out at b: 0 to 1 and back, over {@code fade} seconds. */
    static double window(double t, double a, double b, double fade) {
        return Math.min(span(t, a, a + fade), 1 - span(t, b - fade, b));
    }

    /** Pops in with a small overshoot. */
    static double pop(double t, double at, double seconds) {
        double u = span(t, at, at + seconds);
        return u <= 0 ? 0 : Anim.Ease.OUT_BACK.apply(u);
    }

    /** The dark see-through plate behind small displays, as on the Home screen. */
    static void plate(Graphics2D g, double x, double y, double w, double h, double round) {
        RoundRectangle2D.Double shape = new RoundRectangle2D.Double(x, y, w, h, round, round);
        g.setColor(new Color(27, 13, 6, 205));
        g.fill(shape);
        g.setColor(Theme.LINE_STRONG);
        g.setStroke(new BasicStroke(1f));
        g.draw(shape);
    }

    /**
     * A small display with a colored dot and a few words in capitals, with
     * its middle at (cx, cy). It slides up a little while it comes in.
     */
    static void chip(Graphics2D g0, double cx, double cy, String text, Color dot, double shown) {
        chip(g0, cx, cy, text, dot, shown, false);
    }

    /** The same display; with fromLeft it starts at x and is not centered on it. */
    static void chip(Graphics2D g0, double cx, double cy, String text, Color dot, double shown, boolean fromLeft) {
        if (shown <= 0.01) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(shown)));
        Font caps = Theme.ui(700, 12f);
        FontMetrics fm = g.getFontMetrics(caps);
        double w = fm.stringWidth(text) + 42;
        double h = 30;
        double x = fromLeft ? cx : cx - w / 2;
        double y = cy - h / 2 + (1 - Math.min(1, shown)) * 8;
        plate(g, x, y, w, h, h);
        g.setColor(Theme.alpha(dot, 0.35f));
        g.fill(new Ellipse2D.Double(x + 9, y + h / 2 - 8, 16, 16));
        g.setColor(dot);
        g.fill(new Ellipse2D.Double(x + 12, y + h / 2 - 5, 10, 10));
        g.setFont(caps);
        g.setColor(Theme.CHALK);
        g.drawString(text, (float) (x + 30), (float) (y + h / 2 + fm.getAscent() / 2.0 - 1.5));
        g.dispose();
    }

    /** Text with its middle at cx and its baseline at y. */
    static void centered(Graphics2D g, String text, double cx, double y) {
        g.drawString(text, (float) (cx - g.getFontMetrics().stringWidth(text) / 2.0), (float) y);
    }

    /** The mouse pointer; pressed is 0 to 1 while the button is down. */
    static void pointer(Graphics2D g0, double x, double y, double pressed, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(alpha)));
        if (pressed > 0) {
            double r = 8 + 14 * pressed;
            g.setColor(Theme.alpha(Color.WHITE, (float) (0.5 * (1 - pressed))));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        g.translate(x, y);
        double k = 1 - 0.12 * Math.sin(Math.PI * Anim.clamp01(pressed));
        g.scale(1.25 * k, 1.25 * k);
        Path2D.Double arrow = new Path2D.Double();
        arrow.moveTo(0, 0);
        arrow.lineTo(0, 17);
        arrow.lineTo(4.6, 13);
        arrow.lineTo(7.6, 19.6);
        arrow.lineTo(10.4, 18.3);
        arrow.lineTo(7.5, 11.9);
        arrow.lineTo(13, 11.6);
        arrow.closePath();
        g.setColor(new Color(0, 0, 0, 70));
        g.translate(1.2, 2);
        g.fill(arrow);
        g.translate(-1.2, -2);
        g.setColor(Color.WHITE);
        g.fill(arrow);
        g.setColor(Theme.INK);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arrow);
        g.dispose();
    }

    /** A few sparks that fly out from (x, y); u is 0 at the start and 1 at the end. */
    static void burst(Graphics2D g, double x, double y, double reach, Color color, double u) {
        if (u <= 0 || u >= 1) {
            return;
        }
        double out = Anim.Ease.OUT_CUBIC.apply(u);
        g.setColor(Theme.alpha(color, (float) (0.8 * (1 - u))));
        g.setStroke(new BasicStroke((float) (3 * (1 - u) + 1), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(x - reach * out, y - reach * out * 0.6, reach * out * 2, reach * out * 1.2));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10 + 0.3;
            double r1 = reach * (0.35 + 0.75 * out);
            double r2 = reach * (0.5 + 1.0 * out);
            g.setColor(Theme.alpha(i % 2 == 0 ? color : Color.WHITE, (float) (1 - u)));
            g.draw(new Line2D.Double(x + Math.cos(a) * r1, y + Math.sin(a) * r1 * 0.7 - out * reach * 0.2,
                    x + Math.cos(a) * r2, y + Math.sin(a) * r2 * 0.7 - out * reach * 0.2));
        }
    }
}
