package View.screens;

import Model.Board;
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
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** The mouse shows the three kinds of help: a tip on a square, the Board key and the pause. */
final class GuideHelpScene extends GuideScene {
    private static final Color RED = Theme.player(PlayerColor.RED);
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final Color BLUE = Theme.player(PlayerColor.BLUE);
    private static final double TIP = 1.5;
    private static final double TO_KEY = 4.2;
    private static final double KEY = 5.3;
    private static final double PAUSE = 9.0;
    private static final double PX = 62;
    private static final double PY = -204;
    private static final double PW = 262;
    private static final Color ORANGE = new Color(0xFF8A4C);
    private static final String[] LOG = {"Red rolled a six and rolls again", "Blue landed on a star",
        "Red left the castle", "Blue rolled 3", "Red rolled 4"};
    private static final String[] KEY_NAMES = {"Start", "Safe", "Question", "Surprise", "Double Block"};

    private final Plane plane = new Plane(-150, 56, 57, 5, 3);

    @Override
    double length() {
        return 12.5;
    }

    @Override
    double poster() {
        return 7;
    }

    @Override
    int step(double t, int round) {
        return t < TO_KEY ? 0 : t < PAUSE - 0.4 ? 1 : 2;
    }

    private void paintBoard(Graphics2D g) {
        GuideArt.slab(g, plane, -0.3, -0.3, 5.6, 3.6, 0.9);
        Graphics2D gp = plane.on(g);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 5; c++) {
                if (r == 2 && c == 0) {
                    GuideArt.tile(gp, c, r, RED, Mark.START);
                } else if (r == 0 && c == 3) {
                    GuideArt.tile(gp, c, r, Theme.LEVEL_EASY, Mark.QUESTION, null, 1);
                } else if (r == 2 && c == 4) {
                    GuideArt.tile(gp, c, r, GuideArt.SURPRISE, Mark.GIFT);
                } else {
                    GuideArt.tile(gp, c, r, Theme.TILE, r == 1 && c == 2 ? Mark.STAR : Mark.NONE);
                }
            }
        }
        gp.dispose();
    }

    @Override
    void paint(Graphics2D g, double t, int round, double pixels) {
        boolean paused = t >= PAUSE;
        // the light under the board is part of the still picture
        still(g, "board", pixels, gi -> {
            GuideArt.light(gi, plane, 5, 3, ORANGE, 1);
            paintBoard(gi);
        });
        if (t >= TIP && t < TO_KEY + 0.3) {
            Graphics2D gp = plane.on(g);
            GuideArt.squareRing(gp, 2, 1, Theme.CHALK, 0, 0.8, false);
            gp.dispose();
        }
        List<Pawn> all = new ArrayList<>();
        all.add(new Pawn(RED, 0.5, 2.5));
        all.add(new Pawn(BLUE, 3.5, 1.5));
        pawns(g, plane, all, pixels);

        paintDark(g, GuideArt.span(t, PAUSE, PAUSE + 0.3));

        paintTip(g, GuideArt.window(t, TIP, TO_KEY + 0.3, 0.2));

        paintPanel(g, t, paused);
        paintEsc(g, t, paused);

        GuideSigns.chip(g, -150, -160, "HOVER A SQUARE", ORANGE, GuideArt.window(t, 0.2, TO_KEY, 0.2));
        GuideSigns.chip(g, -150, -160, "OPEN THE BOARD KEY", ORANGE, GuideArt.window(t, TO_KEY, PAUSE - 0.4, 0.2));
        GuideSigns.chip(g, -150, -160, "ESC: GAME AND CLOCK STOP", Theme.GOLD, GuideArt.window(t, PAUSE - 0.4, length(), 0.2));

        paintMouse(g, t);
    }

    /** Paused: the board goes dark. */
    private void paintDark(Graphics2D g, double dark) {
        if (dark > 0) {
            g.setColor(new Color(18, 8, 4, (int) (150 * dark)));
            g.fill(plane.onScreen(new RoundRectangle2D.Double(-0.3, -0.3, 5.6, 3.6, 0.9, 0.9)));
            Point2D.Double mid = plane.at(2.5, 1.5);
            GuideSigns.chip(g, mid.x, mid.y, "PAUSED", Theme.GOLD, dark);
        }
    }

    /** The tip over the star. */
    private void paintTip(Graphics2D g, double tip) {
        if (tip <= 0) {
            return;
        }
        Point2D.Double star = plane.at(2.5, 1.1);
        Graphics2D gt = GuideText.faded(g, tip);
        Font titleFont = Theme.drawn(700, 13f);
        Font textFont = Theme.drawn(500, 12.5f);
        String text = "Pieces on a star can't be captured";
        double w = Words.width(gt.getFontMetrics(textFont), text) + 24;
        double x = star.x - w / 2;
        double y = star.y - 58 + (1 - tip) * 6;
        gt.setColor(new Color(27, 13, 6, 240));
        gt.fill(new RoundRectangle2D.Double(x, y, w, 46, 12, 12));
        gt.setColor(Theme.LINE_STRONG);
        gt.setStroke(new BasicStroke(1f));
        gt.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, 45, 12, 12));
        gt.setFont(titleFont);
        gt.setColor(Theme.CHALK);
        Words.draw(gt, "Safe square", (float) (x + 12), (float) (y + 19));
        gt.setFont(textFont);
        gt.setColor(Theme.CHALK_DIM);
        Words.draw(gt, text, (float) (x + 12), (float) (y + 36));
        gt.dispose();
    }

    /** The mouse goes to the star, then to the Board key button. */
    private void paintMouse(Graphics2D g, double t) {
        Point2D.Double star = plane.at(2.5, 1.5);
        double first = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, 0.5, TIP));
        double second = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, TO_KEY, KEY - 0.2));
        double x = Anim.lerp(Anim.lerp(-40, star.x + 4, first), PX + PW - 62, second);
        double y = Anim.lerp(Anim.lerp(190, star.y + 2, first), PY + 86, second);
        GuideSigns.pointer(g, x, y, GuideArt.span(t, KEY, KEY + 0.3) % 1, GuideArt.window(t, 0.3, PAUSE - 0.2, 0.25));
    }

    /** The side panel of the game, small: the clock, the pause button and the Board key. */
    private void paintPanel(Graphics2D g, double t, boolean paused) {
        GuideSigns.plate(g, PX, PY, PW, 408, 26);
        paintClock(g, t, paused);

        paintKeyButton(g, t);

        // until the key is opened, the panel shows the game log, as in a game
        paintLog(g, 1 - GuideArt.span(t, KEY, KEY + 0.25));

        // the key itself opens under the button
        double shown = GuideArt.span(t, KEY + 0.1, KEY + 0.6);
        for (int i = 0; i < KEY_NAMES.length; i++) {
            double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(shown * 3 - i * 0.4));
            if (in <= 0) {
                continue;
            }
            Graphics2D gr = GuideText.faded(g, in);
            double x = PX + 26;
            double y = PY + 124 + i * 54 + (1 - in) * 10;
            Graphics2D gt = (Graphics2D) gr.create();
            gt.translate(x, y);
            gt.scale(40, 40);
            paintKeyTile(gt, i);
            gt.dispose();
            gr.setFont(Theme.drawn(700, 14f));
            gr.setColor(Theme.CHALK);
            Words.draw(gr, KEY_NAMES[i], (float) (x + 54), (float) (y + 25));
            gr.dispose();
        }
    }

    /** The clock and the pause button. */
    private void paintClock(Graphics2D g, double t, boolean paused) {
        // clock
        long seconds = 161 + (long) Math.floor(Math.min(t, PAUSE));
        Icons.draw(g, Icon.CLOCK, PX + 20, PY + 21, 20, paused ? Theme.GOLD : Theme.CHALK_DIM);
        g.setFont(Theme.drawnMono(600, 21f));
        g.setColor(paused ? Theme.GOLD : Theme.CHALK);
        Words.draw(g, Theme.formatDuration(seconds), (float) (PX + 50), (float) (PY + 39));
        // pause button
        double bx = PX + PW - 40;
        double by = PY + 31;
        g.setColor(paused ? Theme.GOLD : Theme.alpha(Color.WHITE, 0.08f));
        g.fill(new Ellipse2D.Double(bx - 18, by - 18, 36, 36));
        g.setColor(Theme.alpha(Color.WHITE, 0.2f));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new Ellipse2D.Double(bx - 18, by - 18, 36, 36));
        Icons.draw(g, Icon.PAUSE, bx - 8, by - 8, 16, paused ? Theme.INK : Theme.CHALK);
    }

    /** The Board key button; it lights up when it is pressed. */
    private void paintKeyButton(Graphics2D g, double t) {
        boolean open = t >= KEY + 0.1;
        double press = Math.sin(Math.PI * GuideArt.span(t, KEY, KEY + 0.3));
        RoundRectangle2D button = new RoundRectangle2D.Double(PX + 18, PY + 66, PW - 36, 36, 36, 36);
        g.setColor(Theme.alpha(Color.WHITE, (float) (0.07 + 0.12 * press + (open ? 0.05 : 0))));
        g.fill(button);
        g.setColor(Theme.alpha(Color.WHITE, open ? 0.45f : 0.2f));
        g.draw(button);
        g.setFont(Theme.drawn(700, 13.5f));
        FontMetrics fm = g.getFontMetrics();
        double tw = Words.width(fm, "Board key") + 24;
        Icons.draw(g, Icon.QUESTION, PX + PW / 2 - tw / 2, PY + 76, 16, Theme.CHALK);
        g.setColor(Theme.CHALK);
        Words.draw(g, "Board key", (float) (PX + PW / 2 - tw / 2 + 24), (float) (PY + 89));
    }

    private void paintLog(Graphics2D g, double log) {
        if (log <= 0) {
            return;
        }
        Graphics2D gl = GuideText.faded(g, log);
        gl.setFont(Theme.drawn(700, 11.5f));
        gl.setColor(Theme.CHALK_FAINT);
        Words.draw(gl, "GAME LOG", (float) (PX + 26), (float) (PY + 140));
        gl.setFont(Theme.drawn(500, 13f));
        for (int i = 0; i < LOG.length; i++) {
            double y = PY + 170 + i * 32;
            gl.setColor(i % 2 == 0 ? RED : BLUE);
            gl.fill(new Ellipse2D.Double(PX + 26, y - 9, 8, 8));
            gl.setColor(Theme.alpha(Theme.CHALK_DIM, 1f - i * 0.16f));
            Words.draw(gl, LOG[i], (float) (PX + 44), (float) y);
        }
        gl.dispose();
    }

    /** The square of one line of the Board key. */
    private static void paintKeyTile(Graphics2D gt, int i) {
        switch (i) {
            case 0 -> GuideArt.tile(gt, 0, 0, RED, Mark.START);
            case 1 -> GuideArt.tile(gt, 0, 0, Theme.TILE, Mark.STAR);
            case 2 -> GuideArt.tile(gt, 0, 0, Theme.LEVEL_MEDIUM, Mark.QUESTION, null, 2);
            case 3 -> GuideArt.tile(gt, 0, 0, GuideArt.SURPRISE, Mark.GIFT);
            default -> {
                GuideArt.tile(gt, 0, 0, Theme.TILE, Mark.NONE);
                GuideArt.blockRing(gt, 0, 0, PlayerColor.GREEN, 1);
                gt.setColor(GREEN);
                gt.fill(new Ellipse2D.Double(0.2, 0.2, 0.36, 0.36));
                gt.fill(new Ellipse2D.Double(0.44, 0.44, 0.36, 0.36));
            }
        }
    }

    /** The Esc key under the board; it goes down when the game is paused. */
    private void paintEsc(Graphics2D g, double t, boolean paused) {
        double down = Math.sin(Math.PI * GuideArt.span(t, PAUSE - 0.15, PAUSE + 0.35)) * 4;
        double x = -206;
        double y = 186;
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Double(x, y + 6, 66, 42, 12, 12));
        g.setColor(new Color(0x493022));
        g.fill(new RoundRectangle2D.Double(x, y + 5, 66, 42, 12, 12));
        g.setPaint(new GradientPaint(0, (float) y, new Color(0x6B4B3A), 0, (float) (y + 42), new Color(0x533729)));
        g.fill(new RoundRectangle2D.Double(x, y + down, 66, 42, 12, 12));
        g.setColor(paused ? Theme.GOLD : Theme.alpha(Color.WHITE, 0.3f));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new RoundRectangle2D.Double(x + 0.7, y + down + 0.7, 64.6, 40.6, 12, 12));
        g.setFont(Theme.drawn(700, 15f));
        g.setColor(Theme.CHALK);
        GuideSigns.centered(g, "Esc", x + 33, y + down + 26.5);
        g.setFont(Theme.drawn(600, 13f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, paused ? "paused, Esc again to go on" : "pauses the game", (float) (x + 80), (float) (y + 29));
    }
}
