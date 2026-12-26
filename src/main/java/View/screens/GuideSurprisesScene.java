package View.screens;

import Model.PlayerColor;
import Model.Surprise;
import View.screens.GuideArt.Mark;
import View.screens.GuideArt.Plane;
import View.ui.Anim;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Theme;
import View.ui.Words;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** A piece lands on a gift square and a card turns over; each time another one of the six. */
final class GuideSurprisesScene extends GuideScene {
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final Surprise[] ORDER = {Surprise.TO_FINISH, Surprise.BACK_THREE, Surprise.ULTRA_ROLL,
        Surprise.LOSE_TURN, Surprise.PUSH_BACK, Surprise.TO_CASTLE};
    private static final double LAND = 1.8;
    private static final double RISE = 1.9;
    private static final double FLIP = 2.8;
    private static final double TURNED = FLIP + 0.35;
    private static final double CX = -160;
    private static final double CY = -70;
    private static final double W = 178;
    private static final double H = 232;

    private final Plane plane = new Plane(CX, 152, Plane.fit(5.6, 2.6, 312, 999), 5, 2);

    @Override
    double length() {
        return 9.5;
    }

    @Override
    double poster() {
        return 5;
    }

    @Override
    int step(double t, int round) {
        return t < FLIP ? 0 : good(ORDER[round % ORDER.length]) ? 1 : 2;
    }

    static boolean good(Surprise s) {
        return s == Surprise.TO_FINISH || s == Surprise.PUSH_BACK || s == Surprise.ULTRA_ROLL;
    }

    private static Icon iconOf(Surprise s) {
        return switch (s) {
            case TO_FINISH -> Icon.FLAG;
            case PUSH_BACK, ULTRA_ROLL -> Icon.DICE;
            case TO_CASTLE, BACK_THREE -> Icon.BACK;
            case LOSE_TURN -> Icon.PAUSE;
        };
    }

    private void paintBoard(Graphics2D g) {
        GuideArt.slab(g, plane, -0.3, -0.3, 5.6, 2.6, 0.9);
        Graphics2D gp = plane.on(g);
        for (int c = 0; c < 5; c++) {
            GuideArt.tile(gp, c, 0, Theme.TILE, c == 4 ? Mark.STAR : Mark.NONE);
            GuideArt.tile(gp, c, 1, c == 2 ? GuideArt.SURPRISE : Theme.TILE, c == 2 ? Mark.GIFT : Mark.NONE);
        }
        gp.dispose();
    }

