package View.screens;

import Model.PlayerColor;
import View.screens.GuideArt.Mark;
import View.screens.GuideArt.Plane;
import View.ui.Anim;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Theme;
import View.ui.Words;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Blue lands on a yellow piece and sends it back to its castle; on the star nobody is captured. */
final class GuideCaptureScene extends GuideScene {
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final Color YELLOW = Theme.player(PlayerColor.YELLOW);
    private static final Color BLUE = Theme.player(PlayerColor.BLUE);
    private static final int COLS = 9;
    private static final int ROW = 6;
    private static final double HIT = 2.15;
    private static final double SECOND = 4.8;
    private static final double SHARE = 6.65;

    private final Plane plane = new Plane(0, 6, Plane.fit(COLS + 0.6, ROW + 1.6, 592, 372), COLS, ROW + 1);

    @Override
    double length() {
        return 11.5;
    }

    @Override
    double poster() {
        return 8;
    }

    @Override
    int step(double t, int round) {
        return t < SECOND - 0.2 ? 0 : t < SHARE + 1.6 ? 1 : 2;
    }

    private static double[] lane(int i) {
        return new double[]{i + 0.5, ROW + 0.5};
    }

    private void paintBoard(Graphics2D g) {
        Area shape = new Area(new RoundRectangle2D.Double(-0.3, -0.3, 6.6, ROW + 1.6, 0.9, 0.9));
        shape.add(new Area(new RoundRectangle2D.Double(-0.3, ROW - 0.3, COLS + 0.6, 1.6, 0.9, 0.9)));
        GuideArt.slab(g, plane, shape);
        Graphics2D gp = plane.on(g);
        GuideArt.castle(gp, PlayerColor.YELLOW, 0, 0, 6);
        for (int i = 0; i < COLS; i++) {
            if (i == 1) {
                GuideArt.tile(gp, i, ROW, YELLOW, Mark.START);
            } else {
                GuideArt.tile(gp, i, ROW, Theme.TILE, i == 6 ? Mark.STAR : Mark.NONE);
            }
        }
        gp.dispose();
    }

    @Override
    void paint(Graphics2D g, double t, int round, double pixels) {
        // the light under the board is part of the still picture
        still(g, "board", pixels, gi -> {
            GuideArt.light(gi, plane, COLS, ROW + 1, BLUE, 1);
            paintBoard(gi);
        });
        Graphics2D gp = plane.on(g);
        double safe = GuideArt.span(t, SHARE, SHARE + 0.9);
        GuideArt.squareRing(gp, 6, ROW, Theme.GOLD, 0.3 * safe, safe > 0 ? 1 - safe : 0, false);
        if (t > SHARE + 0.9) {
            GuideArt.squareRing(gp, 6, ROW, Theme.GOLD, 0.02 + 0.03 * Math.sin(t * 4), 0.9, false);
        }
        gp.dispose();

        pawns(g, plane, pieces(t), pixels);

        Point2D.Double hit = plane.at(3.5, ROW + 0.5);
        GuideSigns.burst(g, hit.x, hit.y - 20, 62, Color.WHITE, GuideArt.span(t, HIT, HIT + 0.7));

        paintShield(g, t);

        boolean second = t >= SECOND;
        tray(g, HUD_X, HUD_Y, BLUE, 3, second ? GuideArt.rolling(t, SECOND, SECOND + 0.7) : GuideArt.rolling(t, 0.3, 1.0),
                t, GuideArt.span(t, 0.1, 0.4));

        say(g, "BLUE ROLLS 3", BLUE, GuideArt.window(t, 0.2, HIT, 0.2));
        say(g, "CAPTURED: BACK TO THE CASTLE", YELLOW, GuideArt.window(t, HIT, SECOND, 0.2));
        say(g, "BLUE ROLLS 3 AGAIN", BLUE, GuideArt.window(t, SECOND, SHARE, 0.2));
        say(g, "SAFE ON A STAR: BOTH STAY", Theme.GOLD, GuideArt.window(t, SHARE, length(), 0.2));

        paintSafeSquares(g, 0.6 + 0.4 * GuideArt.span(t, SHARE + 1.4, SHARE + 1.9));
    }

