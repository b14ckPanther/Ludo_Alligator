package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import View.screens.GuideArt.Plane;
import View.ui.Anim;
import View.ui.Theme;
import View.ui.Words;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;

/** The real board of each level, one after the other, and how far a roll goes on it. */
final class GuideLevelsScene extends GuideScene {
    /** How wide the name plate of a level is. */
    private static final double TAB = 186;
    private static final double CELL = 18;
    private static final double MIDDLE = -40;
    /** When each example starts: Easy, Medium, Medium with a 1, Hard. */
    private static final double[] STARTS = {0, 3.2, 6.4, 9.6};
    private static final int[] LEVEL = {0, 1, 1, 2};
    private static final int[] STEP = {5, 4, 5, 3};
    private static final int[] SECOND = {0, 3, 1, 6};
    private static final String[] SECOND_NAME = {"", "Boost", "Boost", "UltraBoost"};
    private static final String[] BOARD = {"CLASSIC BOARD", "ONE OUTER RING", "TWO OUTER RINGS"};

    private final Difficulty[] levels = Difficulty.values();
    private final Board[] boards = new Board[levels.length];
    private final Plane[] planes = new Plane[levels.length];

    GuideLevelsScene() {
        for (int i = 0; i < levels.length; i++) {
            int n = levels[i].gridSize();
            boards[i] = BoardFactory.create(levels[i], new Random(7));
            planes[i] = new Plane(0, MIDDLE, CELL, n, n);
        }
    }

    @Override
    double length() {
        return 13;
    }

    @Override
    double poster() {
        return 5.2;
    }

    private static int example(double t) {
        int k = 0;
        for (int i = 0; i < STARTS.length; i++) {
            if (t >= STARTS[i]) {
                k = i;
            }
        }
        return k;
    }

    @Override
    int step(double t, int round) {
        return LEVEL[example(t)];
    }

    private static Color colorOf(Difficulty level) {
        return switch (level) {
            case EASY -> Theme.LEVEL_EASY;
            case MEDIUM -> Theme.LEVEL_MEDIUM;
            case HARD -> Theme.LEVEL_HARD;
        };
    }

    private void paintBoard(Graphics2D g, int i) {
        int n = levels[i].gridSize();
        GuideArt.slab(g, planes[i], -0.35, -0.35, n + 0.7, n + 0.7, 1.4);
        Graphics2D gp = planes[i].on(g);
        for (PlayerColor color : PlayerColor.values()) {
            double[] corner = castleCorner(color, n);
            GuideArt.castle(gp, color, corner[0], corner[1], 6);
        }
        squares(gp, boards[i], n, n);
        middle(gp, n);
        gp.dispose();
    }

    /** How much a level is the one being shown: 0 to 1. */
    private double lit(int level, double t) {
        double from = level == 0 ? -1 : level == 1 ? STARTS[1] : STARTS[3];
        double to = level == 0 ? STARTS[1] : level == 1 ? STARTS[3] : 99;
        return Math.min(GuideArt.span(t, from - 0.2, from + 0.2), 1 - GuideArt.span(t, to - 0.2, to + 0.2));
    }

    @Override
    void paint(Graphics2D g, double t, int round, double pixels) {
        for (int i = 0; i < levels.length; i++) {
            int level = i;
            double on = lit(i, t);
            if (on > 0.01) {
                // the board of the level; the next one grows out of it
                Graphics2D gb = GuideText.faded(g, on);
                // the light, drawn once; fading it is the same as a weaker light
                still(gb, "light" + i, pixels, gi -> GuideArt.light(gi, planes[level], levels[level].gridSize(),
                        levels[level].gridSize(), colorOf(levels[level]), 1));
                double grow = 0.94 + 0.06 * Anim.Ease.OUT_CUBIC.apply(on);
                gb.translate(0, MIDDLE);
                gb.scale(grow, grow);
                gb.translate(0, -MIDDLE);
                still(gb, "level" + i, pixels, gi -> paintBoard(gi, level));
                gb.dispose();
            }

            paintTab(g, i, on);
        }

        // one roll worked out, big
        int k = example(t);
        double from = STARTS[k];
        double to = k + 1 < STARTS.length ? STARTS[k + 1] : length();
        Graphics2D gf = GuideText.faded(g, GuideArt.window(t, from, to, 0.22));
        GuideSigns.plate(gf, -250, 126, 500, 100, 28);
        Color level = colorOf(levels[LEVEL[k]]);
        gf.setColor(Theme.alpha(level, 0.9f));
        gf.fill(new RoundRectangle2D.Double(-250 + 26, 126, 70, 4, 4, 4));
        paintExample(gf, k, t - from, t);
        gf.dispose();
    }

