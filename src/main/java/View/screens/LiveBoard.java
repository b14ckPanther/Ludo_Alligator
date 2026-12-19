package View.screens;

import Model.Board;
import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import Model.SquareType;
import Model.TurnPhase;
import View.ui.Anim;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The right half of the Home screen: a small Easy board seen from above at an
 * angle, like a real board lying on a table. Four computer players play a
 * real game on it with the same {@link Game} and {@link ComputerPlayer} as a
 * normal game, so the menu shows how the game is played.
 */
final class LiveBoard extends JComponent {
    /** How flat the board looks: 1 is straight from above. */
    private static final double TILT = 0.56;
    /** Turn of the board, in radians. */
    private static final double TURN = 0.62;

    /** Time between two actions of the demo game. */
    private static final int STEP_MS = 650;

    private final Random random = new Random();
    private final Board board = BoardFactory.create(Difficulty.EASY, new Random(7));
    private final int n = board.size();
    private final Timer player = new Timer(STEP_MS, e -> step());
    /** Redraws about 60 times a second while the screen is shown. */
    private final Timer frames = new Timer(16, e -> tick());
    private final Map<Piece, Hop> hops = new IdentityHashMap<>();
    private Game game;
    private ComputerPlayer brain;

    /** A piece on its way: it hops from point to point, one square at a time. */
    private record Hop(List<Point2D.Double> points, long start, int msPerHop, double height) {
        long end() {
            return start + (long) msPerHop * (points.size() - 1);
        }
    }

    // where the board is drawn, worked out in paintComponent
    private double cx;
    private double cy;
    private double unit;

    // the board floats: it turns a little towards the mouse and moves slowly up and down
    private double turn = TURN;
    private double tilt = TILT;
    private double lift;
    /** 0 when the screen opens, 1 when the board has arrived. */
    private double intro = 1;
    private long shownAt;
    /** The mouse inside this component, or null when it is not known. */
    private Point mouse;

    LiveBoard() {
        setOpaque(false);
        setPreferredSize(new Dimension(560, 520));
        newGame();
    }

    /** A new demo game with all four colors, every seat played by the computer brain. */
    private void newGame() {
        GameConfig.Builder setup = GameConfig.builder().difficulty(Difficulty.EASY);
        for (PlayerColor color : PlayerColor.values()) {
            setup.seat(color.displayName(), color);
        }
        game = new Game(setup.build(), board, random);
        brain = new ComputerPlayer(random);
        game.start();
    }

    /** Starts the demo game (when Home is shown). */
    void start() {
        player.start();
        shownAt = System.currentTimeMillis();
        if (Anim.reducedMotion()) {
            return;
        }
        frames.start();
        Anim.run(1100, Anim.Ease.OUT_CUBIC, t -> intro = t);
    }

    /** One frame: follows the mouse a little, lets the board float and redraws. */
    private void tick() {
        if (!Anim.reducedMotion()) {
            mouse = mouseHere();
            double wantTurn = TURN;
            double wantTilt = TILT;
            if (mouse != null && getWidth() > 0) {
                double mx = Math.max(-1.6, Math.min(1.6, (mouse.x - getWidth() / 2.0) / (getWidth() / 2.0)));
                double my = Math.max(-1.2, Math.min(1.2, (mouse.y - getHeight() / 2.0) / (getHeight() / 2.0)));
                wantTurn = TURN - mx * 0.09;
                wantTilt = TILT + my * 0.045;
            }
            turn += (wantTurn - turn) * 0.06;
            tilt += (wantTilt - tilt) * 0.06;
        }
        repaint();
    }

