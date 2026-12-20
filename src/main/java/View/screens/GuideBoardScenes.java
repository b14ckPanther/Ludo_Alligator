package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Square;
import View.game.Piece3D;
import View.screens.GuideArt.Mark;
import View.screens.GuideArt.Plane;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The scenes of the first four chapters, which are played on the board: the
 * way round it, a turn, a capture and a Double Block.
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
            // the light under the board is part of the still picture
            still(g, "board", pixels, gi -> {
                GuideArt.light(gi, plane, SHOWN, SHOWN, RED, 1);
                paintBoard(gi);
            });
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

    // -------------------------------------------------------------- capture

    /** Blue lands on a yellow piece and sends it back to its castle; on the star nobody is captured. */
    static final class Capture extends GuideScene {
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
            pawns(g, plane, all, pixels);

            Point2D.Double hit = plane.at(3.5, ROW + 0.5);
            GuideArt.burst(g, hit.x, hit.y - 20, 62, Color.WHITE, GuideArt.span(t, HIT, HIT + 0.7));

            // a shield over the piece on the star
            double shield = GuideArt.pop(t, SHARE + 0.1, 0.45);
            if (shield > 0) {
                Point2D.Double star = plane.at(6.5, ROW + 0.5);
                double y = star.y - 78 + Math.sin(t * 2.2) * 3;
                Graphics2D gs = (Graphics2D) g.create();
                gs.translate(star.x, y);
                gs.scale(shield, shield);
                GuideArt.plate(gs, -22, -22, 44, 44, 44);
                gs.setColor(Theme.alpha(Theme.GOLD, 0.9f));
                gs.setStroke(new BasicStroke(2f));
                gs.draw(new Ellipse2D.Double(-21, -21, 42, 42));
                Icons.draw(gs, Icon.SHIELD, -12, -12, 24, Theme.GOLD);
                gs.dispose();
            }

            boolean second = t >= SECOND;
            tray(g, HUD_X, HUD_Y, BLUE, 3, second ? GuideArt.rolling(t, SECOND, SECOND + 0.7) : GuideArt.rolling(t, 0.3, 1.0),
                    t, GuideArt.span(t, 0.1, 0.4));

            say(g, "BLUE ROLLS 3", BLUE, GuideArt.window(t, 0.2, HIT, 0.2));
            say(g, "CAPTURED: BACK TO THE CASTLE", YELLOW, GuideArt.window(t, HIT, SECOND, 0.2));
            say(g, "BLUE ROLLS 3 AGAIN", BLUE, GuideArt.window(t, SECOND, SHARE, 0.2));
            say(g, "SAFE ON A STAR: BOTH STAY", Theme.GOLD, GuideArt.window(t, SHARE, length(), 0.2));

            paintSafeSquares(g, 0.6 + 0.4 * GuideArt.span(t, SHARE + 1.4, SHARE + 1.9));
        }

        /** The three kinds of safe squares in one row under the board. */
        private void paintSafeSquares(Graphics2D g0, double shown) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) shown));
            g.setFont(Theme.ui(700, 11.5f));
            String[] names = {"START", "STAR", "HOME COLUMN"};
            double[] widths = new double[3];
            double total = g.getFontMetrics().stringWidth("SAFE:") + 14;
            for (int i = 0; i < 3; i++) {
                widths[i] = 34 + g.getFontMetrics().stringWidth(names[i]) + 18;
                total += widths[i];
            }
            double x = -total / 2;
            double y = 205;
            GuideArt.plate(g, x - 16, y, total + 22, 34, 34);
            g.setColor(Theme.CHALK_DIM);
            g.drawString("SAFE:", (float) x, (float) (y + 21.5));
            x += g.getFontMetrics().stringWidth("SAFE:") + 14;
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
                g.drawString(names[i], (float) (x + 30), (float) (y + 21.5));
                x += widths[i];
            }
            g.dispose();
        }
    }

    // ---------------------------------------------------------- double block

    /** Two green pieces make a Double Block; red rolls a five but has to stop right before it. */
    static final class Block extends GuideScene {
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

            List<Pawn> all = new ArrayList<>();
            double room = GuideArt.span(t, BUILT - 0.35, BUILT);
            all.add(new Pawn(GREEN, 5.5 - 0.2 * room, ROWS - 0.5 - 0.12 * room, 0, 1 - 0.28 * room, 0));
            double[] second = GuideArt.hop(new double[][]{lane(3), lane(4), {5.7, ROWS - 0.38}}, (t - 1.1) / 0.35, 0.55);
            all.add(Pawn.hopping(GREEN, second, 1 - 0.28 * room));
            double[] red = GuideArt.hop(new double[][]{lane(0), lane(1), lane(2), lane(3), lane(4)}, (t - MOVE) / 0.35, 0.55);
            red[0] += 0.24 * bump;
            all.add(Pawn.hopping(RED, red, 1));
            pawns(g, plane, all, pixels);

            // a lock over the block
            double lock = GuideArt.pop(t, BUILT + 0.3, 0.45);
            if (lock > 0) {
                Point2D.Double block = plane.at(5.5, ROWS - 0.5);
                Graphics2D gl = (Graphics2D) g.create();
                gl.translate(block.x, block.y - 92 + Math.sin(t * 2.2) * 3);
                gl.scale(lock, lock);
                GuideArt.plate(gl, -22, -22, 44, 44, 44);
                gl.setColor(Theme.alpha(GREEN, 0.95f));
                gl.setStroke(new BasicStroke(2f));
                gl.draw(new Ellipse2D.Double(-21, -21, 42, 42));
                Icons.draw(gl, Icon.LOCK, -11, -12, 22, Theme.mix(GREEN, Color.WHITE, 0.45f));
                gl.dispose();
            }

            boolean redTurn = t >= RED_ROLLS;
            tray(g, 0, -168, redTurn ? RED : GREEN, redTurn ? 5 : 2,
                    redTurn ? GuideArt.rolling(t, RED_ROLLS, RED_ROLLS + 0.7) : GuideArt.rolling(t, 0.3, 1.0), t,
                    GuideArt.span(t, 0.1, 0.4));

            GuideArt.chip(g, 0, -106, "GREEN ROLLS 2", GREEN, GuideArt.window(t, 0.2, BUILT, 0.2));
            GuideArt.chip(g, 0, -106, "TWO ON ONE SQUARE: A DOUBLE BLOCK", GREEN, GuideArt.window(t, BUILT, RED_ROLLS, 0.2));
            GuideArt.chip(g, 0, -106, "RED ROLLS 5, BUT THE BLOCK IS THERE", RED, GuideArt.window(t, RED_ROLLS, STOP, 0.2));
            GuideArt.chip(g, 0, -106, "RED STOPS RIGHT BEFORE THE BLOCK", RED, GuideArt.window(t, STOP, length(), 0.2));
        }
    }
}