    /** One of the three levels in a row on top; the one being shown is lit. */
    private void paintTab(Graphics2D g, int i, double on) {
        Color color = colorOf(levels[i]);
        double x = (i - 1) * (TAB + 8) - TAB / 2;
        Graphics2D gl = GuideText.faded(g, 0.55 + 0.45 * on);
        GuideSigns.plate(gl, x, -240, TAB, 40, 16);
        RoundRectangle2D shape = new RoundRectangle2D.Double(x, -240, TAB, 40, 16, 16);
        gl.setColor(Theme.alpha(color, (float) (0.2 * on)));
        gl.fill(shape);
        gl.setColor(Theme.alpha(color, (float) (0.95 * on)));
        gl.setStroke(new BasicStroke(1.8f));
        gl.draw(shape);
        gl.setFont(Theme.display(700, 13f));
        gl.setColor(Theme.mix(color, Color.WHITE, 0.3f + 0.5f * (float) on));
        Words.draw(gl, levels[i].displayName(), (float) (x + 16), -222.5f);
        gl.setFont(Theme.drawn(600, 9.5f));
        gl.setColor(Theme.CHALK_DIM);
        Words.draw(gl, BOARD[i], (float) (x + 16), -208.5f);
        double dice = x + TAB - (i == 0 ? 26 : 52);
        GuideArt.die(gl, dice, -220, 22, 5, 0, 0);
        if (i > 0) {
            GuideArt.numberDie(gl, dice + 27, -220, 22, i == 1 ? "1-3" : "1-6", 0);
        }
        gl.dispose();
    }

    private void paintExample(Graphics2D g, int k, double since, double t) {
        Font words = Theme.display(700, 20f);
        Font big = Theme.display(900, 24f);
        Font small = Theme.drawn(600, 11f);
        FontMetrics fm = g.getFontMetrics(words);
        double rolling = GuideArt.rolling(since, 0.25, 0.95);
        boolean two = SECOND[k] > 0;
        int moves = two ? STEP[k] * (SECOND[k] - 1) : STEP[k];
        String times = GuideText.sign(words, '\u00D7', "x");
        String minus = GuideText.sign(words, '\u2212', "-");
        String result = moves == 0 ? "0, no move" : moves + " squares";
        double die = 46;
        double gap = 14;
        double width = die + gap + Words.width(fm, "=") + gap + Words.width(g.getFontMetrics(big), result);
        if (two) {
            width += gap + Words.width(fm, times) + gap + Words.width(fm, "(") + 8 + die + 10
                    + Words.width(fm, minus + " 1 )") + gap;
        }
        double x = -width / 2;
        double y = 166;
        double base = y + fm.getAscent() / 2.0 - 3;
        GuideArt.die(g, x + die / 2, y, die, STEP[k], rolling, t);
        label(g, small, "Step", x + die / 2, y + 44);
        x += die + gap;
        g.setFont(words);
        g.setColor(Theme.CHALK_DIM);
        if (two) {
            Words.draw(g, times, (float) x, (float) base);
            x += Words.width(fm, times) + gap;
            Words.draw(g, "(", (float) x, (float) base);
            x += Words.width(fm, "(") + 8;
            GuideArt.numberDie(g, x + die / 2, y, die, String.valueOf(SECOND[k]), rolling);
            label(g, small, SECOND_NAME[k], x + die / 2, y + 44);
            x += die + 10;
            g.setFont(words);
            g.setColor(Theme.CHALK_DIM);
            Words.draw(g, minus + " 1 )", (float) x, (float) base);
            x += Words.width(fm, minus + " 1 )") + gap;
        }
        Words.draw(g, "=", (float) x, (float) base);
        x += Words.width(fm, "=") + gap;
        double pop = GuideArt.pop(since, 1.05, 0.4);
        if (pop > 0) {
            Graphics2D gr = GuideText.faded(g, pop);
            gr.setFont(big);
            gr.setColor(moves == 0 ? Theme.DANGER : Theme.CHALK);
            Words.draw(gr, result, (float) x, (float) (base + 2 + (1 - Math.min(1, pop)) * 8));
            gr.dispose();
        }
    }

    private static void label(Graphics2D g, Font font, String text, double cx, double y) {
        g.setFont(font);
        g.setColor(Theme.CHALK_FAINT);
        GuideSigns.centered(g, text, cx, y);
    }
}
