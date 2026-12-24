package View.game;

import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the pieces on the board: each one as a standing pawn, with the drop
 * at the start of the game, the small hop of the pieces that can move and
 * the squash when a piece lands. Also has the flat token used in the side
 * panel and the key.
 */
final class PiecePainter {
    static final double PIECE_SIZE = 0.74;

    private final BoardView view;
    private final Map<Piece, Integer> dropOrder = new IdentityHashMap<>();
    private Piece landed;
    private double landedAt = -10;

    PiecePainter(BoardView view) {
        this.view = view;
        for (Player p : view.game.players()) {
            for (Piece piece : p.pieces()) {
                dropOrder.put(piece, dropOrder.size());
            }
        }
    }

    /** The piece just came down at time t: it is drawn wide and flat for a moment. */
    void squash(Piece piece, double t) {
        landed = piece;
        landedAt = t;
    }

    /** True while the last piece that landed is still squashed at time t. */
    boolean squashing(double t) {
        return t - landedAt < 0.4;
    }

    /**
     * Draws all the pieces.
     *
     * @param deviceScale screen pixels per unit of g, so the pieces are sharp on HiDPI screens
     */
    void paint(Graphics2D g, double deviceScale) {
        paint(g, (gp, piece, x, y, d, alpha, lift) -> paintPawn(gp, piece.color(), x, y, d, alpha, lift, deviceScale));
    }

    /** How one piece is drawn: its middle on the screen, its size, how clear it is and how high it is lifted. */
    interface Look {
        void paint(Graphics2D g, Piece piece, double x, double y, double d, float alpha, double lift);
    }

    void paint(Graphics2D g, Look look) {
        Piece walking = view.walking();
        List<Piece> all = new ArrayList<>();
        for (Player p : view.game.players()) {
            all.addAll(p.pieces());
        }
        // draw from top to bottom so lower pieces overlap the ones above them
        // the moving piece last, so it is on top; at an angle it passes behind the pieces in front of it
        all.sort(Comparator.comparingDouble(p -> p == walking && !view.isDamascus() ? Double.MAX_VALUE : view.pointOf(p).y));
        double t = view.time();
        boolean eager = !view.movable.isEmpty() && walking == null && !Anim.reducedMotion();
        for (Piece piece : all) {
            Point2D.Double p = view.pointOf(piece);
            Point2D.Double at = view.at(p.x, p.y);
            double cell = view.cellAt(p.x, p.y);
            double lift = piece == walking ? view.hop() * cell : 0;
            double grow = piece == view.hovered && view.movable.containsKey(piece) ? 1.08 : 1;
            double d = cell * PIECE_SIZE * view.scaleOf(piece) * grow;
            float alpha = (float) view.intro;
            if (view.drop < 1) {
                double ti = Anim.clamp01((view.drop * 1500 - 300 - dropOrder.get(piece) * 45) / 420.0);
                lift += (1 - bounce(ti)) * cell * 1.8;
                alpha = (float) Math.min(1, ti * 4);
            }
            if (eager && view.movable.containsKey(piece)) {
                // pieces that can move hop a little on the spot
                lift += cell * 0.1 * Math.abs(Math.sin(t * 4.4));
            }
            Graphics2D gp = g;
            double a = (t - landedAt) / 0.36;
            if (piece == landed && a < 1) {
                // wide and flat on landing, then back to normal
                double k = Math.exp(-3.5 * a) * Math.cos(a * Math.PI * 2.5) * 0.24;
                double bx = at.x;
                double by = at.y + d * 0.2;
                gp = (Graphics2D) g.create();
                gp.translate(bx, by);
                gp.scale(1 + k, 1 - k);
                gp.translate(-bx, -by);
            }
            look.paint(gp, piece, at.x, at.y, d, alpha, lift);
            if (gp != g) {
                gp.dispose();
            }
        }
    }

    /** Goes from 0 to 1 like a ball that falls and bounces a few times. */
    private static double bounce(double t) {
        double n = 7.5625;
        double d = 2.75;
        if (t < 1 / d) {
            return n * t * t;
        }
        if (t < 2 / d) {
            t -= 1.5 / d;
            return n * t * t + 0.75;
        }
        if (t < 2.5 / d) {
            t -= 2.25 / d;
            return n * t * t + 0.9375;
        }
        t -= 2.625 / d;
        return n * t * t + 0.984375;
    }

