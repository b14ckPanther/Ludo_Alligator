package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import Model.QuestionLevel;
import Model.Surprise;
import View.screens.GuideArt.Mark;
import View.screens.GuideArt.Plane;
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
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The scenes of the last four chapters: the three levels and their dice, a
 * question, a surprise card and the help the game gives while playing.
 */
final class GuideCardScenes {
    private static final Color RED = Theme.player(PlayerColor.RED);
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final Color BLUE = Theme.player(PlayerColor.BLUE);

    private GuideCardScenes() { }

    private static Graphics2D faded(Graphics2D g, double alpha) {
        Graphics2D copy = (Graphics2D) g.create();
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(alpha)));
        return copy;
    }

    /** The sign the font has for this, or the plain one if it has none. */
    private static String sign(Font font, char wanted, String plain) {
        return font.canDisplay(wanted) ? String.valueOf(wanted) : plain;
    }

    // ----------------------------------------------------------- the levels

    /** The real board of each level, one after the other, and how far a roll goes on it. */
    static final class Levels extends GuideScene {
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

        Levels() {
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
            double tab = 186;
            for (int i = 0; i < levels.length; i++) {
                int level = i;
                double on = lit(i, t);
                if (on > 0.01) {
                    // the board of the level; the next one grows out of it
                    Graphics2D gb = faded(g, on);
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

                // the three levels in a row on top; the one being shown is lit
                Color color = colorOf(levels[i]);
                double x = (i - 1) * (tab + 8) - tab / 2;
                Graphics2D gl = faded(g, 0.55 + 0.45 * on);
                GuideArt.plate(gl, x, -240, tab, 40, 16);
                RoundRectangle2D shape = new RoundRectangle2D.Double(x, -240, tab, 40, 16, 16);
                gl.setColor(Theme.alpha(color, (float) (0.2 * on)));
                gl.fill(shape);
                gl.setColor(Theme.alpha(color, (float) (0.95 * on)));
                gl.setStroke(new BasicStroke(1.8f));
                gl.draw(shape);
                gl.setFont(Theme.display(700, 13f));
                gl.setColor(Theme.mix(color, Color.WHITE, 0.3f + 0.5f * (float) on));
                gl.drawString(levels[i].displayName(), (float) (x + 16), -222.5f);
                gl.setFont(Theme.ui(600, 9.5f));
                gl.setColor(Theme.CHALK_DIM);
                gl.drawString(BOARD[i], (float) (x + 16), -208.5f);
                double dice = x + tab - (i == 0 ? 26 : 52);
                GuideArt.die(gl, dice, -220, 22, 5, 0, 0);
                if (i > 0) {
                    GuideArt.numberDie(gl, dice + 27, -220, 22, i == 1 ? "1-3" : "1-6", 0);
                }
                gl.dispose();
            }

            // one roll worked out, big
            int k = example(t);
            double from = STARTS[k];
            double to = k + 1 < STARTS.length ? STARTS[k + 1] : length();
            Graphics2D gf = faded(g, GuideArt.window(t, from, to, 0.22));
            GuideArt.plate(gf, -250, 126, 500, 100, 28);
            Color level = colorOf(levels[LEVEL[k]]);
            gf.setColor(Theme.alpha(level, 0.9f));
            gf.fill(new RoundRectangle2D.Double(-250 + 26, 126, 70, 4, 4, 4));
            paintExample(gf, k, t - from, t);
            gf.dispose();
        }

        private void paintExample(Graphics2D g, int k, double since, double t) {
            Font words = Theme.display(700, 20f);
            Font big = Theme.display(900, 24f);
            Font small = Theme.ui(600, 11f);
            FontMetrics fm = g.getFontMetrics(words);
            double rolling = GuideArt.rolling(since, 0.25, 0.95);
            boolean two = SECOND[k] > 0;
            int moves = two ? STEP[k] * (SECOND[k] - 1) : STEP[k];
            String times = sign(words, '\u00D7', "x");
            String minus = sign(words, '\u2212', "-");
            String result = moves == 0 ? "0, no move" : moves + " squares";
            double die = 46;
            double gap = 14;
            double width = die + gap + fm.stringWidth("=") + gap + g.getFontMetrics(big).stringWidth(result);
            if (two) {
                width += gap + fm.stringWidth(times) + gap + fm.stringWidth("(") + 8 + die + 10
                        + fm.stringWidth(minus + " 1 )") + gap;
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
                g.drawString(times, (float) x, (float) base);
                x += fm.stringWidth(times) + gap;
                g.drawString("(", (float) x, (float) base);
                x += fm.stringWidth("(") + 8;
                GuideArt.numberDie(g, x + die / 2, y, die, String.valueOf(SECOND[k]), rolling);
                label(g, small, SECOND_NAME[k], x + die / 2, y + 44);
                x += die + 10;
                g.setFont(words);
                g.setColor(Theme.CHALK_DIM);
                g.drawString(minus + " 1 )", (float) x, (float) base);
                x += fm.stringWidth(minus + " 1 )") + gap;
            }
            g.drawString("=", (float) x, (float) base);
            x += fm.stringWidth("=") + gap;
            double pop = GuideArt.pop(since, 1.05, 0.4);
            if (pop > 0) {
                Graphics2D gr = faded(g, pop);
                gr.setFont(big);
                gr.setColor(moves == 0 ? Theme.DANGER : Theme.CHALK);
                gr.drawString(result, (float) x, (float) (base + 2 + (1 - Math.min(1, pop)) * 8));
                gr.dispose();
            }
        }

        private static void label(Graphics2D g, Font font, String text, double cx, double y) {
            g.setFont(font);
            g.setColor(Theme.CHALK_FAINT);
            GuideArt.centered(g, text, cx, y);
        }
    }

    // ------------------------------------------------------------ questions

    /** A piece lands on a yellow question square, the question is answered and the piece moves. */
    static final class Questions extends GuideScene {
        private static final int COLS = 9;
        private static final double LAND = 1.8;
        private static final double ASK = 1.9;
        private static final double CLICK = 4.4;
        private static final double CLOSE = 5.9;
        private static final double MOVE = 6.5;
        private static final double CARD_W = 340;
        private static final double CARD_H = 204;
        private static final double CARD_X = -CARD_W / 2 + 34;
        private static final double CARD_Y = -190;
        private static final String[] ANSWERS = {"Two", "Four", "Six", "Eight"};
        private static final int RIGHT = 1;
        private static final int WRONG = 2;

        private final Plane plane = new Plane(0, 124, Plane.fit(COLS + 0.6, 2.6, 600, 999), COLS, 2);

        @Override
        double length() {
            return 11.5;
        }

        @Override
        double poster() {
            return 5.2;
        }

        @Override
        int step(double t, int round) {
            return t < ASK ? 0 : t < CLICK ? 1 : 2;
        }

        private static double[] lane(int i) {
            return new double[]{i + 0.5, 1.5};
        }

        private void paintBoard(Graphics2D g) {
            GuideArt.slab(g, plane, -0.3, -0.3, COLS + 0.6, 2.6, 0.9);
            Graphics2D gp = plane.on(g);
            for (int c = 0; c < COLS; c++) {
                GuideArt.tile(gp, c, 0, c == 7 ? GuideArt.SURPRISE : Theme.TILE,
                        c == 7 ? Mark.GIFT : c == 3 ? Mark.STAR : Mark.NONE);
                QuestionLevel level = c == 1 ? QuestionLevel.EASY : c == 4 ? QuestionLevel.MEDIUM
                        : c == 7 ? QuestionLevel.HARD : null;
                if (level == null) {
                    GuideArt.tile(gp, c, 1, Theme.TILE, Mark.NONE);
                } else {
                    GuideArt.tile(gp, c, 1, Theme.level(level), Mark.QUESTION, null, level.steps());
                }
            }
            gp.dispose();
        }

        @Override
        void paint(Graphics2D g, double t, int round, double pixels) {
            boolean right = round % 2 == 0;
            int chosen = right ? RIGHT : WRONG;
            Color verdict = right ? Theme.SUCCESS : Theme.DANGER;
            // the light under the board is part of the still picture
            still(g, "board", pixels, gi -> {
                GuideArt.light(gi, plane, COLS, 2, Theme.LEVEL_MEDIUM, 1);
                paintBoard(gi);
            });
            Graphics2D gp = plane.on(g);
            double wave = GuideArt.span(t, LAND, LAND + 0.8);
            GuideArt.squareRing(gp, 4, 1, Theme.LEVEL_MEDIUM, 0.3 * wave, wave > 0 ? 1 - wave : 0, false);
            gp.dispose();

            double[] piece = t < MOVE
                    ? GuideArt.hop(new double[][]{lane(2), lane(3), lane(4)}, (t - 1.1) / 0.35, 0.55)
                    : GuideArt.hop(right ? new double[][]{lane(4), lane(5), lane(6)}
                            : new double[][]{lane(4), lane(3), lane(2)}, (t - MOVE) / 0.35, 0.55);
            pawns(g, plane, List.of(Pawn.hopping(BLUE, piece, 1)), pixels);

            // how far the answer moved the piece
            double moved = GuideArt.window(t, MOVE, MOVE + 2.2, 0.3);
            if (moved > 0) {
                Point2D.Double at = plane.at(piece[0], piece[1]);
                Graphics2D gm = faded(g, moved);
                Font font = Theme.display(900, 26f);
                gm.setFont(font);
                String text = (right ? "+" : sign(font, '\u2212', "-")) + "2";
                double y = at.y - 96 - 14 * GuideArt.span(t, MOVE, MOVE + 2.2);
                gm.setColor(new Color(0, 0, 0, 120));
                GuideArt.centered(gm, text, at.x + 1.5, y + 2.5);
                gm.setColor(verdict);
                GuideArt.centered(gm, text, at.x, y);
                gm.dispose();
            }

            tray(g, HUD_X, HUD_Y, BLUE, 2, GuideArt.rolling(t, 0.3, 1.0), t, GuideArt.span(t, 0.1, 0.4));
            say(g, "BLUE ROLLS 2", BLUE, GuideArt.window(t, 0.2, 1.3, 0.2));
            say(g, "A YELLOW ? SQUARE", Theme.LEVEL_MEDIUM, GuideArt.window(t, 1.3, ASK + 0.2, 0.2));
            say(g, right ? "RIGHT: 2 SQUARES FORWARD" : "WRONG: 2 SQUARES BACK", verdict,
                    GuideArt.window(t, CLOSE + 0.2, length(), 0.2));

            double open = Math.min(GuideArt.pop(t, ASK, 0.45), 1 - GuideArt.span(t, CLOSE, CLOSE + 0.35));
            if (open > 0.01) {
                Graphics2D gc = faded(g, open * 1.4);
                gc.translate(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2 + (1 - Math.min(1, open)) * 30);
                gc.scale(0.82 + 0.18 * open, 0.82 + 0.18 * open);
                gc.translate(-(CARD_X + CARD_W / 2), -(CARD_Y + CARD_H / 2));
                paintCard(gc, t, chosen, right);
                gc.dispose();
            }

            // the mouse goes to an answer and clicks it
            double[] target = answerBox(chosen);
            double come = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, 2.9, CLICK - 0.2));
            GuideArt.pointer(g, Anim.lerp(230, target[0] + 96, come), Anim.lerp(120, target[1] + 22, come),
                    GuideArt.span(t, CLICK, CLICK + 0.3) % 1, GuideArt.window(t, 2.7, CLOSE, 0.25));
        }

        /** Top left corner of answer A to D on the card. */
        private static double[] answerBox(int i) {
            return new double[]{CARD_X + 18 + (i % 2) * 158, CARD_Y + 92 + (i / 2) * 48};
        }

        private void paintCard(Graphics2D g, double t, int chosen, boolean right) {
            Color level = Theme.LEVEL_MEDIUM;
            RoundRectangle2D card = new RoundRectangle2D.Double(CARD_X, CARD_Y, CARD_W, CARD_H, 26, 26);
            g.setColor(new Color(0, 0, 0, 90));
            g.fill(new RoundRectangle2D.Double(CARD_X + 3, CARD_Y + 10, CARD_W, CARD_H, 26, 26));
            g.setColor(Theme.INK_2);
            g.fill(card);
            g.setColor(Theme.alpha(level, 0.6f));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(card);
            g.setColor(level);
            g.fill(new RoundRectangle2D.Double(CARD_X + 18, CARD_Y + 18, 122, 22, 22, 22));
            g.setFont(Theme.ui(700, 11f));
            g.setColor(Theme.INK);
            GuideArt.centered(g, "MEDIUM QUESTION", CARD_X + 79, CARD_Y + 33);

            // the clock: 45 seconds, running until the answer is picked
            boolean answered = t >= CLICK + 0.15;
            double left = 45 - Math.max(0, Math.min(t, CLICK + 0.15) - ASK - 0.4) * 1.6;
            double cx = CARD_X + CARD_W - 38;
            double cy = CARD_Y + 34;
            g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.LINE_STRONG);
            g.draw(new Ellipse2D.Double(cx - 19, cy - 19, 38, 38));
            g.setColor(answered ? Theme.CHALK_FAINT : Theme.CHALK);
            g.draw(new Arc2D.Double(cx - 19, cy - 19, 38, 38, 90, 360 * left / 45, Arc2D.OPEN));
            g.setFont(Theme.mono(600, 13f));
            GuideArt.centered(g, String.valueOf((int) Math.ceil(left)), cx, cy + 4.5);

            g.setFont(Theme.ui(700, 15.5f));
            g.setColor(Theme.CHALK);
            g.drawString("How many pieces does each player have?", (float) (CARD_X + 18), (float) (CARD_Y + 72));

            for (int i = 0; i < ANSWERS.length; i++) {
                double[] box = answerBox(i);
                RoundRectangle2D shape = new RoundRectangle2D.Double(box[0], box[1], 146, 38, 14, 14);
                boolean picked = answered && i == chosen;
                boolean shownRight = answered && i == RIGHT;
                Color mark = picked ? (right ? Theme.SUCCESS : Theme.DANGER) : shownRight ? Theme.SUCCESS : null;
                boolean hover = !answered && i == chosen && t > CLICK - 0.5;
                g.setColor(mark != null && picked ? Theme.alpha(mark, 0.24f) : Theme.alpha(Color.WHITE, hover ? 0.13f : 0.06f));
                g.fill(shape);
                g.setColor(mark != null ? mark : Theme.alpha(Color.WHITE, hover ? 0.4f : 0.16f));
                g.setStroke(new BasicStroke(mark != null ? 1.8f : 1.2f));
                g.draw(shape);
                g.setColor(Theme.alpha(Color.WHITE, 0.1f));
                g.fill(new Ellipse2D.Double(box[0] + 8, box[1] + 8, 22, 22));
                g.setFont(Theme.ui(700, 12f));
                g.setColor(Theme.CHALK_DIM);
                GuideArt.centered(g, String.valueOf((char) ('A' + i)), box[0] + 19, box[1] + 23.5);
                g.setFont(Theme.ui(600, 14f));
                g.setColor(Theme.CHALK);
                g.drawString(ANSWERS[i], (float) (box[0] + 40), (float) (box[1] + 24));
                if (mark != null) {
                    if (picked && !right) {
                        g.setColor(mark);
                        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(new Line2D.Double(box[0] + 120, box[1] + 13, box[0] + 132, box[1] + 25));
                        g.draw(new Line2D.Double(box[0] + 132, box[1] + 13, box[0] + 120, box[1] + 25));
                    } else {
                        Icons.draw(g, Icon.CHECK, box[0] + 116, box[1] + 9, 20, mark);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ surprises

    /** A piece lands on a gift square and a card turns over; each time another one of the six. */
    static final class Surprises extends GuideScene {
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

            GuideArt.chip(g, CX, -222, "GREEN LANDS ON A GIFT", GREEN, GuideArt.window(t, 0.2, FLIP, 0.2));
            GuideArt.chip(g, CX, -222, good(drawn) ? "GOOD LUCK" : "BAD LUCK", accent,
                    GuideArt.window(t, TURNED, length(), 0.2));

            // the card comes up from the square and turns over
            double up = Math.min(GuideArt.pop(t, RISE, 0.5), 1 - GuideArt.span(t, length() - 0.9, length() - 0.5));
            if (up > 0.01) {
                Point2D.Double from = plane.at(2.5, 1.5);
                double turn = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, FLIP, FLIP + 0.7));
                Graphics2D gc = faded(g, up * 1.5);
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
            GuideArt.centered(g, "Surprise!", 0, 46);
        }

        private void paintFront(Graphics2D g, RoundRectangle2D shape, Surprise drawn, Color accent) {
            g.setPaint(new GradientPaint(0, (float) (-H / 2), new Color(0x183A42), 0, (float) (H / 2), Theme.INK));
            g.fill(shape);
            g.setColor(Theme.alpha(accent, 0.8f));
            g.setStroke(new BasicStroke(2f));
            g.draw(shape);
            g.setColor(Theme.alpha(accent, 0.16f));
            g.fill(new Ellipse2D.Double(-36, -H / 2 + 22, 72, 72));
            Icons.draw(g, iconOf(drawn), -20, -H / 2 + 38, 40, accent);
            g.setFont(Theme.ui(600, 11f));
            g.setColor(Theme.CHALK_FAINT);
            GuideArt.centered(g, drawn.percent() + "% chance", 0, 2);
            float size = 14.5f;
            g.setFont(Theme.display(900, size));
            while (g.getFontMetrics().stringWidth(drawn.title()) > W - 24 && size > 9f) {
                size -= 0.5f;
                g.setFont(Theme.display(900, size));
            }
            g.setColor(Theme.CHALK);
            GuideArt.centered(g, drawn.title(), 0, 28);
            g.setFont(Theme.ui(500, 12.5f));
            g.setColor(Theme.CHALK_DIM);
            FontMetrics fm = g.getFontMetrics();
            double y = 52;
            String line = "";
            for (String word : drawn.text().split(" ")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (fm.stringWidth(longer) > W - 30 && !line.isEmpty()) {
                    GuideArt.centered(g, line, 0, y);
                    y += fm.getHeight();
                    line = word;
                } else {
                    line = longer;
                }
            }
            GuideArt.centered(g, line, 0, y);
        }

        /** All six cards with their odds; the one that was drawn lights up. */
        private void paintList(Graphics2D g, Surprise drawn, double lit, Color accent) {
            double x = 24;
            double w = 300;
            g.setFont(Theme.ui(700, 11.5f));
            g.setColor(Theme.CHALK_DIM);
            g.drawString("SIX CARDS, ONE IS DRAWN", (float) (x + 4), -203f);
            Surprise[] all = Surprise.values();
            for (int i = 0; i < all.length; i++) {
                Surprise s = all[i];
                double on = s == drawn ? lit : 0;
                Color c = good(s) ? Theme.GOLD : Theme.DANGER;
                double y = -190 + i * 62;
                Graphics2D gr = faded(g, 0.62 + 0.38 * on);
                gr.translate(-8 * Anim.Ease.OUT_CUBIC.apply(on), 0);
                GuideArt.plate(gr, x, y, w, 52, 18);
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
                gr.setFont(Theme.ui(700, 14f));
                gr.setColor(Theme.CHALK);
                gr.drawString(s.title(), (float) (x + 54), (float) (y + 31));
                gr.setFont(Theme.mono(600, 12f));
                gr.setColor(Theme.CHALK_DIM);
                String odds = s.percent() + "%";
                gr.drawString(odds, (float) (x + w - 16 - gr.getFontMetrics().stringWidth(odds)), (float) (y + 31));
                gr.dispose();
            }
        }
    }

    // ----------------------------------------------------------------- help

    /** The mouse shows the three kinds of help: a tip on a square, the Board key and the pause. */
    static final class Help extends GuideScene {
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

            // paused: the board goes dark
            double dark = GuideArt.span(t, PAUSE, PAUSE + 0.3);
            if (dark > 0) {
                g.setColor(new Color(4, 14, 18, (int) (150 * dark)));
                g.fill(plane.onScreen(new RoundRectangle2D.Double(-0.3, -0.3, 5.6, 3.6, 0.9, 0.9)));
                Point2D.Double mid = plane.at(2.5, 1.5);
                GuideArt.chip(g, mid.x, mid.y, "PAUSED", Theme.GOLD, dark);
            }

            // the tip over the star
            double tip = GuideArt.window(t, TIP, TO_KEY + 0.3, 0.2);
            if (tip > 0) {
                Point2D.Double star = plane.at(2.5, 1.1);
                Graphics2D gt = faded(g, tip);
                Font titleFont = Theme.ui(700, 13f);
                Font textFont = Theme.ui(500, 12.5f);
                String text = "Pieces on a star can't be captured";
                double w = gt.getFontMetrics(textFont).stringWidth(text) + 24;
                double x = star.x - w / 2;
                double y = star.y - 58 + (1 - tip) * 6;
                gt.setColor(new Color(6, 23, 27, 240));
                gt.fill(new RoundRectangle2D.Double(x, y, w, 46, 12, 12));
                gt.setColor(Theme.LINE_STRONG);
                gt.setStroke(new BasicStroke(1f));
                gt.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, 45, 12, 12));
                gt.setFont(titleFont);
                gt.setColor(Theme.CHALK);
                gt.drawString("Safe square", (float) (x + 12), (float) (y + 19));
                gt.setFont(textFont);
                gt.setColor(Theme.CHALK_DIM);
                gt.drawString(text, (float) (x + 12), (float) (y + 36));
                gt.dispose();
            }

            paintPanel(g, t, paused);
            paintEsc(g, t, paused);

            GuideArt.chip(g, -150, -160, "HOVER A SQUARE", ORANGE, GuideArt.window(t, 0.2, TO_KEY, 0.2));
            GuideArt.chip(g, -150, -160, "OPEN THE BOARD KEY", ORANGE, GuideArt.window(t, TO_KEY, PAUSE - 0.4, 0.2));
            GuideArt.chip(g, -150, -160, "ESC: GAME AND CLOCK STOP", Theme.GOLD, GuideArt.window(t, PAUSE - 0.4, length(), 0.2));

            // the mouse: to the star, then to the Board key button
            Point2D.Double star = plane.at(2.5, 1.5);
            double first = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, 0.5, TIP));
            double second = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, TO_KEY, KEY - 0.2));
            double x = Anim.lerp(Anim.lerp(-40, star.x + 4, first), PX + PW - 62, second);
            double y = Anim.lerp(Anim.lerp(190, star.y + 2, first), PY + 86, second);
            GuideArt.pointer(g, x, y, GuideArt.span(t, KEY, KEY + 0.3) % 1, GuideArt.window(t, 0.3, PAUSE - 0.2, 0.25));
        }

        /** The side panel of the game, small: the clock, the pause button and the Board key. */
        private void paintPanel(Graphics2D g, double t, boolean paused) {
            GuideArt.plate(g, PX, PY, PW, 408, 26);
            // clock
            long seconds = 161 + (long) Math.floor(Math.min(t, PAUSE));
            Icons.draw(g, Icon.CLOCK, PX + 20, PY + 21, 20, paused ? Theme.GOLD : Theme.CHALK_DIM);
            g.setFont(Theme.mono(600, 21f));
            g.setColor(paused ? Theme.GOLD : Theme.CHALK);
            g.drawString(Theme.formatDuration(seconds), (float) (PX + 50), (float) (PY + 39));
            // pause button
            double bx = PX + PW - 40;
            double by = PY + 31;
            g.setColor(paused ? Theme.GOLD : Theme.alpha(Color.WHITE, 0.08f));
            g.fill(new Ellipse2D.Double(bx - 18, by - 18, 36, 36));
            g.setColor(Theme.alpha(Color.WHITE, 0.2f));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new Ellipse2D.Double(bx - 18, by - 18, 36, 36));
            Icons.draw(g, Icon.PAUSE, bx - 8, by - 8, 16, paused ? Theme.INK : Theme.CHALK);

            // the Board key button
            boolean open = t >= KEY + 0.1;
            double press = Math.sin(Math.PI * GuideArt.span(t, KEY, KEY + 0.3));
            RoundRectangle2D button = new RoundRectangle2D.Double(PX + 18, PY + 66, PW - 36, 36, 36, 36);
            g.setColor(Theme.alpha(Color.WHITE, (float) (0.07 + 0.12 * press + (open ? 0.05 : 0))));
            g.fill(button);
            g.setColor(Theme.alpha(Color.WHITE, open ? 0.45f : 0.2f));
            g.draw(button);
            g.setFont(Theme.ui(700, 13.5f));
            FontMetrics fm = g.getFontMetrics();
            double tw = fm.stringWidth("Board key") + 24;
            Icons.draw(g, Icon.QUESTION, PX + PW / 2 - tw / 2, PY + 76, 16, Theme.CHALK);
            g.setColor(Theme.CHALK);
            g.drawString("Board key", (float) (PX + PW / 2 - tw / 2 + 24), (float) (PY + 89));

            // until the key is opened, the panel shows the game log, as in a game
            double log = 1 - GuideArt.span(t, KEY, KEY + 0.25);
            if (log > 0) {
                Graphics2D gl = faded(g, log);
                gl.setFont(Theme.ui(700, 11.5f));
                gl.setColor(Theme.CHALK_FAINT);
                gl.drawString("GAME LOG", (float) (PX + 26), (float) (PY + 140));
                gl.setFont(Theme.ui(500, 13f));
                for (int i = 0; i < LOG.length; i++) {
                    double y = PY + 170 + i * 32;
                    gl.setColor(i % 2 == 0 ? RED : BLUE);
                    gl.fill(new Ellipse2D.Double(PX + 26, y - 9, 8, 8));
                    gl.setColor(Theme.alpha(Theme.CHALK_DIM, 1f - i * 0.16f));
                    gl.drawString(LOG[i], (float) (PX + 44), (float) y);
                }
                gl.dispose();
            }

            // the key itself opens under the button
            double shown = GuideArt.span(t, KEY + 0.1, KEY + 0.6);
            for (int i = 0; i < KEY_NAMES.length; i++) {
                double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(shown * 3 - i * 0.4));
                if (in <= 0) {
                    continue;
                }
                Graphics2D gr = faded(g, in);
                double x = PX + 26;
                double y = PY + 124 + i * 54 + (1 - in) * 10;
                Graphics2D gt = (Graphics2D) gr.create();
                gt.translate(x, y);
                gt.scale(40, 40);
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
                gt.dispose();
                gr.setFont(Theme.ui(700, 14f));
                gr.setColor(Theme.CHALK);
                gr.drawString(KEY_NAMES[i], (float) (x + 54), (float) (y + 25));
                gr.dispose();
            }
        }

        /** The Esc key under the board; it goes down when the game is paused. */
        private void paintEsc(Graphics2D g, double t, boolean paused) {
            double down = Math.sin(Math.PI * GuideArt.span(t, PAUSE - 0.15, PAUSE + 0.35)) * 4;
            double x = -206;
            double y = 186;
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(new RoundRectangle2D.Double(x, y + 6, 66, 42, 12, 12));
            g.setColor(new Color(0x24454C));
            g.fill(new RoundRectangle2D.Double(x, y + 5, 66, 42, 12, 12));
            g.setPaint(new GradientPaint(0, (float) y, new Color(0x3D6570), 0, (float) (y + 42), new Color(0x2B4D56)));
            g.fill(new RoundRectangle2D.Double(x, y + down, 66, 42, 12, 12));
            g.setColor(paused ? Theme.GOLD : Theme.alpha(Color.WHITE, 0.3f));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new RoundRectangle2D.Double(x + 0.7, y + down + 0.7, 64.6, 40.6, 12, 12));
            g.setFont(Theme.ui(700, 15f));
            g.setColor(Theme.CHALK);
            GuideArt.centered(g, "Esc", x + 33, y + down + 26.5);
            g.setFont(Theme.ui(600, 13f));
            g.setColor(Theme.CHALK_DIM);
            g.drawString(paused ? "paused, Esc again to go on" : "pauses the game", (float) (x + 80), (float) (y + 29));
        }
    }
}
