package View.screens;

import Model.PlayerColor;
import View.screens.GuideArt.Mark;
import View.screens.GuideArt.Plane;
import View.ui.Anim;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/** Two green pieces make a Double Block; red rolls a five but has to stop right before it. */
final class GuideBlockScene extends GuideScene {
    private static final Color RED = Theme.player(PlayerColor.RED);
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final int COLS = 9;
    private static final int ROWS = 3;
    private static final double BUILT = 1.8;
    private static final double RED_ROLLS = 4.0;
    private static final double MOVE = 5.8;
    private static final double STOP = 7.2;

    private final Plane plane = new Plane(0, 62, Plane.fit(COLS + 0.6, ROWS + 0.6, 600, 300), COLS, ROWS);

    @Override
    double length() {
        return 11;
    }

    @Override
    double poster() {
        return 8.2;
    }

    @Override
    int step(double t, int round) {
        return t < RED_ROLLS - 0.2 ? 0 : t < STOP ? 1 : 2;
    }

    private static double[] lane(int i) {
        return new double[]{i + 0.5, ROWS - 0.5};
    }

    private void paintBoard(Graphics2D g) {
        GuideArt.slab(g, plane, -0.3, -0.3, COLS + 0.6, ROWS + 0.6, 0.9);
        Graphics2D gp = plane.on(g);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (r == ROWS - 1 && c == 0) {
                    GuideArt.tile(gp, c, r, RED, Mark.START);
                } else {
                    GuideArt.tile(gp, c, r, Theme.TILE, r == 0 && c == 2 ? Mark.STAR : Mark.NONE);
                }
            }
        }
        gp.dispose();
    }

    @Override
    void paint(Graphics2D g, double t, int round, double pixels) {
        // the light under the board is part of the still picture
        still(g, "board", pixels, gi -> {
            GuideArt.light(gi, plane, COLS, ROWS, GREEN, 1);
            paintBoard(gi);
        });
        double bump = Math.sin(Math.PI * GuideArt.span(t, STOP, STOP + 0.45));
        Graphics2D gp = plane.on(g);
        GuideArt.blockRing(gp, 5, ROWS - 1, PlayerColor.GREEN, GuideArt.span(t, BUILT, BUILT + 0.6));
        double wave = GuideArt.span(t, BUILT + 0.5, BUILT + 1.2);
        GuideArt.squareRing(gp, 5, ROWS - 1, GREEN, 0.3 * wave, wave > 0 ? 1 - wave : 0, false);
        if (t >= RED_ROLLS + 0.8 && t < MOVE + 0.2) {
            // red would go five squares, but the block stands on the fifth
            double shown = GuideArt.span(t, RED_ROLLS + 0.8, RED_ROLLS + 1.5);
            for (int i = 1; i <= 4; i++) {
                gp.setColor(Theme.alpha(RED, (float) (0.85 * Anim.clamp01(shown * 4 - (i - 1)))));
                gp.fill(new Ellipse2D.Double(i + 0.39, ROWS - 0.61, 0.22, 0.22));
            }
        }
        double no = Math.max(GuideArt.window(t, RED_ROLLS + 1.4, MOVE + 0.2, 0.2), bump);
        if (no > 0) {
            gp.setColor(Theme.alpha(Theme.DANGER, (float) (0.95 * no)));
            gp.setStroke(new BasicStroke(0.11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            gp.draw(new Line2D.Double(5.2, ROWS - 0.8, 5.8, ROWS - 0.2));
            gp.draw(new Line2D.Double(5.8, ROWS - 0.8, 5.2, ROWS - 0.2));
        }
        gp.dispose();

        pawns(g, plane, pieces(t, bump), pixels);

        paintLock(g, t);

        boolean redTurn = t >= RED_ROLLS;
        tray(g, 0, -168, redTurn ? RED : GREEN, redTurn ? 5 : 2,
                redTurn ? GuideArt.rolling(t, RED_ROLLS, RED_ROLLS + 0.7) : GuideArt.rolling(t, 0.3, 1.0), t,
                GuideArt.span(t, 0.1, 0.4));

        GuideSigns.chip(g, 0, -106, "GREEN ROLLS 2", GREEN, GuideArt.window(t, 0.2, BUILT, 0.2));
        GuideSigns.chip(g, 0, -106, "TWO ON ONE SQUARE: A DOUBLE BLOCK", GREEN, GuideArt.window(t, BUILT, RED_ROLLS, 0.2));
        GuideSigns.chip(g, 0, -106, "RED ROLLS 5, BUT THE BLOCK IS THERE", RED, GuideArt.window(t, RED_ROLLS, STOP, 0.2));
        GuideSigns.chip(g, 0, -106, "RED STOPS RIGHT BEFORE THE BLOCK", RED, GuideArt.window(t, STOP, length(), 0.2));
    }

    /** The two green pieces of the block and the red one that comes; bump pushes it against the block. */
    private List<Pawn> pieces(double t, double bump) {
        List<Pawn> all = new ArrayList<>();
        double room = GuideArt.span(t, BUILT - 0.35, BUILT);
        all.add(new Pawn(GREEN, 5.5 - 0.2 * room, ROWS - 0.5 - 0.12 * room, 0, 1 - 0.28 * room, 0));
        double[] second = GuideArt.hop(new double[][]{lane(3), lane(4), {5.7, ROWS - 0.38}}, (t - 1.1) / 0.35, 0.55);
        all.add(Pawn.hopping(GREEN, second, 1 - 0.28 * room));
        double[] red = GuideArt.hop(new double[][]{lane(0), lane(1), lane(2), lane(3), lane(4)}, (t - MOVE) / 0.35, 0.55);
        red[0] += 0.24 * bump;
        all.add(Pawn.hopping(RED, red, 1));
        return all;
    }

    /** A lock over the block. */
    private void paintLock(Graphics2D g, double t) {
        double lock = GuideArt.pop(t, BUILT + 0.3, 0.45);
        if (lock <= 0) {
            return;
        }
        Point2D.Double block = plane.at(5.5, ROWS - 0.5);
        Graphics2D gl = (Graphics2D) g.create();
        gl.translate(block.x, block.y - 92 + Math.sin(t * 2.2) * 3);
        gl.scale(lock, lock);
        GuideSigns.plate(gl, -22, -22, 44, 44, 44);
        gl.setColor(Theme.alpha(GREEN, 0.95f));
        gl.setStroke(new BasicStroke(2f));
        gl.draw(new Ellipse2D.Double(-21, -21, 42, 42));
        Icons.draw(gl, Icon.LOCK, -11, -12, 22, Theme.mix(GREEN, Color.WHITE, 0.45f));
        gl.dispose();
    }
}