    private Point mouseHere() {
        if (GraphicsEnvironment.isHeadless() || !isShowing()) {
            return null;
        }
        try {
            PointerInfo info = MouseInfo.getPointerInfo();
            if (info == null) {
                return null;
            }
            Point p = info.getLocation();
            SwingUtilities.convertPointFromScreen(p, this);
            return p;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Stops it, so nothing runs while another screen is open. */
    void stop() {
        player.stop();
        frames.stop();
        hops.clear();
    }

    /** One action of the demo game: a roll or a move. Waits while a piece is still hopping. */
    private void step() {
        if (!hops.isEmpty()) {
            return;
        }
        switch (game.phase()) {
            case ROLL -> game.roll();
            case CHOOSE_MOVE -> {
                Map<Piece, Integer> before = positions();
                game.play(brain.chooseMove(game, game.legalMoves()));
                animate(before);
            }
            case GAME_OVER -> newGame();
            default -> { }
        }
        repaint();
    }

    private Map<Piece, Integer> positions() {
        Map<Piece, Integer> at = new IdentityHashMap<>();
        for (Player p : game.players()) {
            for (Piece piece : p.pieces()) {
                at.put(piece, piece.position());
            }
        }
        return at;
    }

    /** Starts a hop for every piece that changed place in the last move. */
    private void animate(Map<Piece, Integer> before) {
        long now = System.currentTimeMillis();
        before.forEach((piece, from) -> {
            int to = piece.position();
            if (to == from) {
                return;
            }
            List<Point2D.Double> path = new ArrayList<>();
            if (to == Piece.IN_CASTLE) {
                // captured: one high jump straight back to the castle
                path.add(routeSpot(piece, from));
                path.add(spot(piece));
                hops.put(piece, new Hop(path, now + 450, 520, unit * 2.2));
                return;
            }
            if (from == Piece.IN_CASTLE) {
                path.add(castleSpot(piece));
                path.add(routeSpot(piece, 0));
            } else {
                for (int i = from; i <= to; i++) {
                    path.add(routeSpot(piece, i));
                }
            }
            hops.put(piece, new Hop(path, now, 150, unit * 0.7));
        });
        frames.start();
    }

    /** Where a piece is drawn right now, and how high above the board. */
    private double[] drawnAt(Piece piece, long now) {
        Hop hop = hops.get(piece);
        if (hop == null || now >= hop.end()) {
            if (hop != null) {
                hops.remove(piece);
                if (hops.isEmpty() && Anim.reducedMotion()) {
                    frames.stop();
                }
            }
            Point2D.Double p = spot(piece);
            return new double[]{p.x, p.y, 0};
        }
        if (now < hop.start()) {
            Point2D.Double p = hop.points().get(0);
            return new double[]{p.x, p.y, 0};
        }
        double t = (now - hop.start()) / (double) hop.msPerHop();
        int i = Math.min((int) t, hop.points().size() - 2);
        double f = t - i;
        Point2D.Double a = hop.points().get(i);
        Point2D.Double b = hop.points().get(i + 1);
        return new double[]{a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, Math.sin(Math.PI * f) * hop.height()};
    }

    boolean isRunning() {
        return player.isRunning();
    }

    Game game() {
        return game;
    }

    /** A point on the board (in squares) on the screen. */
    Point2D.Double project(double x, double y) {
        double dx = x - n / 2.0;
        double dy = y - n / 2.0;
        double rx = dx * Math.cos(turn) - dy * Math.sin(turn);
        double ry = dx * Math.sin(turn) + dy * Math.cos(turn);
        return new Point2D.Double(cx + rx * unit, cy - lift + ry * unit * tilt);
    }

    /** The four corners of a board area, projected. */
    private Path2D.Double quad(double x, double y, double w, double h) {
        Path2D.Double p = new Path2D.Double();
        Point2D.Double a = project(x, y);
        Point2D.Double b = project(x + w, y);
        Point2D.Double c = project(x + w, y + h);
        Point2D.Double d = project(x, y + h);
        p.moveTo(a.x, a.y);
        p.lineTo(b.x, b.y);
        p.lineTo(c.x, c.y);
        p.lineTo(d.x, d.y);
        p.closePath();
        return p;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        // the board's diagonal must fit the width, its flattened diagonal the height
        double diagonal = n * Math.sqrt(2);
        unit = Math.min(getWidth() * 0.9 / diagonal, getHeight() * 0.74 / (diagonal * TILT));
        cx = getWidth() / 2.0;
        cy = getHeight() / 2.0;
        double baseTurn = turn;
        if (!Anim.reducedMotion()) {
            double t = (System.currentTimeMillis() - shownAt) / 1000.0;
            lift = unit * (0.22 + 0.16 * Math.sin(t * 1.1));
            // on opening the board swings in from the side and grows to its size
            turn = baseTurn - (1 - intro) * 1.1;
            unit *= 0.7 + 0.3 * intro;
            cy += (1 - intro) * unit * 3;
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,
                    (float) Anim.clamp01(intro * 1.6)));
        }

        paintSlab(g);
        paintCastles(g);
        for (Square sq : board.squares()) {
            paintSquare(g, sq);
        }
        paintCenter(g);
        paintPieces(g);
        turn = baseTurn;
        g.dispose();
    }

