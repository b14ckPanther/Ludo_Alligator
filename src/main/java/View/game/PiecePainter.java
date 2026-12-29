package View.game;

import Model.Piece;
import View.ui.Anim;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides where and how big the pieces are on the board, with the drop
 * at the start of the game, the small hop of the pieces that can move and
 * the squash when a piece lands. {@link DamascusBoard} draws the piece itself.
 */
final class PiecePainter {
    static final double PIECE_SIZE = 0.74;

    private final BoardView view;
    private final Map<Piece, Integer> dropOrder = new IdentityHashMap<>();
    private Piece landed;
    private double landedAt = -10;

    PiecePainter(BoardView view) {
        this.view = view;
        for (Piece piece : view.table.pieces()) {
            dropOrder.put(piece, dropOrder.size());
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

    /** How one piece is drawn: its middle on the screen, its size, how clear it is and how high it is lifted. */
    interface Look {
        void paint(Graphics2D g, Piece piece, double x, double y, double d, float alpha, double lift);
    }

    void paint(Graphics2D g, Look look) {
        Piece walking = view.walking();
        List<Piece> all = new ArrayList<>(view.table.pieces());
        all.removeIf(view.table::isHidden);
        // draw from top to bottom so lower pieces overlap the ones above them
        // the moving piece passes behind the pieces in front of it
        all.sort(Comparator.comparingDouble(p -> view.pointOf(p).y));
        double t = view.time();
        boolean eager = !view.movable.isEmpty() && walking == null && !Anim.reducedMotion();
        BoardLayer standing = view.layer();
        for (Piece piece : all) {
            Point2D.Double p = view.pointOf(piece);
            if (standing != null && p.y > standing.row()) {
                standing.paintStanding(g);
                standing = null;
            }
            Point2D.Double at = view.at(p.x, p.y);
            double cell = view.cellAt(p.x, p.y);
            double lift = piece == walking ? view.hop() * cell : 0;
            double d = cell * PIECE_SIZE * view.scaleOf(piece) * grow(piece);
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
            Graphics2D gp = squashed(g, piece, at, d, t);
            look.paint(gp, piece, at.x, at.y, d, alpha, lift);
            if (gp != g) {
                gp.dispose();
            }
        }
        if (standing != null) {
            standing.paintStanding(g);
        }
    }

    /** A piece that can move is a little bigger under the mouse. */
    private double grow(Piece piece) {
        return piece == view.hovered && view.movable.containsKey(piece) ? 1.08 : 1;
    }

    /** Wide and flat on landing, then back to normal. For every other piece this is g itself. */
    private Graphics2D squashed(Graphics2D g, Piece piece, Point2D.Double at, double d, double t) {
        double a = (t - landedAt) / 0.36;
        if (piece != landed || a >= 1) {
            return g;
        }
        double k = Math.exp(-3.5 * a) * Math.cos(a * Math.PI * 2.5) * 0.24;
        double bx = at.x;
        double by = at.y + d * 0.2;
        Graphics2D gp = (Graphics2D) g.create();
        gp.translate(bx, by);
        gp.scale(1 + k, 1 - k);
        gp.translate(-bx, -by);
        return gp;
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
}
