package View.screens;

import Model.PlayerColor;
import Model.QuestionLevel;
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
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** A piece lands on a yellow question square, the question is answered and the piece moves. */
final class GuideQuestionsScene extends GuideScene {
    private static final Color BLUE = Theme.player(PlayerColor.BLUE);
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

        paintMoved(g, t, piece, right);

        tray(g, HUD_X, HUD_Y, BLUE, 2, GuideArt.rolling(t, 0.3, 1.0), t, GuideArt.span(t, 0.1, 0.4));
        say(g, "BLUE ROLLS 2", BLUE, GuideArt.window(t, 0.2, 1.3, 0.2));
        say(g, "A YELLOW ? SQUARE", Theme.LEVEL_MEDIUM, GuideArt.window(t, 1.3, ASK + 0.2, 0.2));
        say(g, right ? "RIGHT: 2 SQUARES FORWARD" : "WRONG: 2 SQUARES BACK", verdict,
                GuideArt.window(t, CLOSE + 0.2, length(), 0.2));

        paintOpenCard(g, t, chosen, right);

        // the mouse goes to an answer and clicks it
        double[] target = answerBox(chosen);
        double come = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, 2.9, CLICK - 0.2));
        GuideSigns.pointer(g, Anim.lerp(230, target[0] + 96, come), Anim.lerp(120, target[1] + 22, come),
                GuideArt.span(t, CLICK, CLICK + 0.3) % 1, GuideArt.window(t, 2.7, CLOSE, 0.25));
    }

    /** How far the answer moved the piece, over the piece. */
    private void paintMoved(Graphics2D g, double t, double[] piece, boolean right) {
        double moved = GuideArt.window(t, MOVE, MOVE + 2.2, 0.3);
        if (moved <= 0) {
            return;
        }
        Point2D.Double at = plane.at(piece[0], piece[1]);
        Graphics2D gm = GuideText.faded(g, moved);
        Font font = Theme.display(900, 26f);
        gm.setFont(font);
        String text = (right ? "+" : GuideText.sign(font, '\u2212', "-")) + "2";
        double y = at.y - 96 - 14 * GuideArt.span(t, MOVE, MOVE + 2.2);
        gm.setColor(new Color(0, 0, 0, 120));
        GuideSigns.centered(gm, text, at.x + 1.5, y + 2.5);
        gm.setColor(right ? Theme.SUCCESS : Theme.DANGER);
        GuideSigns.centered(gm, text, at.x, y);
        gm.dispose();
    }

    /** The card with the question, while it grows, stands there and closes. */
    private void paintOpenCard(Graphics2D g, double t, int chosen, boolean right) {
        double open = Math.min(GuideArt.pop(t, ASK, 0.45), 1 - GuideArt.span(t, CLOSE, CLOSE + 0.35));
        if (open > 0.01) {
            Graphics2D gc = GuideText.faded(g, open * 1.4);
            gc.translate(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2 + (1 - Math.min(1, open)) * 30);
            gc.scale(0.82 + 0.18 * open, 0.82 + 0.18 * open);
            gc.translate(-(CARD_X + CARD_W / 2), -(CARD_Y + CARD_H / 2));
            paintCard(gc, t, chosen, right);
            gc.dispose();
        }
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
        g.setFont(Theme.drawn(700, 11f));
        g.setColor(Theme.INK);
        GuideSigns.centered(g, "MEDIUM QUESTION", CARD_X + 79, CARD_Y + 33);

        paintClock(g, t);

        g.setFont(Theme.drawn(700, 15.5f));
        g.setColor(Theme.CHALK);
        Words.draw(g, "How many pieces does each player have?", (float) (CARD_X + 18), (float) (CARD_Y + 72));

        for (int i = 0; i < ANSWERS.length; i++) {
            paintAnswer(g, t, i, chosen, right);
        }
    }

    /** The clock: 45 seconds, running until the answer is picked. */
    private static void paintClock(Graphics2D g, double t) {
        boolean answered = t >= CLICK + 0.15;
        double left = 45 - Math.max(0, Math.min(t, CLICK + 0.15) - ASK - 0.4) * 1.6;
        double cx = CARD_X + CARD_W - 38;
        double cy = CARD_Y + 34;
        g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.LINE_STRONG);
        g.draw(new Ellipse2D.Double(cx - 19, cy - 19, 38, 38));
        g.setColor(answered ? Theme.CHALK_FAINT : Theme.CHALK);
        g.draw(new Arc2D.Double(cx - 19, cy - 19, 38, 38, 90, 360 * left / 45, Arc2D.OPEN));
        g.setFont(Theme.drawnMono(600, 13f));
        GuideSigns.centered(g, String.valueOf((int) Math.ceil(left)), cx, cy + 4.5);
    }

    private static void paintAnswer(Graphics2D g, double t, int i, int chosen, boolean right) {
        double[] box = answerBox(i);
        RoundRectangle2D shape = new RoundRectangle2D.Double(box[0], box[1], 146, 38, 14, 14);
        boolean answered = t >= CLICK + 0.15;
        boolean picked = answered && i == chosen;
        Color mark = answered ? markOf(i, chosen, right) : null;
        boolean hover = !answered && i == chosen && t > CLICK - 0.5;
        g.setColor(mark != null && picked ? Theme.alpha(mark, 0.24f) : Theme.alpha(Color.WHITE, hover ? 0.13f : 0.06f));
        g.fill(shape);
        g.setColor(mark != null ? mark : Theme.alpha(Color.WHITE, hover ? 0.4f : 0.16f));
        g.setStroke(new BasicStroke(mark != null ? 1.8f : 1.2f));
        g.draw(shape);
        g.setColor(Theme.alpha(Color.WHITE, 0.1f));
        g.fill(new Ellipse2D.Double(box[0] + 8, box[1] + 8, 22, 22));
        g.setFont(Theme.drawn(700, 12f));
        g.setColor(Theme.CHALK_DIM);
        GuideSigns.centered(g, String.valueOf((char) ('A' + i)), box[0] + 19, box[1] + 23.5);
        g.setFont(Theme.drawn(600, 14f));
        g.setColor(Theme.CHALK);
        Words.draw(g, ANSWERS[i], (float) (box[0] + 40), (float) (box[1] + 24));
        if (mark != null) {
            paintSign(g, box, mark, picked && !right);
        }
    }

    /** A cross on the wrong answer that was picked, or a tick. */
    private static void paintSign(Graphics2D g, double[] box, Color mark, boolean cross) {
        if (cross) {
            g.setColor(mark);
            g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(box[0] + 120, box[1] + 13, box[0] + 132, box[1] + 25));
            g.draw(new Line2D.Double(box[0] + 132, box[1] + 13, box[0] + 120, box[1] + 25));
        } else {
            Icons.draw(g, Icon.CHECK, box[0] + 116, box[1] + 9, 20, mark);
        }
    }

    /** The color of an answer once one is picked, or null when it stays as it was. */
    private static Color markOf(int i, int chosen, boolean right) {
        if (i == chosen) {
            return right ? Theme.SUCCESS : Theme.DANGER;
        }
        return i == RIGHT ? Theme.SUCCESS : null;
    }
}