    /** The board's edge: the outline drawn a few times lower and darker, so it looks thick. */
    private void paintSlab(Graphics2D g) {
        double depth = unit * 0.9;
        Path2D.Double top = quad(0, 0, n, n);
        // a soft shadow on the table: it stays down while the board floats, and gets lighter as the board rises
        Point2D.Double mid = project(n / 2.0, n / 2.0);
        double ground = mid.y + lift + depth * 2.4;
        for (int k = 0; k < 4; k++) {
            double grow = 1.0 + k * 0.035 + lift / (unit * 14);
            AffineTransform at = AffineTransform.getTranslateInstance(mid.x + unit * 0.4, ground);
            at.scale(grow, grow);
            at.translate(-mid.x, -mid.y);
            g.setColor(new Color(0, 0, 0, (int) Math.max(8, 30 - lift / unit * 22)));
            g.fill(top.createTransformedShape(at));
        }
        for (int k = 8; k >= 1; k--) {
            g.setColor(Theme.mix(Theme.SLAB_EDGE, Theme.INK, 0.15f + k * 0.04f));
            g.fill(top.createTransformedShape(AffineTransform.getTranslateInstance(0, depth * k / 8.0)));
        }
        g.setColor(Theme.SLAB);
        g.fill(top);
    }

    private void paintCastles(Graphics2D g) {
        for (PlayerColor color : PlayerColor.values()) {
            Point2D.Double a = rot(0, 0, color.quadrant());
            Point2D.Double b = rot(6, 6, color.quadrant());
            double x = Math.min(a.x, b.x);
            double y = Math.min(a.y, b.y);
            g.setColor(Theme.player(color));
            g.fill(quad(x + 0.1, y + 0.1, 5.8, 5.8));
            g.setColor(Theme.TILE);
            g.fill(quad(x + 0.9, y + 0.9, 4.2, 4.2));
        }
    }

    private void paintSquare(Graphics2D g, Square sq) {
        Color fill = switch (sq.type()) {
            case START, HOME -> Theme.playerLight(sq.owner());
            case SAFE -> Theme.mix(Theme.GOLD, Theme.TILE, 0.55f);
            default -> Theme.TILE;
        };
        if (sq.type() == SquareType.FINISH) {
            return; // the center triangles cover the finish
        }
        Path2D.Double tile = quad(sq.col() + 0.06, sq.row() + 0.06, 0.88, 0.88);
        g.setColor(fill);
        g.fill(tile);
        g.setColor(Theme.TILE_LINE);
        g.draw(tile);
    }

    /** The four colored triangles in the middle, where the pieces finish. */
    private void paintCenter(Graphics2D g) {
        Point2D.Double mid = project(n / 2.0, n / 2.0);
        for (PlayerColor color : PlayerColor.values()) {
            Point2D.Double a = rot(6, 6, color.quadrant());
            Point2D.Double b = rot(6, 9, color.quadrant());
            Point2D.Double pa = project(a.x, a.y);
            Point2D.Double pb = project(b.x, b.y);
            Path2D.Double tri = new Path2D.Double();
            tri.moveTo(pa.x, pa.y);
            tri.lineTo(pb.x, pb.y);
            tri.lineTo(mid.x, mid.y);
            tri.closePath();
            g.setColor(Theme.player(color));
            g.fill(tri);
        }
    }