    private List<Pawn> pieces(double t) {
        List<Pawn> all = new ArrayList<>();
        for (int i : new int[]{0, 1, 3}) {
            double[] slot = GuideArt.castleSlot(0, 0, 6, i);
            all.add(new Pawn(YELLOW, slot[0], slot[1]));
        }
        // the yellow piece: on the track, then through the air back to its castle
        double[] home = GuideArt.castleSlot(0, 0, 6, 2);
        double fly = GuideArt.span(t, HIT, HIT + 1.0);
        double e = Anim.Ease.IN_OUT_CUBIC.apply(fly);
        double settle = t < HIT + 1.0 ? 0 : GuideArt.hop(new double[][]{home, home}, 1 + (t - HIT - 1.0), 0)[3];
        all.add(new Pawn(YELLOW, Anim.lerp(3.5, home[0], e), Anim.lerp(ROW + 0.5, home[1], e),
                Math.sin(Math.PI * fly) * 2.6, 1, settle));
        // the green piece on the star makes room when blue arrives
        double room = GuideArt.span(t, SHARE - 0.35, SHARE);
        all.add(new Pawn(GREEN, 6.5 - 0.2 * room, ROW + 0.5 - 0.12 * room, 0, 1 - 0.28 * room, 0));
        double[] blue;
        double size = 1;
        if (t < SECOND + 0.8) {
            blue = GuideArt.hop(new double[][]{lane(0), lane(1), lane(2), lane(3)}, (t - 1.1) / 0.35, 0.55);
        } else {
            blue = GuideArt.hop(new double[][]{lane(3), lane(4), lane(5), {6.7, ROW + 0.62}}, (t - SECOND - 0.8) / 0.35,
                    0.55);
            size = 1 - 0.28 * room;
        }
        all.add(Pawn.hopping(BLUE, blue, size));
        return all;
    }

    /** A shield over the piece on the star. */
    private void paintShield(Graphics2D g, double t) {
        double shield = GuideArt.pop(t, SHARE + 0.1, 0.45);
        if (shield <= 0) {
            return;
        }
        Point2D.Double star = plane.at(6.5, ROW + 0.5);
        double y = star.y - 78 + Math.sin(t * 2.2) * 3;
        Graphics2D gs = (Graphics2D) g.create();
        gs.translate(star.x, y);
        gs.scale(shield, shield);
        GuideSigns.plate(gs, -22, -22, 44, 44, 44);
        gs.setColor(Theme.alpha(Theme.GOLD, 0.9f));
        gs.setStroke(new BasicStroke(2f));
        gs.draw(new Ellipse2D.Double(-21, -21, 42, 42));
        Icons.draw(gs, Icon.SHIELD, -12, -12, 24, Theme.GOLD);
        gs.dispose();
    }

    /** The three kinds of safe squares in one row under the board. */
    private void paintSafeSquares(Graphics2D g0, double shown) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) shown));
        g.setFont(Theme.drawn(700, 11.5f));
        String[] names = {"START", "STAR", "HOME COLUMN"};
        double[] widths = new double[3];
        double total = Words.width(g.getFontMetrics(), "SAFE:") + 14;
        for (int i = 0; i < 3; i++) {
            widths[i] = 34 + Words.width(g.getFontMetrics(), names[i]) + 18;
            total += widths[i];
        }
        double x = -total / 2;
        double y = 205;
        GuideSigns.plate(g, x - 16, y, total + 22, 34, 34);
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, "SAFE:", (float) x, (float) (y + 21.5));
        x += Words.width(g.getFontMetrics(), "SAFE:") + 14;
        for (int i = 0; i < 3; i++) {
            Graphics2D gt = (Graphics2D) g.create();
            gt.translate(x, y + 5);
            gt.scale(24, 24);
            switch (i) {
                case 0 -> GuideArt.tile(gt, 0, 0, YELLOW, Mark.START);
                case 1 -> GuideArt.tile(gt, 0, 0, Theme.TILE, Mark.STAR);
                default -> GuideArt.tile(gt, 0, 0, Theme.mix(YELLOW, Color.WHITE, 0.08f), Mark.HOME);
            }
            gt.dispose();
            g.setColor(Theme.CHALK);
            Words.draw(g, names[i], (float) (x + 30), (float) (y + 21.5));
            x += widths[i];
        }
        g.dispose();
    }
}
