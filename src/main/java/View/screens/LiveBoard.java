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
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
    private Game game;
    private ComputerPlayer brain;

    // where the board is drawn, worked out in paintComponent
    private double cx;
    private double cy;
    private double unit;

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
    }

    /** Stops it, so nothing runs while another screen is open. */
    void stop() {
        player.stop();
    }

    /** One action of the demo game: a roll or a move. */
    private void step() {
        switch (game.phase()) {
            case ROLL -> game.roll();
            case CHOOSE_MOVE -> game.play(brain.chooseMove(game, game.legalMoves()));
            case GAME_OVER -> newGame();
            default -> { }
        }
        repaint();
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
        double rx = dx * Math.cos(TURN) - dy * Math.sin(TURN);
        double ry = dx * Math.sin(TURN) + dy * Math.cos(TURN);
        return new Point2D.Double(cx + rx * unit, cy + ry * unit * TILT);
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
        unit = Math.min(getWidth() * 0.9 / diagonal, getHeight() * 0.8 / (diagonal * TILT));
        cx = getWidth() / 2.0;
        cy = getHeight() / 2.0;

        paintSlab(g);
        paintCastles(g);
        for (Square sq : board.squares()) {
            paintSquare(g, sq);
        }
        paintCenter(g);
        paintPieces(g);
        g.dispose();
    }

    /** The board's edge: the outline drawn a few times lower and darker, so it looks thick. */
    private void paintSlab(Graphics2D g) {
        double depth = unit * 0.9;
        Path2D.Double top = quad(0, 0, n, n);
        // a soft shadow on the table
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(top.createTransformedShape(java.awt.geom.AffineTransform.getTranslateInstance(unit * 0.4, depth * 2.2)));
        for (int k = 8; k >= 1; k--) {
            g.setColor(Theme.mix(Theme.SLAB_EDGE, Theme.INK, 0.15f + k * 0.04f));
            g.fill(top.createTransformedShape(java.awt.geom.AffineTransform.getTranslateInstance(0, depth * k / 8.0)));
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
        if (piece.inCastle()) {
            double[][] slots = {{1.9, 1.9}, {4.1, 1.9}, {1.9, 4.1}, {4.1, 4.1}};
            double[] s = slots[piece.number()];
            return rot(s[0], s[1], piece.color().quadrant());
        }
        if (piece.position() >= board.finishIndex()) {
            Point2D.Double f = rot(6.9, 7.5, piece.color().quadrant());
            return new Point2D.Double(f.x, f.y);
        }
        Square sq = board.route(piece.color()).get(piece.position());
        return new Point2D.Double(sq.col() + 0.5, sq.row() + 0.5);
    }

    /** The pieces as small standing pawns, the ones further back drawn first. */
    private void paintPieces(Graphics2D g) {
        List<Piece> all = new ArrayList<>();
        for (Player p : game.players()) {
            all.addAll(p.pieces());
        }
        all.sort(Comparator.comparingDouble(p -> project(spot(p).x, spot(p).y).y));
        for (Piece piece : all) {
            Point2D.Double at = project(spot(piece).x, spot(piece).y);
            paintPawn(g, at.x, at.y, 0, piece.color());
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