    /** Where a piece stands, in squares: in its castle, on its route or in the middle. */
    Point2D.Double spot(Piece piece) {
        return piece.inCastle() ? castleSpot(piece) : routeSpot(piece, piece.position());
    }

    private Point2D.Double castleSpot(Piece piece) {
        double[][] slots = {{1.9, 1.9}, {4.1, 1.9}, {1.9, 4.1}, {4.1, 4.1}};
        double[] s = slots[piece.number()];
        return rot(s[0], s[1], piece.color().quadrant());
    }

    /** A square of the piece's route; the finish is a spot inside its color's triangle. */
    private Point2D.Double routeSpot(Piece piece, int index) {
        if (index >= board.finishIndex()) {
            return rot(6.9, 7.5, piece.color().quadrant());
        }
        Square sq = board.route(piece.color()).get(index);
        return new Point2D.Double(sq.col() + 0.5, sq.row() + 0.5);
    }

    /** The pieces as small standing pawns, the ones further back drawn first. */
    private void paintPieces(Graphics2D g) {
        long now = System.currentTimeMillis();
        Map<Piece, double[]> drawn = new IdentityHashMap<>();
        List<Piece> all = new ArrayList<>();
        for (Player p : game.players()) {
            for (Piece piece : p.pieces()) {
                all.add(piece);
                drawn.put(piece, drawnAt(piece, now));
            }
        }
        all.sort(Comparator.comparingDouble(p -> project(drawn.get(p)[0], drawn.get(p)[1]).y));
        for (Piece piece : all) {
            double[] d = drawn.get(piece);
            Point2D.Double at = project(d[0], d[1]);
            paintPawn(g, at.x, at.y, d[2], piece.color());
        }
    }

    /** A pawn standing on (x, y), lifted by height pixels; its shadow stays on the board. */
    private void paintPawn(Graphics2D g, double x, double y, double height, PlayerColor color) {
        double r = unit * 0.36;
        double shadow = Math.max(0.4, 1 - height / (unit * 3));
        g.setColor(new Color(0, 0, 0, (int) (80 * shadow)));
        g.fill(new Ellipse2D.Double(x - r * shadow, y - r * 0.45 * shadow, r * 2 * shadow, r * 0.9 * shadow));
        double top = y - height;
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);
        g.setColor(deep);
        g.fill(new Ellipse2D.Double(x - r, top - r * 0.55, r * 2, r * 0.9));
        Path2D.Double body = new Path2D.Double();
        body.moveTo(x - r * 0.95, top - r * 0.1);
        body.curveTo(x - r * 0.5, top - r * 1.2, x - r * 0.35, top - r * 1.6, x, top - r * 1.75);
        body.curveTo(x + r * 0.35, top - r * 1.6, x + r * 0.5, top - r * 1.2, x + r * 0.95, top - r * 0.1);
        body.closePath();
        g.setColor(base);
        g.fill(body);
        double head = r * 0.62;
        g.fill(new Ellipse2D.Double(x - head, top - r * 2.35, head * 2, head * 2));
        g.setColor(new Color(255, 255, 255, 120));
        g.fill(new Ellipse2D.Double(x - head * 0.45, top - r * 2.2, head * 0.6, head * 0.45));
    }

    /** Turns a point 90 degrees clockwise around the board center, once per turn (as on the game screen). */
    Point2D.Double rot(double x, double y, int turns) {
        for (int i = 0; i < turns; i++) {
            double nx = n - y;
            double ny = x;
            x = nx;
            y = ny;
        }
        return new Point2D.Double(x, y);
    }
}
