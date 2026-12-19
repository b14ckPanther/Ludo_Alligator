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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The scenes of the first chapters, which are played on the board: the way
 * round it and a turn.
 */
final class GuideBoardScenes {
    private static final Color RED = Theme.player(PlayerColor.RED);
    private static final Color GREEN = Theme.player(PlayerColor.GREEN);
    private static final Color YELLOW = Theme.player(PlayerColor.YELLOW);
    private static final Color BLUE = Theme.player(PlayerColor.BLUE);

    private GuideBoardScenes() { }

    private static double[] middleOf(Square square) {
        return new double[]{square.col() + 0.5, square.row() + 0.5};
    }

    // ------------------------------------------------------------- the goal

    /** A red piece leaves its castle, goes all the way round the classic board and into the middle. */
    static final class Goal extends GuideScene {
        private static final double OUT = 0.5;
        private static final double ROUND = 1.5;
        private static final double HOME = 7.6;

        private final Board board = BoardFactory.create(Difficulty.EASY, new Random(7));
        private final int n = board.size();
        private final Plane plane = new Plane(0, 18, Plane.fit(n + 0.7, n + 0.7, 600, 396), n, n);
        private final double[][] way;
        private final List<Pawn> waiting = new ArrayList<>();

        Goal() {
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
            GuideArt.light(g, plane, n, n, Theme.GOLD, 1);
            still(g, "board", pixels, this::paintBoard);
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
                for (int i = 2; i < hops && i <= u; i++) {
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
            GuideArt.burst(g, mid.x, mid.y - 12, 86, Theme.GOLD, GuideArt.span(t, HOME, HOME + 1.0));
            double cup = GuideArt.pop(t, HOME + 0.25, 0.55);
            if (cup > 0) {
                Graphics2D gc = (Graphics2D) g.create();
                gc.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(cup * 1.5)));
                double bob = Math.sin((t - HOME) * 2.4) * 3;
                Piece3D.draw(gc, Piece3D.trophy((int) Math.round(26 * pixels)), mid.x, mid.y - 6 - 24 * cup + bob,
                        26 * cup);
                gc.dispose();
            }
            GuideArt.chip(g, 0, -222, "RED: 3 OF 4 PIECES HOME", RED, 1 - GuideArt.span(t, HOME - 0.1, HOME + 0.1));
            GuideArt.chip(g, 0, -222, "ALL FOUR HOME, RED WINS", Theme.GOLD, GuideArt.span(t, HOME + 0.15, HOME + 0.5));
        }
    }

    // ------------------------------------------------------------ your turn

    /** A six brings a red piece out and gives another roll; then the player picks the piece and it moves. */
    static final class Turn extends GuideScene {
        private static final int SHOWN = 9;
        private static final double SIX = 1.1;
        private static final double OUT = 1.5;
        private static final double AGAIN = 2.9;
        private static final double FOUR = 3.7;
        private static final double CLICK = 5.1;
        private static final double MOVE = 5.4;
        private static final double DONE = 6.8;

        private final Board board = BoardFactory.create(Difficulty.EASY, new Random(7));
        private final Plane plane = new Plane(0, 16, Plane.fit(SHOWN + 0.7, SHOWN + 0.7, 580, 404), SHOWN, SHOWN);
        private final double[][] out = new double[2][];
        private final double[][] walk = new double[5][];

        Turn() {
            List<Square> route = board.route(PlayerColor.RED);
            out[0] = GuideArt.castleSlot(0, 0, 6, 2);
            out[1] = middleOf(route.get(0));
            for (int i = 0; i < walk.length; i++) {
                walk[i] = middleOf(route.get(i));
            }
        }

        @Override
        double length() {
            return 10.5;
        }

        @Override
        double poster() {
            return 4.8;
        }

        @Override
        int step(double t, int round) {
            return t < OUT - 0.1 ? 0 : t < FOUR + 0.1 || t >= DONE + 0.5 ? 2 : 1;
        }

        private void paintBoard(Graphics2D g) {
            GuideArt.slab(g, plane, -0.35, -0.35, SHOWN + 0.7, SHOWN + 0.7, 1.1);
            Graphics2D gp = plane.on(g);
            GuideArt.castle(gp, PlayerColor.RED, 0, 0, 6);
            squares(gp, board, SHOWN, SHOWN);
            middle(gp, board.size());
            gp.dispose();
        }

        @Override
        void paint(Graphics2D g, double t, int round, double pixels) {
            GuideArt.light(g, plane, SHOWN, SHOWN, RED, 1);
            still(g, "board", pixels, this::paintBoard);
            boolean picking = t >= FOUR + 0.2 && t < MOVE;
            Graphics2D gp = plane.on(g);
            if (picking) {
                // the piece that can move glows; dots show its way and a dashed ring where it lands
                double beat = 0.5 + 0.5 * Math.sin(t * 6);
                GuideArt.squareRing(gp, walk[0][0] - 0.5, walk[0][1] - 0.5, RED, 0.03 + 0.05 * beat, 0.9, false);
                double shown = GuideArt.span(t, FOUR + 0.7, FOUR + 1.3);
                for (int i = 1; i < walk.length - 1; i++) {
                    gp.setColor(Theme.alpha(RED, (float) (0.85 * Anim.clamp01(shown * 3 - (i - 1)))));
                    gp.fill(new Ellipse2D.Double(walk[i][0] - 0.11, walk[i][1] - 0.11, 0.22, 0.22));
                }
                GuideArt.squareRing(gp, walk[4][0] - 0.5, walk[4][1] - 0.5, RED, 0, GuideArt.span(shown, 0.8, 1), true);
            }
            double wave = GuideArt.span(t, DONE, DONE + 0.7);
            GuideArt.squareRing(gp, walk[4][0] - 0.5, walk[4][1] - 0.5, RED, 0.25 * wave, wave > 0 ? 1 - wave : 0, false);
            gp.dispose();

            List<Pawn> all = new ArrayList<>();
            for (int i : new int[]{0, 1, 3}) {
                double[] slot = GuideArt.castleSlot(0, 0, 6, i);
                all.add(new Pawn(RED, slot[0], slot[1]));
            }
            double[] hero = t < MOVE ? GuideArt.hop(out, GuideArt.span(t, OUT, OUT + 0.7) + Math.max(0, t - OUT - 0.7), 1.3)
                    : GuideArt.hop(walk, (t - MOVE) / 0.35, 0.55);
            if (picking) {
                hero[2] += 0.1 * Math.abs(Math.sin(t * 4.4));
            }
            all.add(Pawn.hopping(RED, hero, 1));
            pawns(g, plane, all, pixels);

            // the die: a six, then a four
            boolean second = t >= AGAIN;
            double rolling = second ? GuideArt.rolling(t, AGAIN, FOUR) : GuideArt.rolling(t, 0.3, SIX);
            tray(g, HUD_X, HUD_Y, RED, second ? 4 : 6, rolling, t, GuideArt.span(t, 0.1, 0.4));

            say(g, "RED ROLLS", RED, GuideArt.window(t, 0.2, SIX, 0.2));
            say(g, "A SIX: OUT OF THE CASTLE", RED, GuideArt.window(t, SIX, AGAIN - 0.5, 0.2));
            say(g, "AND ROLL AGAIN", Theme.GOLD, GuideArt.window(t, AGAIN - 0.5, FOUR, 0.2));
            say(g, "PICK A PIECE THAT GLOWS", RED, GuideArt.window(t, FOUR, MOVE, 0.2));
            say(g, "FOUR SQUARES FORWARD", RED, GuideArt.window(t, MOVE, DONE + 1.0, 0.2));

            // the mouse comes and clicks the piece
            Point2D.Double piece = plane.at(walk[0][0], walk[0][1]);
            double come = Anim.Ease.IN_OUT_CUBIC.apply(GuideArt.span(t, FOUR + 0.3, CLICK - 0.15));
            GuideArt.pointer(g, Anim.lerp(150, piece.x + 6, come), Anim.lerp(170, piece.y - 26, come),
                    GuideArt.span(t, CLICK, CLICK + 0.3) % 1, GuideArt.window(t, FOUR + 0.3, MOVE + 0.5, 0.25));

            paintThreeSixes(g, GuideArt.window(t, DONE + 0.6, length() - 0.3, 0.3));
        }

        /** Three small sixes, the third one crossed out. */
        private void paintThreeSixes(Graphics2D g0, double shown) {
            if (shown <= 0.01) {
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) shown));
            double x = 112;
            double y = 148 + (1 - shown) * 8;
            GuideArt.plate(g, x, y, 212, 84, 22);
            for (int i = 0; i < 3; i++) {
                GuideArt.die(g, x + 62 + i * 44, y + 30, 30, 6, 0, 0);
            }
            g.setColor(Theme.DANGER);
            g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x + 132, y + 12, x + 168, y + 48));
            g.draw(new Line2D.Double(x + 168, y + 12, x + 132, y + 48));
            g.setFont(Theme.ui(700, 11.5f));
            g.setColor(Theme.CHALK);
            GuideArt.centered(g, "THIRD SIX IN A ROW: CANCELLED", x + 106, y + 70);
            g.dispose();
        }
    }
}
