package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Square;
import View.game.Piece3D;
import View.screens.GuideArt.Plane;
import View.ui.Anim;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A red piece leaves its castle, goes all the way round the classic board and into the middle. */
final class GuideGoalScene extends GuideScene {
    private static final Color RED = Theme.player(PlayerColor.RED);
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final Color YELLOW = Theme.player(PlayerColor.YELLOW);
    private static final Color BLUE = Theme.player(PlayerColor.BLUE);
    private static final double OUT = 0.5;
    private static final double ROUND = 1.5;
    private static final double HOME = 7.6;

    private final Board board = BoardFactory.create(Difficulty.EASY, new Random(7));
    private final int n = board.size();
    private final Plane plane = new Plane(0, 18, Plane.fit(n + 0.7, n + 0.7, 600, 396), n, n);
    private final double[][] way;
    private final List<Pawn> waiting = new ArrayList<>();

    GuideGoalScene() {
        List<Square> route = board.route(PlayerColor.RED);
        int finish = board.finishIndex();
        way = new double[finish + 2][];
        way[0] = slot(PlayerColor.RED, 2);
        for (int i = 0; i < finish; i++) {
            way[i + 1] = middleOf(route.get(i));
        }
        way[finish + 1] = new double[]{n / 2.0 - 0.5, n / 2.0};

        // the others are still far from home
        for (int i = 0; i < 4; i++) {
            waiting.add(at(GREEN, slot(PlayerColor.GREEN, i), 1));
        }
        for (int i : new int[]{0, 1, 3}) {
            waiting.add(at(YELLOW, slot(PlayerColor.YELLOW, i), 1));
            waiting.add(at(BLUE, slot(PlayerColor.BLUE, i), 1));
        }
        waiting.add(at(YELLOW, middleOf(board.route(PlayerColor.YELLOW).get(9)), 1));
        waiting.add(at(BLUE, middleOf(board.route(PlayerColor.BLUE).get(21)), 1));
        // three red pieces are home already
        double mid = n / 2.0;
        waiting.add(at(RED, new double[]{mid - 1.0, mid - 0.55}, 0.55));
        waiting.add(at(RED, new double[]{mid - 1.0, mid + 0.55}, 0.55));
        waiting.add(at(RED, new double[]{mid - 1.05, mid}, 0.55));
    }

    private static Pawn at(Color color, double[] place, double size) {
        return new Pawn(color, place[0], place[1], 0, size, 0);
    }

    private double[] slot(PlayerColor color, int slot) {
        double[] corner = castleCorner(color, n);
        return GuideArt.castleSlot(corner[0], corner[1], 6, slot);
    }

    @Override
    double length() {
        return 11.5;
    }

    @Override
    double poster() {
        return 9;
    }

    @Override
    int step(double t, int round) {
        return t < ROUND ? 0 : t < HOME - 1.2 ? 1 : 2;
    }

    private void paintBoard(Graphics2D g) {
        GuideArt.slab(g, plane, -0.35, -0.35, n + 0.7, n + 0.7, 1.1);
        Graphics2D gp = plane.on(g);
        for (PlayerColor color : PlayerColor.values()) {
            double[] corner = castleCorner(color, n);
            GuideArt.castle(gp, color, corner[0], corner[1], 6);
        }
        squares(gp, board, n, n);
        middle(gp, n);
        gp.dispose();
    }

    @Override
    void paint(Graphics2D g, double t, int round, double pixels) {
        // the light under the board is part of the still picture
        still(g, "board", pixels, gi -> {
            GuideArt.light(gi, plane, n, n, Theme.GOLD, 1);
            paintBoard(gi);
        });
        int hops = way.length - 1;
        double go = GuideArt.span(t, ROUND, HOME);
        double u = t < ROUND ? GuideArt.span(t, OUT, OUT + 0.8)
                : t < HOME ? 1 + (go * 0.7 + go * go * (3 - 2 * go) * 0.3) * (hops - 1)
                : hops + (t - HOME);

        // the way it has gone stays on the board as a line
        double[] hero = GuideArt.hop(way, u, u < 1 ? 1.3 : 0.32);
        if (u > 1) {
            Path2D.Double line = new Path2D.Double();
            line.moveTo(way[1][0], way[1][1]);
            int reached = Math.min(hops - 1, (int) u);
            for (int i = 2; i <= reached; i++) {
                line.lineTo(way[i][0], way[i][1]);
            }
            if (u < hops) {
                line.lineTo(hero[0], hero[1]);
            } else {
                line.lineTo(way[hops][0], way[hops][1]);
            }
            Graphics2D gp = plane.on(g);
            gp.setColor(Theme.alpha(Color.WHITE, 0.55f));
            gp.setStroke(new BasicStroke(0.34f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            gp.draw(line);
            gp.setColor(Theme.alpha(RED, 0.9f));
            gp.setStroke(new BasicStroke(0.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            gp.draw(line);
            gp.dispose();
        }

        List<Pawn> all = new ArrayList<>(waiting);
        all.add(Pawn.hopping(RED, hero, Anim.lerp(1, 0.55, GuideArt.span(u, hops - 1, hops))));
        pawns(g, plane, all, pixels);

        // home: sparks, and the cup for the winner
        Point2D.Double mid = plane.at(n / 2.0, n / 2.0);
        GuideSigns.burst(g, mid.x, mid.y - 12, 86, Theme.GOLD, GuideArt.span(t, HOME, HOME + 1.0));
        double cup = GuideArt.pop(t, HOME + 0.25, 0.55);
        if (cup > 0) {
            Graphics2D gc = (Graphics2D) g.create();
            gc.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(cup * 1.5)));
            double bob = Math.sin((t - HOME) * 2.4) * 3;
            Piece3D.draw(gc, Piece3D.trophy((int) Math.round(26 * pixels)), mid.x, mid.y - 6 - 24 * cup + bob,
                    26 * cup);
            gc.dispose();
        }
        GuideSigns.chip(g, 0, -222, "RED: 3 OF 4 PIECES HOME", RED, 1 - GuideArt.span(t, HOME - 0.1, HOME + 0.1));
        GuideSigns.chip(g, 0, -222, "ALL FOUR HOME, RED WINS", Theme.GOLD, GuideArt.span(t, HOME + 0.15, HOME + 0.5));
    }
}