    /**
     * A standing 3D pawn on the square at (cx, cy). The shadow stays on the
     * board when the pawn is lifted, and gets smaller and lighter.
     *
     * @param d      size of the piece (about one square)
     * @param pixels screen pixels per unit of g, so the picture is sharp on HiDPI screens
     */
    static void paintPawn(Graphics2D g0, PlayerColor color, double cx, double cy, double d, float alpha, double lift,
                          double pixels) {
        if (alpha <= 0 || d <= 0.5) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1, alpha)));
        double foot = d * 0.5;
        double fy = cy + d * 0.2;
        double near = 1 / (1 + lift / d * 0.9);
        // long soft shadow away from the light, and a dark one right under the foot
        double sw = foot * (1.2 + 0.5 * near);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx + foot * 0.5, fy + foot * 0.22), (float) sw,
                new float[]{0f, 0.5f, 1f}, new Color[]{new Color(20, 12, 0, (int) (96 * near)),
                        new Color(20, 12, 0, (int) (40 * near)), new Color(20, 12, 0, 0)}));
        g.fill(new Ellipse2D.Double(cx + foot * 0.5 - sw, fy + foot * 0.22 - sw * 0.5, sw * 2, sw));
        g.setColor(new Color(10, 6, 0, (int) (70 * near)));
        g.fill(new Ellipse2D.Double(cx - foot * 0.98, fy - foot * 0.52, foot * 1.96, foot * 1.16));

        Piece3D.Sprite sprite = Piece3D.pawn(Theme.player(color), (int) Math.round(foot * pixels));
        Piece3D.draw(g, sprite, cx, fy - lift, foot);
        g.dispose();
    }

    /** A flat round token with a shadow, a light spot and a ring. Used in the side panel and the key. */
    static void paintToken(Graphics2D g0, PlayerColor color, double cx, double cy, double d, float alpha) {
        if (alpha <= 0 || d <= 0.5) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1, alpha)));
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);

        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - d * 0.5, cy - d * 0.18 + d * 0.28, d, d * 0.42));

        double r = d / 2;
        g.translate(cx, cy - d * 0.08);
        // the side of the piece
        g.setPaint(new GradientPaint(0, (float) -r, deep, 0, (float) (r + d * 0.1), Theme.mix(deep, Color.BLACK, 0.35f)));
        g.fill(new Ellipse2D.Double(-r, -r + d * 0.1, d, d));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-r * 0.35, -r * 0.45), (float) (r * 1.6),
                new float[]{0f, 0.55f, 1f}, new Color[]{Theme.mix(base, Color.WHITE, 0.45f), base, deep}));
        g.fill(new Ellipse2D.Double(-r, -r, d, d));
        // light on the edge: bright top left, a thin line bottom right
        double e = r - d * 0.025;
        g.setStroke(new BasicStroke((float) (d * 0.045), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Color.WHITE, 0.5f));
        g.draw(new Arc2D.Double(-e, -e, e * 2, e * 2, 100, 70, Arc2D.OPEN));
        g.setColor(Theme.alpha(Theme.mix(base, Color.WHITE, 0.6f), 0.5f));
        g.draw(new Arc2D.Double(-e, -e, e * 2, e * 2, -75, 60, Arc2D.OPEN));

        double ir = r * 0.58;
        g.setColor(Theme.alpha(Color.WHITE, 0.92f));
        g.setStroke(new BasicStroke((float) (d * 0.07)));
        g.draw(new Ellipse2D.Double(-ir, -ir, ir * 2, ir * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-ir * 0.3, -ir * 0.3), (float) (ir * 1.3),
                new float[]{0f, 1f}, new Color[]{Theme.mix(base, Color.WHITE, 0.3f), Theme.mix(base, deep, 0.3f)}));
        g.fill(new Ellipse2D.Double(-ir * 0.8, -ir * 0.8, ir * 1.6, ir * 1.6));
        // gloss over the top half and a small bright dot
        g.setPaint(new GradientPaint(0, (float) (-r * 0.84), new Color(255, 255, 255, 150), 0, (float) (-r * 0.05),
                new Color(255, 255, 255, 0)));
        g.fill(new Ellipse2D.Double(-r * 0.64, -r * 0.84, r * 1.28, r * 0.8));
        g.setColor(Theme.alpha(Color.WHITE, 0.9f));
        g.fill(new Ellipse2D.Double(-r * 0.5, -r * 0.6, r * 0.2, r * 0.14));
        g.dispose();
    }
}
