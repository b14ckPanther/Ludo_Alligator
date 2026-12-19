package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import Model.QuestionLevel;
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
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Random;

/**
 * The scenes of the chapters about Medium and Hard: the three levels with
 * their dice, and a question.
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
                    GuideArt.light(g, planes[i], levels[i].gridSize(), levels[i].gridSize(), colorOf(levels[i]), on);
                    Graphics2D gb = faded(g, on);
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
            GuideArt.light(g, plane, COLS, 2, Theme.LEVEL_MEDIUM, 1);
            still(g, "board", pixels, this::paintBoard);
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
}