    @Override
    void paint(Graphics2D g, double t, int round, double pixels) {
        Surprise drawn = ORDER[round % ORDER.length];
        Color accent = good(drawn) ? Theme.GOLD : Theme.DANGER;
        // the light under the board is part of the still picture
        still(g, "board", pixels, gi -> {
            GuideArt.light(gi, plane, 5, 2, GuideArt.SURPRISE, 1);
            paintBoard(gi);
        });
        Graphics2D gp = plane.on(g);
        double wave = GuideArt.span(t, LAND, LAND + 0.8);
        GuideArt.squareRing(gp, 2, 1, GuideArt.SURPRISE, 0.3 * wave, wave > 0 ? 1 - wave : 0, false);
        gp.dispose();
        double[] piece = GuideArt.hop(new double[][]{{0.5, 1.5}, {1.5, 1.5}, {2.5, 1.5}}, (t - 1.1) / 0.35, 0.55);
        pawns(g, plane, List.of(Pawn.hopping(GREEN, piece, 1)), pixels);

        paintList(g, drawn, GuideArt.span(t, TURNED, TURNED + 0.3), accent);

        GuideSigns.chip(g, CX, -222, "GREEN LANDS ON A GIFT", GREEN, GuideArt.window(t, 0.2, FLIP, 0.2));
        GuideSigns.chip(g, CX, -222, good(drawn) ? "GOOD LUCK" : "BAD LUCK", accent,
                GuideArt.window(t, TURNED, length(), 0.2));

        // the card comes up from the square and turns over
        double up = Math.min(GuideArt.pop(t, RISE, 0.5), 1 - GuideArt.span(t, length() - 0.9, length() - 0.5));
        if (up > 0.01) {
            Point2D.Double from = plane.at(2.5, 1.5);
            double turn = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, FLIP, FLIP + 0.7));
            Graphics2D gc = GuideText.faded(g, up * 1.5);
            double e = Math.min(1, up);
            gc.translate(Anim.lerp(from.x, CX, e), Anim.lerp(from.y - 40, CY, e) + Math.sin(t * 1.8) * 2.5);
            gc.scale((0.25 + 0.75 * up) * Math.max(0.03, Math.abs(Math.cos(turn * Math.PI))), 0.25 + 0.75 * up);
            RoundRectangle2D shape = new RoundRectangle2D.Double(-W / 2, -H / 2, W, H, 26, 26);
            gc.setColor(new Color(0, 0, 0, 110));
            gc.fill(new RoundRectangle2D.Double(-W / 2 + 4, -H / 2 + 12, W, H, 26, 26));
            if (turn < 0.5) {
                paintBack(gc, shape);
            } else {
                paintFront(gc, shape, drawn, accent);
            }
            gc.dispose();
        }
    }

    private void paintBack(Graphics2D g, RoundRectangle2D shape) {
        Color violet = GuideArt.SURPRISE;
        g.setPaint(new GradientPaint((float) (-W / 2), (float) (-H / 2), Theme.mix(violet, Color.WHITE, 0.15f),
                (float) (W / 2), (float) (H / 2), Theme.mix(violet, Color.BLACK, 0.35f)));
        g.fill(shape);
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new RoundRectangle2D.Double(-W / 2 + 10, -H / 2 + 10, W - 20, H - 20, 18, 18));
        Icons.draw(g, Icon.GIFT, -34, -62, 68, Color.WHITE);
        g.setFont(Theme.display(900, 17f));
        g.setColor(Color.WHITE);
        GuideSigns.centered(g, "Surprise!", 0, 46);
    }

    private void paintFront(Graphics2D g, RoundRectangle2D shape, Surprise drawn, Color accent) {
        g.setPaint(new GradientPaint(0, (float) (-H / 2), new Color(0x402617), 0, (float) (H / 2), Theme.INK));
        g.fill(shape);
        g.setColor(Theme.alpha(accent, 0.8f));
        g.setStroke(new BasicStroke(2f));
        g.draw(shape);
        g.setColor(Theme.alpha(accent, 0.16f));
        g.fill(new Ellipse2D.Double(-36, -H / 2 + 22, 72, 72));
        Icons.draw(g, iconOf(drawn), -20, -H / 2 + 38, 40, accent);
        g.setFont(Theme.drawn(600, 11f));
        g.setColor(Theme.CHALK_FAINT);
        GuideSigns.centered(g, drawn.percent() + "% chance", 0, 2);
        float size = 14.5f;
        g.setFont(Theme.display(900, size));
        while (Words.width(g.getFontMetrics(), drawn.title()) > W - 24 && size > 9f) {
            size -= 0.5f;
            g.setFont(Theme.display(900, size));
        }
        g.setColor(Theme.CHALK);
        GuideSigns.centered(g, drawn.title(), 0, 28);
        g.setFont(Theme.drawn(500, 12.5f));
        g.setColor(Theme.CHALK_DIM);
        FontMetrics fm = g.getFontMetrics();
        double y = 52;
        String line = "";
        for (String word : Words.say(drawn.text()).split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (Words.width(fm, longer) > W - 30 && !line.isEmpty()) {
                GuideSigns.centered(g, line, 0, y);
                y += fm.getHeight();
                line = word;
            } else {
                line = longer;
            }
        }
        GuideSigns.centered(g, line, 0, y);
    }

    /** All six cards with their odds; the one that was drawn lights up. */
    private void paintList(Graphics2D g, Surprise drawn, double lit, Color accent) {
        double x = 24;
        double w = 300;
        g.setFont(Theme.drawn(700, 11.5f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, "SIX CARDS, ONE IS DRAWN", (float) (x + 4), -203f);
        Surprise[] all = Surprise.values();
        for (int i = 0; i < all.length; i++) {
            Surprise s = all[i];
            double on = s == drawn ? lit : 0;
            Color c = good(s) ? Theme.GOLD : Theme.DANGER;
            double y = -190 + i * 62;
            Graphics2D gr = GuideText.faded(g, 0.62 + 0.38 * on);
            gr.translate(-8 * Anim.Ease.OUT_CUBIC.apply(on), 0);
            GuideSigns.plate(gr, x, y, w, 52, 18);
            if (on > 0) {
                RoundRectangle2D row = new RoundRectangle2D.Double(x, y, w, 52, 18, 18);
                gr.setColor(Theme.alpha(c, (float) (0.14 * on)));
                gr.fill(row);
                gr.setColor(Theme.alpha(c, (float) (0.9 * on)));
                gr.setStroke(new BasicStroke(1.8f));
                gr.draw(row);
            }
            gr.setColor(Theme.alpha(c, 0.18f));
            gr.fill(new Ellipse2D.Double(x + 11, y + 10, 32, 32));
            Icons.draw(gr, iconOf(s), x + 18, y + 17, 18, c);
            gr.setFont(Theme.drawn(700, 14f));
            gr.setColor(Theme.CHALK);
            Words.draw(gr, s.title(), (float) (x + 54), (float) (y + 31));
            gr.setFont(Theme.drawnMono(600, 12f));
            gr.setColor(Theme.CHALK_DIM);
            String odds = s.percent() + "%";
            Words.draw(gr, odds, (float) (x + w - 16 - Words.width(gr.getFontMetrics(), odds)), (float) (y + 31));
            gr.dispose();
        }
    }
}
