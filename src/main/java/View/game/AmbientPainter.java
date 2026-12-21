package View.game;

import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the idle effects of the board: the twinkling safe stars, the
 * question squares that pulse, the surprise gifts that wiggle and the glow
 * round the castle of the player whose turn it is.
 */
final class AmbientPainter {
    private final BoardView view;
    private final int off;
    private final List<Square> specials = new ArrayList<>();

    AmbientPainter(BoardView view) {
        this.view = view;
        this.off = view.off;
        for (Square sq : view.board.squares()) {
            if (sq.type() == SquareType.SAFE || sq.type() == SquareType.QUESTION || sq.type() == SquareType.SURPRISE) {
                specials.add(sq);
            }
        }
    }

    private double px(double gx) {
        return view.px(gx);
    }

    private double py(double gy) {
        return view.py(gy);
    }

    /** Idle effects on the special squares and the glow round the current player's castle. */
    void paint(Graphics2D g0) {
        double cell = view.cell();
        boolean live = view.lively();
        double t = view.time();
        float in = (float) Anim.clamp01(view.intro * 2 - 1);
        if (in <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        if (in < 1) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, in));
        }
        if (view.turn != null) {
            paintCastleGlow(g, view.turn, live ? t : 0.65);
        }
        double pad = cell * 0.055;
        double s = cell - pad * 2;
        double arc = cell * 0.26;
        for (Square sq : specials) {
            double x = px(sq.col()) + pad;
            double y = py(sq.row()) + pad;
            // every square has its own rhythm
            double phase = ((sq.row() * 31 + sq.col() * 17) % 23) / 23.0;
            switch (sq.type()) {
                case SAFE -> {
                    if (live) {
                        paintTwinkle(g, x + s / 2, y + s / 2, s, t, phase);
                    }
                }
                case QUESTION -> {
                    if (live) {
                        double u = frac(t / 2.6 + phase);
                        Color c = BoardView.questionColor(sq.questionLevel());
                        double grow = cell * 0.17 * u;
                        g.setColor(Theme.alpha(c, (float) (0.6 * (1 - u) * (1 - u))));
                        g.setStroke(new BasicStroke((float) (cell * 0.055)));
                        g.draw(new RoundRectangle2D.Double(x - grow, y - grow, s + grow * 2, s + grow * 2,
                                arc + grow * 2, arc + grow * 2));
                        g.setColor(Theme.alpha(Color.WHITE, (float) (0.16 * (0.5 + 0.5 * Math.cos(u * Math.PI * 2)))));
                        g.fill(new RoundRectangle2D.Double(x, y, s, s, arc, arc));
                    }
                }
                case SURPRISE -> {
                    double is = s * 0.62;
                    Graphics2D gg = (Graphics2D) g.create();
                    if (live) {
                        // quick wiggle, then a rest
                        double u = frac(t / 2.8 + phase);
                        double wiggle = u < 0.35 ? Math.sin(u / 0.35 * Math.PI * 4) * (1 - u / 0.35) * 0.3 : 0;
                        double size = 1 + (u < 0.35 ? Math.sin(u / 0.35 * Math.PI) * 0.1 : 0);
                        gg.translate(x + s / 2, y + s * 0.62);
                        gg.rotate(wiggle);
                        gg.scale(size, size);
                        gg.translate(-(x + s / 2), -(y + s * 0.62));
                    }
                    Icons.draw(gg, Icon.GIFT, x + (s - is) / 2, y + (s - is) / 2, is, Color.WHITE);
                    gg.dispose();
                    double u = frac(t / 3.3 + phase * 2);
                    if (live && u < 0.28) {
                        // a band of light runs over the tile
                        double k = u / 0.28;
                        Graphics2D gl = (Graphics2D) g.create();
                        gl.clip(new RoundRectangle2D.Double(x, y, s, s, arc, arc));
                        double bx = x - s * 0.6 + k * s * 1.9;
                        GeneralPath band = Icons.poly(bx, y + s, bx + s * 0.42, y, bx + s * 0.66, y, bx + s * 0.24, y + s);
                        gl.setColor(Theme.alpha(Color.WHITE, (float) (0.34 * Math.sin(k * Math.PI))));
                        gl.fill(band);
                        gl.dispose();
                    }
                }
                default -> { }
            }
        }
        g.dispose();
    }

    /** A soft halo behind a safe star and two small sparkles that come and go. */
    private void paintTwinkle(Graphics2D g, double cx, double cy, double s, double t, double phase) {
        double u = frac(t / 3.4 + phase);
        double glow = 0.5 + 0.5 * Math.sin(u * Math.PI * 2);
        double hr = s * (0.44 + 0.06 * glow);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) hr, new float[]{0f, 1f},
                new Color[]{new Color(255, 205, 80, (int) (40 + 70 * glow)), new Color(255, 205, 80, 0)}));
        g.fill(new Ellipse2D.Double(cx - hr, cy - hr, hr * 2, hr * 2));
        twinkle(g, cx + s * 0.22, cy - s * 0.24, s * 0.26, u / 0.24);
        twinkle(g, cx - s * 0.26, cy + s * 0.2, s * 0.18, frac(u + 0.45) / 0.2);
    }

    private void twinkle(Graphics2D g, double x, double y, double size, double k) {
        if (k >= 1) {
            return;
        }
        double grow = Math.sin(k * Math.PI);
        GeneralPath shape = BoardEffects.sparkle(x, y, size * grow, k * 1.2);
        g.setColor(Theme.alpha(new Color(0xF5B81F), (float) Math.min(1, grow * 1.4)));
        g.fill(shape);
        g.setColor(Theme.alpha(Color.WHITE, (float) (0.9 * grow)));
        g.fill(BoardEffects.sparkle(x, y, size * grow * 0.5, k * 1.2));
    }

    /** The castle of the player whose turn it is slowly glows brighter and dimmer. */
    private void paintCastleGlow(Graphics2D g, PlayerColor color, double t) {
        double cell = view.cell();
        Point2D.Double a = view.rot(off, off, color.quadrant());
        Point2D.Double b = view.rot(off + 6, off + 6, color.quadrant());
        double inset = 0.1;
        double x = px(Math.min(a.x, b.x) + inset);
        double y = py(Math.min(a.y, b.y) + inset);
        double s = cell * (6 - inset * 2);
        double beat = 0.5 + 0.5 * Math.sin(t * 2.4);
        Color c = Theme.player(color);
        for (int i = 0; i < 5; i++) {
            double grow = cell * (0.03 + i * 0.07 + beat * 0.025 * i);
            g.setColor(Theme.alpha(c, (float) ((0.62 - i * 0.13) * (0.35 + 0.65 * beat))));
            g.setStroke(new BasicStroke((float) (cell * 0.08)));
            g.draw(new RoundRectangle2D.Double(x - grow, y - grow, s + grow * 2, s + grow * 2, cell * 0.9 + grow * 2,
                    cell * 0.9 + grow * 2));
        }
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
