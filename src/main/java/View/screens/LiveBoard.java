package View.screens;

import View.ui.Quality;
import View.ui.StillFrame;
import Model.Board;
import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import Model.TurnPhase;
import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Render3D;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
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
    /** Redraws on the frame clock while the screen is shown, in the same frame as the room behind. */
    private final FrameClock frames = new FrameClock(this::tick);
    private final Map<Piece, Hop> hops = new IdentityHashMap<>();
    private Game game;
    private ComputerPlayer brain;

    /** How long the die tumbles before it lies still. */
    private static final int DIE_MS = 600;
    /** Half the side of the die, in squares. */
    private static final double DIE_HALF = 0.5;
    /** How far the camera is from the middle of the board, in squares. Nearer things look bigger. */
    private static final double CAMERA = 54;
    /** Thickness of the board, in squares. */
    private static final double THICK = 0.8;
    /** Radius of a pawn's foot, in squares. */
    private static final double PAWN = 0.47;
    /** Width of the picture that all soft lights and shadows are made from. */
    private static final int GLOW = 96;
    private static final Map<Integer, BufferedImage> GLOWS = new HashMap<>();
    /** The dots of each die face, on a 3 by 3 grid (-1, 0, 1). */
    private static final int[][][] DOTS = {
        {{0, 0}},
        {{-1, -1}, {1, 1}},
        {{-1, -1}, {0, 0}, {1, 1}},
        {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}},
        {{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}},
        {{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}},
    };
    /**
     * The die of the last roll. It is thrown from outside the board into the
     * castle of the player who rolled, and tumbles until the rolled number is on top.
     */
    private record Die(int value, PlayerColor color, long start, Point2D.Double from, Point2D.Double to,
                       double spinA, double spinB, double yaw) { }

    private Die die;
    /** The numbers on the six sides of the die: top, bottom and the four around. */
    private final int[] dieNumbers = {1, 6, 2, 5, 3, 4};

    /** A small bright bit that flies up after a capture or when a piece gets home, and falls back. */
    private static final class Spark {
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        long born;
        int life;
        Color color;
        double size;
    }

    /** A ring on the board that grows and fades. */
    private record Ring(double x, double y, long start, int ms, Color color, double reach) { }

    /** Something that happens a bit later, when a piece lands. */
    private record Later(long at, Runnable what) { }

    private static final int MAX_SPARKS = 140;
    private final List<Spark> sparks = new ArrayList<>();
    private final List<Ring> rings = new ArrayList<>();
    private final List<Later> later = new ArrayList<>();
    /** A short shake of the picture after a capture: 1 is strongest, it dies out by itself. */
    private double shake;
    private long lastTick;

    /** A picture of a 3D shape, made once, with the point of it that stands on the board. */
    private record Sprite(BufferedImage image, double footX, double footY, double pixelsPerSquare) { }

    private final Map<PlayerColor, Sprite> pawns = new EnumMap<>(PlayerColor.class);
    private Render3D.Mesh pawnMesh;
    /** True once a pawn picture was made in this frame. */
    private boolean madeSprite;
    private Render3D.Mesh dieMesh;
    /** Pixels of the screen for one pixel of the window (2 on sharp screens). */
    private double sharp = 1;
    /** How strong each player's light under the board is; the player whose turn it is gets the most. */
    private final double[] turnLight = new double[PlayerColor.values().length];

    /** Part of every hop that the piece spends on the square, pushing off. */
    private static final double PUSH = 0.22;
    /** How long a piece wobbles after its last landing. */
    private static final int SETTLE_MS = 320;

    /**
     * A piece on its way. It pushes off, flies in an arc from square to square
     * and lands softly. A captured piece lifts off, fades and comes back in its castle.
     */
    private record Hop(List<Point2D.Double> points, long start, int msPerHop, double height, boolean captured) {
        long landed() {
            return start + (long) msPerHop * (points.size() - 1);
        }

        long end() {
            return landed() + (captured ? 0 : SETTLE_MS);
        }
    }

    /** How a piece is drawn in one frame. */
    private record Pose(double x, double y, double z, double stretch, double scale, double alpha, double lean) {
        static Pose standing(Point2D.Double p) {
            return new Pose(p.x, p.y, 0, 1, 1, 1, 0);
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
    /** The size (pixels for one square) the pawn pictures were made for. */
    private double spritesFor;
    /** False until a moment after Home opens; nothing is drawn before that. */
    private boolean ready;
    private long shownAt;
    /** The mouse inside this component, or null when it is not known. */
    private Point mouse;
    /** Parts of the component that the board keeps away from (the menu is drawn there). */
    private Insets clear = new Insets(0, 0, 0, 0);

    /** The board and its displays stay out of these edges; lights and shadows may still fall there. */
    void keepClear(int top, int left, int bottom, int right) {
        clear = new Insets(top, left, bottom, right);
    }

    private double areaWidth() {
        return getWidth() - clear.left - clear.right;
    }

    private double areaHeight() {
        return getHeight() - clear.top - clear.bottom;
    }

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
        // the first frame of Home shows only the menu; the board comes a moment later,
        // so the window opens fast even on a slow computer (PER-1)
        if (!ready) {
            Anim.delay(250, () -> {
                ready = true;
                repaint();
            });
        }
        shownAt = System.currentTimeMillis();
        if (Quality.low()) {
            return; // Low quality: the board stands still, nothing is played on it
        }
        player.start();
        if (Anim.reducedMotion()) {
            return;
        }
        frames.start();
        Anim.run(1100, Anim.Ease.OUT_CUBIC, t -> intro = t);
    }

    /** One frame: follows the mouse a little, lets the board float and redraws. */
    private void tick() {
        // the easing steps were made for 30 ticks a second: k scales them to the time that really passed
        long tickNow = System.currentTimeMillis();
        double k = Math.min(3, Math.max(0, (tickNow - lastTick) / 1000.0 * 30));
        if (!Anim.reducedMotion()) {
            mouse = mouseHere();
            // the camera goes slowly left and right around the board
            double wantTurn = TURN + 0.2 * Math.sin((System.currentTimeMillis() - shownAt) / 1000.0 * 0.21);
            double wantTilt = TILT;
            if (mouse != null && areaWidth() > 0) {
                double mx = Math.max(-1.6, Math.min(1.6,
                        (mouse.x - clear.left - areaWidth() / 2) / (areaWidth() / 2)));
                double my = Math.max(-1.2, Math.min(1.2,
                        (mouse.y - clear.top - areaHeight() / 2) / (areaHeight() / 2)));
                wantTurn -= mx * 0.09;
                wantTilt += my * 0.04;
            }
            turn += (wantTurn - turn) * Math.min(1, 0.06 * k);
            tilt += (wantTilt - tilt) * Math.min(1, 0.06 * k);
        }
        long now = System.currentTimeMillis();
        double dt = Math.min(0.05, (now - lastTick) / 1000.0);
        lastTick = now;
        for (Later l : new ArrayList<>(later)) {
            if (now >= l.at()) {
                later.remove(l);
                l.what().run();
            }
        }
        shake = Math.max(0, shake - dt * 2.2);
        rings.removeIf(r -> now >= r.start() + r.ms());
        sparks.removeIf(sp -> now >= sp.born + sp.life);
        for (Spark sp : sparks) {
            sp.x += sp.vx * dt;
            sp.y += sp.vy * dt;
            sp.z += sp.vz * dt;
            sp.vz -= 22 * dt;
            if (sp.z < 0) {
                // a small bounce on the board
                sp.z = 0;
                sp.vz = -sp.vz * 0.35;
                sp.vx *= 0.6;
                sp.vy *= 0.6;
            }
        }
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            double want = game.currentPlayer().color() == colors[i] ? 1 : 0;
            turnLight[i] += (want - turnLight[i]) * (Anim.reducedMotion() ? 1 : Math.min(1, 0.07 * k));
        }
        // only where the board and what is on it were drawn changes 60 times a second (with a
        // margin for how far things move in one frame); while the board swings in or shakes,
        // and before the first frame, the whole part right of the menu
        java.awt.Rectangle part;
        if (drawn == null || intro < 1 || shake > 0) {
            int from = Math.max(0, clear.left - 60);
            part = new java.awt.Rectangle(from, 0, getWidth() - from, getHeight());
        } else {
            int m = (int) Math.ceil(unit * 0.6) + 2;
            part = new java.awt.Rectangle(drawn.x - m, drawn.y - m, drawn.width + 2 * m, drawn.height + 2 * m);
        }
        java.awt.Rectangle more = alsoRepaint.get();
        repaint(more == null ? part : part.union(more));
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
    /** When the board was paused (see {@link #pause}), or 0 while it plays. */
    private long pausedAt;

    /**
     * Stops the demo game and its moving, if nothing is happening right now (no piece on
     * its way, no die in the air, no sparks): the picture stays as it is. False when it
     * was not a calm moment; it can be asked again later.
     */
    boolean pause() {
        if (pausedAt != 0 || !frames.isRunning()) {
            return pausedAt != 0;
        }
        long now = System.currentTimeMillis();
        boolean dieStill = die == null || now - die.start() > DIE_MS;
        if (!hops.isEmpty() || !later.isEmpty() || !sparks.isEmpty() || !rings.isEmpty()
                || !dieStill || shake > 0 || intro < 1) {
            return false;
        }
        player.stop();
        frames.stop();
        pausedAt = now;
        return true;
    }

    /** Goes on from where {@link #pause} stopped: the board floats on from the same place. */
    void resume() {
        if (pausedAt == 0) {
            return;
        }
        long away = System.currentTimeMillis() - pausedAt;
        shownAt += away; // the floating and the camera are worked out from this time
        lastTick += away;
        pausedAt = 0;
        player.start();
        frames.start();
    }

    void stop() {
        pausedAt = 0;
        still.clear();
        base = null;
        drawn = null;
        player.stop();
        frames.stop();
        hops.clear();
        die = null;
        sparks.clear();
        rings.clear();
        later.clear();
        shake = 0;
    }

    /** One action of the demo game: a roll or a move. Waits while a piece is still hopping. */
    private void step() {
        if (!hops.isEmpty()) {
            return;
        }
        switch (game.phase()) {
            case ROLL -> {
                PlayerColor who = game.currentPlayer().color();
                throwDie(who, game.roll().step());
            }
            case CHOOSE_MOVE -> {
                Map<Piece, Integer> before = positions();
                game.play(brain.chooseMove(game, game.legalMoves()));
                animate(before);
            }
            case GAME_OVER -> {
                newGame();
            }
            default -> { }
        }
        repaint();
    }

    /** Throws the die from the player's corner into the middle of the player's castle. */
    private void throwDie(PlayerColor who, int value) {
        int q = who.quadrant();
        Point2D.Double from = rot(-1.5 + random.nextDouble(), -1.5 + random.nextDouble(), q);
        Point2D.Double to = rot(2.85 + random.nextDouble() * 0.3, 2.85 + random.nextDouble() * 0.3, q);
        double spinA = (random.nextBoolean() ? 1 : -1) * Math.PI * (3 + random.nextInt(2));
        double spinB = (random.nextBoolean() ? 1 : -1) * Math.PI * (2 + random.nextInt(2));
        die = new Die(value, who, System.currentTimeMillis(), from, to, spinA, spinB, random.nextDouble() * 0.9 - 0.45);
        // top and bottom show the roll and its opposite; the other numbers go around
        dieNumbers[0] = value;
        dieNumbers[1] = 7 - value;
        int k = 2;
        for (int v = 1; v <= 3; v++) {
            if (v != value && v != 7 - value) {
                dieNumbers[k++] = v;
                dieNumbers[k++] = 7 - v;
            }
        }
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
        long[] arrive = {now};
        before.forEach((piece, from) -> {
            int to = piece.position();
            if (to == from || to == Piece.IN_CASTLE) {
                return;
            }
            List<Point2D.Double> path = new ArrayList<>();
            Hop hop;
            if (from == Piece.IN_CASTLE) {
                // out of the castle: one long, higher jump
                path.add(castleSpot(piece));
                path.add(routeSpot(piece, 0));
                hop = new Hop(path, now, 520, 1.5, false);
            } else {
                for (int i = from; i <= to; i++) {
                    path.add(routeSpot(piece, i));
                }
                hop = new Hop(path, now, path.size() > 5 ? 210 : 250, 0.62, false);
            }
            hops.put(piece, hop);
            arrive[0] = Math.max(arrive[0], hop.landed());
            Point2D.Double end = path.get(path.size() - 1);
            Color color = Theme.player(piece.color());
            if (to >= board.finishIndex()) {
                later(hop.landed(), () -> celebrate(end));
            } else {
                later(hop.landed(), () -> rings.add(new Ring(end.x, end.y, hop.landed(), 420, color, 1.0)));
            }
        });
        before.forEach((piece, from) -> {
            if (piece.position() == Piece.IN_CASTLE && from != Piece.IN_CASTLE) {
                // captured: it leaves the square when the other piece lands on it
                List<Point2D.Double> path = List.of(routeSpot(piece, from), castleSpot(piece));
                hops.put(piece, new Hop(path, arrive[0] - 60, 760, 1.3, true));
                later(arrive[0], () -> burst(path.get(0), Theme.player(piece.color())));
            }
        });
        frames.start();
    }

    private void later(long at, Runnable what) {
        if (Quality.particles()) {
            later.add(new Later(at, what));
        }
    }

    /** A capture: two rings, sparks in the color of the captured piece and a short shake. */
    private void burst(Point2D.Double at, Color color) {
        long now = System.currentTimeMillis();
        rings.add(new Ring(at.x, at.y, now, 380, Color.WHITE, 1.7));
        rings.add(new Ring(at.x, at.y, now, 620, color, 2.7));
        for (int i = 0; i < 22; i++) {
            spark(at, 2 + random.nextDouble() * 4.5, 4 + random.nextDouble() * 6,
                    i % 3 == 0 ? Color.WHITE : color, 450 + random.nextInt(450));
        }
        shake = Math.max(shake, 0.7);
    }

    /** A piece got home: confetti in all colors and a gold ring. */
    private void celebrate(Point2D.Double at) {
        long now = System.currentTimeMillis();
        rings.add(new Ring(at.x, at.y, now, 800, Theme.GOLD, 3.4));
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < 44; i++) {
            Color color = i % 5 == 0 ? Theme.GOLD : Theme.player(colors[i % colors.length]);
            spark(at, 1 + random.nextDouble() * 3.5, 7 + random.nextDouble() * 7, color, 800 + random.nextInt(700));
        }
        shake = Math.max(shake, 0.35);
    }

    private void spark(Point2D.Double at, double speed, double up, Color color, int life) {
        if (sparks.size() >= MAX_SPARKS) {
            return;
        }
        Spark sp = new Spark();
        double angle = random.nextDouble() * Math.PI * 2;
        sp.x = at.x;
        sp.y = at.y;
        sp.z = 0.3;
        sp.vx = Math.cos(angle) * speed;
        sp.vy = Math.sin(angle) * speed;
        sp.vz = up;
        sp.born = System.currentTimeMillis();
        sp.life = life;
        sp.color = color;
        sp.size = 0.7 + random.nextDouble() * 0.8;
        sparks.add(sp);
    }

    /** How a piece is drawn right now. */
    private Pose pose(Piece piece, long now) {
        Hop hop = hops.get(piece);
        if (hop != null && now >= hop.end()) {
            hops.remove(piece);
            hop = null;
            if (hops.isEmpty() && Anim.reducedMotion()) {
                frames.stop();
            }
        }
        if (hop == null) {
            return Pose.standing(spot(piece));
        }
        List<Point2D.Double> points = hop.points();
        if (now < hop.start()) {
            return Pose.standing(points.get(0));
        }
        if (hop.captured()) {
            return capturedPose(hop, (now - hop.start()) / (double) hop.msPerHop());
        }
        if (now >= hop.landed()) {
            // landed for good: squash, then a small wobble that dies out
            double s = (now - hop.landed()) / (double) SETTLE_MS;
            double wobble = Math.exp(-5 * s) * (0.08 * Math.cos(3 * Math.PI * s) - 0.2 * Math.sin(3 * Math.PI * s));
            Point2D.Double last = points.get(points.size() - 1);
            return new Pose(last.x, last.y, 0, 1 + wobble, 1, 1, 0);
        }
        double t = (now - hop.start()) / (double) hop.msPerHop();
        int i = Math.min((int) t, points.size() - 2);
        double part = t - i;
        Point2D.Double a = points.get(i);
        Point2D.Double b = points.get(i + 1);
        if (part < PUSH) {
            // on the square: bend down and push off
            double g = part / PUSH;
            double from = i == 0 ? 1 : 1.08;
            return new Pose(a.x, a.y, 0, from + (1.08 - from) * g - 0.26 * Math.sin(Math.PI * g), 1, 1, 0);
        }
        double f = (part - PUSH) / (1 - PUSH);
        double arc = 4 * f * (1 - f);
        double side = Math.max(-1, Math.min(1, (project(b.x, b.y).x - project(a.x, a.y).x) / unit));
        return new Pose(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, arc * hop.height(),
                1.08 - 0.04 * arc, 1, 1, side * 0.16 * arc);
    }

    /** A captured piece: up and away from its square, then growing back in its castle. */
    private Pose capturedPose(Hop hop, double t) {
        if (t < 0.42) {
            double u = t / 0.42;
            Point2D.Double p = hop.points().get(0);
            return new Pose(p.x, p.y, hop.height() * (1 - Math.pow(1 - u, 3)), 1 + 0.2 * u, 1 - 0.55 * u * u,
                    1 - u * u, 0);
        }
        double u = (t - 0.42) / 0.58;
        Point2D.Double p = hop.points().get(1);
        return new Pose(p.x, p.y, 0.7 * (1 - u) * (1 - u), 1, Anim.Ease.OUT_BACK.apply(u), Math.min(1, u * 3), 0);
    }

    boolean isRunning() {
        return player.isRunning();
    }

    Game game() {
        return game;
    }

    /** A point on the board (in squares) on the screen. */
    Point2D.Double project(double x, double y) {
        return project(x, y, 0);
    }

    /** A point z squares above the board on the screen. Things nearer to the camera are drawn bigger. */
    Point2D.Double project(double x, double y, double z) {
        double dx = x - n / 2.0;
        double dy = y - n / 2.0;
        double rx = dx * Math.cos(turn) - dy * Math.sin(turn);
        double ry = dx * Math.sin(turn) + dy * Math.cos(turn);
        double steep = Math.sqrt(1 - tilt * tilt);
        double size = CAMERA / (CAMERA - (ry * steep + z * tilt));
        return new Point2D.Double(cx + rx * unit * size, cy - lift + (ry * tilt - z * steep) * unit * size);
    }

    /** How much bigger (or smaller) things are drawn at this place of the board. */
    private double sizeAt(double x, double y, double z) {
        double ry = (x - n / 2.0) * Math.sin(turn) + (y - n / 2.0) * Math.cos(turn);
        return CAMERA / (CAMERA - (ry * Math.sqrt(1 - tilt * tilt) + z * tilt));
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
        if (!ready) {
            return;
        }
        if (Quality.low()) {
            // Low quality: the board stands still, so it is drawn once and then copied
            still.paint(g0, getWidth(), getHeight(), this::paintBoard);
            return;
        }
        still.clear();
        java.awt.Rectangle clip = g0.getClipBounds();
        if (clip != null && drawn != null && !clip.intersects(drawn)) {
            return; // only some of the room behind was repainted (a lantern, the title): nothing of ours is there
        }
        // The board itself (many soft-edged shapes) is a picture made only when the camera has
        // moved (see paintBase); what moves on it is drawn straight on the screen, by the graphics card
        Graphics2D g = Theme.quality(g0);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double baseTurn = turn;
        double baseUnit = unit;
        if (setUp(g)) {
            drawn = drawnBox();
            paintUnder(g);
            paintBase(g);
            paintMoving(g);
        }
        turn = baseTurn;
        if (unit < 2) {
            unit = baseUnit;
        }
        g.dispose();
    }

    /**
     * Where the last frame drew (the board, its shadow and lights on the floor, the pieces,
     * the die and the sparks). Only this part of the screen is painted again in the next
     * frame, with a margin for what moved; the rest of the screen stays as it is.
     */
    private java.awt.Rectangle drawn;
    /** Another part of the screen to repaint with the board's (the room's lanterns), or null for none. */
    private java.util.function.Supplier<java.awt.Rectangle> alsoRepaint = () -> null;

    /** Asks the board to repaint {@code part} with its own part in every frame (see HomeRoom). */
    void repaintAlso(java.util.function.Supplier<java.awt.Rectangle> part) {
        alsoRepaint = part;
    }

    /** True while the board repaints a part of the screen in every frame (and so can repaint other parts with it). */
    boolean repaintsEveryFrame() {
        return frames.isRunning() && !Quality.low();
    }

    /** Everything this frame draws, in this component's coordinates. */
    private java.awt.Rectangle drawnBox() {
        java.awt.Rectangle box = baseBox();
        // the pieces stand up to about two squares above the board
        int up = (int) Math.ceil(unit * 2.2);
        box.y -= up;
        box.height += up;
        box.add(floorBox());
        double[] at = dieNow(System.currentTimeMillis());
        if (at != null) {
            double r = unit * sizeAt(at[0], at[1], at[2]) * DIE_HALF * 2.6;
            Point2D.Double air = project(at[0], at[1], at[2]);
            Point2D.Double ground = project(at[0], at[1]);
            box.add(new java.awt.Rectangle((int) (air.x - r), (int) (air.y - r), (int) (2 * r) + 1, (int) (2 * r) + 1));
            box.add(new java.awt.Rectangle((int) (ground.x - r * 1.6), (int) (ground.y - r), (int) (3.2 * r) + 1, (int) (2 * r) + 1));
        }
        for (Spark sp : sparks) {
            Point2D.Double p = project(sp.x, sp.y, sp.z);
            double r = unit * 0.4 * sp.size * sizeAt(sp.x, sp.y, sp.z) + 2;
            box.add(new java.awt.Rectangle((int) (p.x - r), (int) (p.y - r), (int) (2 * r) + 1, (int) (2 * r) + 1));
        }
        return box;
    }

    /** Low quality keeps one picture of the board here. */
    private final StillFrame still = new StillFrame();

    /** The whole picture on one Graphics: used for the still picture of Low quality. */
    private void paintBoard(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double baseTurn = turn;
        if (setUp(g)) {
            paintUnder(g);
            paintStill(g);
            paintMoving(g);
        }
        turn = baseTurn;
        g.dispose();
    }

    /**
     * Works out the size and place of the board for this frame (it floats, swings in when the
     * screen opens and shakes after a capture) and sets the fade-in on {@code g}.
     * False when the area is too small to draw anything.
     */
    private boolean setUp(Graphics2D g) {
        sharp = Math.max(1, g.getTransform().getScaleX());
        // the board's diagonal must fit the width, its flattened diagonal the height
        double diagonal = n * Math.sqrt(2);
        unit = Math.min(areaWidth() * 0.92 / diagonal, areaHeight() * 0.8 / (diagonal * TILT));
        if (unit < 2) {
            return false;
        }
        double wanted = unit * sharp * 1.3;
        if (Math.abs(wanted - spritesFor) > spritesFor * 0.03) {
            // the window has another size: the pawn pictures are made again
            spritesFor = wanted;
            pawns.clear();
        }
        cx = clear.left + areaWidth() / 2;
        cy = clear.top + areaHeight() * 0.5;
        if (!Anim.reducedMotion()) {
            double t = (System.currentTimeMillis() - shownAt) / 1000.0;
            lift = unit * (0.22 + 0.16 * Math.sin(t * 1.1));
            // on opening the board swings in from the side and grows to its size
            turn = turn - (1 - intro) * 1.1;
            unit *= 0.7 + 0.3 * intro;
            cy += (1 - intro) * unit * 3;
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                    (float) Anim.clamp01(intro * 1.6)));
            cx += Math.sin(t * 53) * unit * 0.2 * shake * shake;
            cy += Math.sin(t * 67) * unit * 0.14 * shake * shake;
        }
        madeSprite = false;
        return true;
    }

    /** Under the board: the lights drifting behind it and its light and shadow on the table. */
    private void paintUnder(Graphics2D g) {
        paintFloor(g);
    }

    /** The board itself: it only changes when the camera moves. */
    private void paintStill(Graphics2D g) {
        paintSlab(g);
        paintCastles(g);
        paintSquares(g);
        paintCenter(g);
        paintShine(g);
    }

    /** What moves on the board: the rings, the pieces, the die and the sparks. */
    private void paintMoving(Graphics2D g) {
        paintRings(g);
        paintPieces(g);
        paintSparks(g);
    }


    /**
     * The board (slab, castles, squares, middle and shine) as one picture. It is made again
     * only when the camera has turned or tilted a little (about one pixel at the board's edge);
     * in the frames between, the picture is turned and moved on the graphics card to where the
     * board is now, so the board still moves smoothly in every frame. Drawing the board's
     * many soft-edged shapes is the slow part, and now it happens a few times a second
     * instead of 60.
     */
    private BufferedImage base;
    /** The camera the base picture was made for: turn, tilt, unit, middle x and y, pixel scale. */
    private double baseTurn;
    private double baseTilt;
    private double baseUnit;
    private double baseX;
    private double baseY;
    private double baseSharp;
    /** Where the picture's top left corner is, in the coordinates it was made in. */
    private double baseLeft;
    private double baseTop;
    /** How far the camera may move before the picture is made again. */
    private static final double BASE_TURN = 0.004;
    private static final double BASE_SCALE = 0.003;

    private void paintBase(Graphics2D g) {
        double k = base == null ? 0 : unit / baseUnit;
        boolean stale = base == null || sharp != baseSharp || intro < 1
                || Math.abs(turn - baseTurn) > BASE_TURN
                || Math.abs(tilt / baseTilt - 1) > BASE_SCALE
                || Math.abs(k - 1) > BASE_SCALE;
        if (stale) {
            makeBase();
        }
        // from the picture's camera to this frame's: turned by the difference, flattened by the tilt
        double d = turn - baseTurn;
        double c = Math.cos(d);
        double s = Math.sin(d);
        k = unit / baseUnit;
        AffineTransform at = AffineTransform.getTranslateInstance(cx, cy - lift);
        at.concatenate(new AffineTransform(k * c, k * tilt * s, -k * s / baseTilt, k * tilt * c / baseTilt, 0, 0));
        at.translate(baseLeft - baseX, baseTop - baseY);
        at.scale(1 / baseSharp, 1 / baseSharp);
        g.drawImage(base, at, null);
    }

    private void makeBase() {
        java.awt.Rectangle box = baseBox();
        int w = (int) Math.ceil(box.width * sharp);
        int h = (int) Math.ceil(box.height * sharp);
        if (base == null || base.getWidth() != w || base.getHeight() != h) {
            base = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB_PRE);
        }
        Graphics2D b = base.createGraphics();
        b.setComposite(AlphaComposite.Clear);
        b.fillRect(0, 0, base.getWidth(), base.getHeight());
        b.setComposite(AlphaComposite.SrcOver);
        Graphics2D q = Theme.quality(b);
        q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        q.scale(sharp, sharp);
        q.translate(-box.x, -box.y);
        paintStill(q);
        q.dispose();
        b.dispose();
        baseTurn = turn;
        baseTilt = tilt;
        baseUnit = unit;
        baseX = cx;
        baseY = cy - lift;
        baseSharp = sharp;
        baseLeft = box.x;
        baseTop = box.y;
    }

    /** The board with its sides and a margin for the soft line around it, in pixels of this component. */
    private java.awt.Rectangle baseBox() {
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double z : new double[]{-THICK, 0}) {
            for (double[] corner : new double[][]{{0, 0}, {n, 0}, {0, n}, {n, n}}) {
                Point2D.Double p = project(corner[0], corner[1], z);
                minX = Math.min(minX, p.x);
                minY = Math.min(minY, p.y);
                maxX = Math.max(maxX, p.x);
                maxY = Math.max(maxY, p.y);
            }
        }
        int pad = (int) Math.ceil(unit * 0.3) + 3;
        return new java.awt.Rectangle((int) Math.floor(minX) - pad, (int) Math.floor(minY) - pad,
                (int) Math.ceil(maxX - minX) + 2 * pad, (int) Math.ceil(maxY - minY) + 2 * pad);
    }

    private void paintRings(Graphics2D g) {
        long now = System.currentTimeMillis();
        for (Ring ring : rings) {
            double t = Anim.clamp01((now - ring.start()) / (double) ring.ms());
            double r = ring.reach() * (1 - Math.pow(1 - t, 3));
            g.setStroke(new BasicStroke((float) (unit * 0.2 * (1 - t) + 1), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.alpha(ring.color(), (float) Math.pow(1 - t, 1.4)));
            g.draw(disc(ring.x(), ring.y(), Math.max(0.05, r)));
        }
        g.setStroke(new BasicStroke(1f));
    }

    private void paintSparks(Graphics2D g) {
        long now = System.currentTimeMillis();
        for (Spark sp : sparks) {
            double age = (now - sp.born) / (double) sp.life;
            double fade = Anim.clamp01((1 - age) * 2.5);
            Point2D.Double at = project(sp.x, sp.y, sp.z);
            double r = unit * 0.1 * sp.size * sizeAt(sp.x, sp.y, sp.z);
            glow(g, sp.color, at.x, at.y, r * 3.4, r * 3.4, 0.6 * fade);
            g.setColor(Theme.alpha(Theme.mix(sp.color, Color.WHITE, 0.35f), (float) fade));
            g.fill(new Ellipse2D.Double(at.x - r, at.y - r, r * 2, r * 2));
        }
    }

    /** One soft round spot of light (or of shadow, in black), stretched to the size asked for. */
    private static void glow(Graphics2D g, Color color, double x, double y, double rx, double ry, double alpha) {
        if (alpha <= 0.004 || rx < 0.5 || ry < 0.5) {
            return;
        }
        BufferedImage spot = GLOWS.computeIfAbsent(color.getRGB() & 0xFFFFFF, LiveBoard::makeGlow);
        Composite old = g.getComposite();
        float base = old instanceof AlphaComposite ac ? ac.getAlpha() : 1f;
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(base * alpha)));
        AffineTransform at = AffineTransform.getTranslateInstance(x - rx, y - ry);
        at.scale(2 * rx / GLOW, 2 * ry / GLOW);
        g.drawImage(spot, at, null);
        g.setComposite(old);
    }

    private static BufferedImage makeGlow(int rgb) {
        BufferedImage img = new BufferedImage(GLOW, GLOW, BufferedImage.TYPE_INT_ARGB_PRE);
        double half = GLOW / 2.0;
        for (int y = 0; y < GLOW; y++) {
            for (int x = 0; x < GLOW; x++) {
                double d = Math.hypot(x + 0.5 - half, y + 0.5 - half) / half;
                int a = d >= 1 ? 0 : (int) (255 * Math.pow(1 - d, 1.9));
                img.setRGB(x, y, (a << 24) | rgb);
            }
        }
        return img;
    }

    /** The table under the floating board: a pool of light, the light of the current player and the shadow. */
    private void paintFloor(Graphics2D g) {
        Point2D.Double mid = project(n / 2.0, n / 2.0, -THICK);
        double table = mid.y + lift + unit * 2.1;
        double span = n * unit * 0.8;
        // the higher the board floats, the wider and lighter its shadow
        double high = lift / unit;
        double wide = span * (1.0 + high * 0.3);
        // the lights are much bigger than the board and only soft colour: they are drawn small
        // into one picture, and that is drawn once at full size (five times less to work out)
        double rx = floorRx(span, wide);
        double ry = rx * tilt + unit;
        double q = sharp * 0.125;
        int fw = (int) Math.ceil(rx * 2 * q);
        int fh = (int) Math.ceil(ry * 2 * q);
        if (fw < 1 || fh < 1) {
            return;
        }
        Graphics2D to = g;
        if (floor == null || floor.getWidth() < fw || floor.getHeight() < fh
                || floor.validate(to.getDeviceConfiguration()) == java.awt.image.VolatileImage.IMAGE_INCOMPATIBLE) {
            floor = to.getDeviceConfiguration().createCompatibleVolatileImage(Math.max(fw, floor == null ? 0 : floor.getWidth()),
                    Math.max(fh, floor == null ? 0 : floor.getHeight()), java.awt.Transparency.TRANSLUCENT);
        }
        Graphics2D f = floor.createGraphics();
        f.setComposite(AlphaComposite.Clear);
        f.fillRect(0, 0, floor.getWidth(), floor.getHeight());
        f.setComposite(AlphaComposite.SrcOver);
        f.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        f.scale(q, q);
        f.translate(rx - mid.x, ry - table);
        glow(f, new Color(0x8FE0D6), mid.x, table, span * 1.25, span * 1.25 * tilt, 0.2);
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            glow(f, Theme.player(colors[i]), mid.x, table, span * 1.15, span * 1.15 * tilt, 0.5 * turnLight[i]);
        }
        glow(f, Color.BLACK, mid.x + unit * 0.6, table + unit * 0.2, wide, wide * tilt, 0.9 - high * 0.6);
        glow(f, Color.BLACK, mid.x + unit * 0.3, table, wide * 0.78, wide * 0.78 * tilt, 0.55 - high * 0.4);
        f.dispose();
        AffineTransform at = AffineTransform.getTranslateInstance(mid.x - rx, table - ry);
        at.scale(1 / q, 1 / q);
        Graphics2D tt = (Graphics2D) to.create(); tt.transform(at); tt.drawImage(floor, 0, 0, fw, fh, 0, 0, fw, fh, null); tt.dispose();
    }

    /** How far the lights on the floor reach to each side of the board's middle. */
    private double floorRx(double span, double wide) {
        return Math.max(span * 1.25, wide + unit);
    }

    /** Where {@link #paintFloor} draws. */
    private java.awt.Rectangle floorBox() {
        Point2D.Double mid = project(n / 2.0, n / 2.0, -THICK);
        double table = mid.y + lift + unit * 2.1;
        double span = n * unit * 0.8;
        double wide = span * (1.0 + lift / unit * 0.3);
        double rx = floorRx(span, wide);
        double ry = rx * tilt + unit;
        return new java.awt.Rectangle((int) (mid.x - rx) - 1, (int) (table - ry) - 1, (int) (2 * rx) + 3, (int) (2 * ry) + 3);
    }

    /** The lights under the board, drawn small (see {@link #paintFloor}). */
    private java.awt.image.VolatileImage floor;

    /** The board itself: its sides that we can see, darker towards the bottom, and its top. */
    private void paintSlab(Graphics2D g) {
        double[][] corners = {{0, 0}, {n, 0}, {n, n}, {0, n}};
        double[][] outward = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int i = 0; i < 4; i++) {
            double facing = outward[i][0] * Math.sin(turn) + outward[i][1] * Math.cos(turn);
            if (facing <= 0) {
                continue; // this side looks away from us
            }
            double left = -(outward[i][0] * Math.cos(turn) - outward[i][1] * Math.sin(turn));
            double[] a = corners[i];
            double[] b = corners[(i + 1) % 4];
            Point2D.Double ta = project(a[0], a[1]);
            Point2D.Double tb = project(b[0], b[1]);
            Point2D.Double ba = project(a[0], a[1], -THICK);
            Point2D.Double bb = project(b[0], b[1], -THICK);
            Path2D.Double side = new Path2D.Double();
            side.moveTo(ta.x, ta.y);
            side.lineTo(tb.x, tb.y);
            side.lineTo(bb.x, bb.y);
            side.lineTo(ba.x, ba.y);
            side.closePath();
            // the side that looks to the left gets more light
            Color top = Theme.mix(Theme.SLAB_EDGE, left > 0 ? Color.WHITE : Theme.INK, (float) (Math.abs(left) * 0.22));
            g.setPaint(new GradientPaint(0, (float) Math.min(ta.y, tb.y), top,
                    0, (float) Math.max(ba.y, bb.y), Theme.mix(top, Theme.INK, 0.5f)));
            g.fill(side);
            g.draw(side);
        }
        Path2D.Double top = quad(0, 0, n, n);
        g.setColor(Theme.SLAB);
        g.fill(top);
        // a thin light line where the top meets the sides
        g.setStroke(new BasicStroke((float) Math.max(1, unit * 0.05), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 255, 255, 190));
        g.draw(top);
        g.setStroke(new BasicStroke(1f));
    }

    /** The board is shiny: a wide soft spot of light lies on it and moves as the camera moves. */
    private void paintShine(Graphics2D g) {
        Point2D.Double mid = project(n / 2.0, n / 2.0);
        double span = n * unit;
        double slide = (turn - TURN) * span * 0.9;
        double x = mid.x - span * 0.2 + slide;
        double y = mid.y - span * 0.14 * tilt;
        double rx = span * 0.55;
        double ry = span * 0.4;
        // the same soft spot as glow() makes, as a gradient that fills the board's shape: one
        // fill with a smooth edge, instead of a big picture cut to the board (much slower)
        Composite old = g.getComposite();
        float base = old instanceof AlphaComposite ac ? ac.getAlpha() : 1f;
        g.setComposite(AlphaComposite.SrcOver.derive(base * 0.5f));
        AffineTransform oval = AffineTransform.getTranslateInstance(x, y);
        oval.scale(1, ry / rx);
        oval.translate(-x, -y);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) rx, new Point2D.Double(x, y),
                SHINE_STOPS, SHINE_COLORS, MultipleGradientPaint.CycleMethod.NO_CYCLE,
                MultipleGradientPaint.ColorSpaceType.SRGB, oval));
        g.fill(quad(0, 0, n, n));
        g.setComposite(old);
    }

    /** Where the shine fades, worked out like the soft spots of glow(): (1 - d) to the power 1.9. */
    private static final float[] SHINE_STOPS = new float[9];
    private static final Color[] SHINE_COLORS = new Color[9];
    static {
        for (int i = 0; i < SHINE_STOPS.length; i++) {
            float d = i / (float) (SHINE_STOPS.length - 1);
            SHINE_STOPS[i] = d;
            SHINE_COLORS[i] = new Color(255, 255, 255, (int) Math.round(255 * Math.pow(1 - d, 1.9)));
        }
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
            // a round place for each of the four pieces
            double[][] slots = {{1.9, 1.9}, {4.1, 1.9}, {1.9, 4.1}, {4.1, 4.1}};
            for (double[] slot : slots) {
                Point2D.Double s = rot(slot[0], slot[1], color.quadrant());
                g.setColor(Theme.playerLight(color));
                g.fill(disc(s.x, s.y, 0.72));
                g.setColor(Theme.alpha(Theme.player(color), 0.55f));
                g.draw(disc(s.x, s.y, 0.72));
            }
        }
    }

    /** A circle lying on the board around (x, y), r squares wide. */
    private Path2D.Double disc(double x, double y, double r) {
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI / 14;
            Point2D.Double at = project(x + Math.cos(a) * r, y + Math.sin(a) * r);
            if (i == 0) {
                p.moveTo(at.x, at.y);
            } else {
                p.lineTo(at.x, at.y);
            }
        }
        p.closePath();
        return p;
    }

    /**
     * The squares of the route. The two white arms of the cross are filled in one go and
     * the lines between the squares are drawn as long lines, which is much faster than
     * drawing every square on its own; only the colored squares are filled one by one.
     */
    private void paintSquares(Graphics2D g) {
        g.setColor(Theme.TILE);
        g.fill(quad(6, 0, 3, n));
        g.fill(quad(0, 6, n, 3));
        for (Square sq : board.squares()) {
            Color fill = switch (sq.type()) {
                case START, HOME -> Theme.playerLight(sq.owner());
                case SAFE -> Theme.mix(Theme.GOLD, Theme.TILE, 0.55f);
                default -> null;
            };
            if (fill != null) {
                g.setColor(fill);
                g.fill(quad(sq.col(), sq.row(), 1, 1));
            }
        }
        g.setStroke(new BasicStroke((float) Math.max(1, unit * 0.07)));
        g.setColor(Theme.TILE_LINE);
        Path2D.Double lines = new Path2D.Double();
        for (int i = 0; i <= n; i++) {
            line(lines, 6, i, 9, i);
            line(lines, i, 6, i, 9);
        }
        for (int i = 6; i <= 9; i++) {
            line(lines, i, 0, i, n);
            line(lines, 0, i, n, i);
        }
        g.draw(lines);
        g.setStroke(new BasicStroke(1f));
    }

    private void line(Path2D.Double path, double x1, double y1, double x2, double y2) {
        Point2D.Double a = project(x1, y1);
        Point2D.Double b = project(x2, y2);
        path.moveTo(a.x, a.y);
        path.lineTo(b.x, b.y);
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
        Map<Piece, Pose> drawn = new IdentityHashMap<>();
        List<Piece> all = new ArrayList<>();
        for (Player p : game.players()) {
            for (Piece piece : p.pieces()) {
                all.add(piece);
                drawn.put(piece, pose(piece, now));
            }
        }
        all.sort(Comparator.comparingDouble(p -> project(drawn.get(p).x(), drawn.get(p).y()).y));
        // the die is drawn between the pieces behind it and the pieces in front of it
        double[] dieAt = dieNow(now);
        boolean diePainted = dieAt == null;
        for (Piece piece : all) {
            Pose pose = drawn.get(piece);
            if (!diePainted && project(pose.x(), pose.y()).y > project(dieAt[0], dieAt[1]).y) {
                paintDie(g, dieAt);
                diePainted = true;
            }
            paintPawn(g, pose, piece.color());
        }
        if (!diePainted) {
            paintDie(g, dieAt);
        }
    }

    /** Where the die is right now: x, y, height of its middle, and its three turns. */
    private double[] dieNow(long now) {
        if (die == null) {
            return null;
        }
        double t = Anim.reducedMotion() ? 1 : Anim.clamp01((now - die.start()) / (double) DIE_MS);
        double e = 1 - Math.pow(1 - t, 3);
        double x = die.from().x + (die.to().x - die.from().x) * e;
        double y = die.from().y + (die.to().y - die.from().y) * e;
        // three bounces, each one lower, the last one ends exactly on the board
        double z = DIE_HALF + 2.8 * (1 - t) * (1 - t) * Math.abs(Math.cos(t * Math.PI * 2.5));
        return new double[]{x, y, z, die.spinA() * (1 - e), die.spinB() * (1 - e), die.yaw() + (1 - e) * 2.4};
    }

    /** Turns a point of the die around its middle by the three angles. */
    private static double[] spin(double[] v, double a, double b, double yaw) {
        double y1 = v[1] * Math.cos(a) - v[2] * Math.sin(a);
        double z1 = v[1] * Math.sin(a) + v[2] * Math.cos(a);
        double x2 = v[0] * Math.cos(b) + z1 * Math.sin(b);
        double z2 = -v[0] * Math.sin(b) + z1 * Math.cos(b);
        return new double[]{x2 * Math.cos(yaw) - y1 * Math.sin(yaw), x2 * Math.sin(yaw) + y1 * Math.cos(yaw), z2};
    }

    /** The die: a cube with round edges in the color of the player who rolled, with white dots. */
    private void paintDie(Graphics2D g, double[] at) {
        if (dieMesh == null) {
            dieMesh = Render3D.roundedBox(DIE_HALF, 0.13, 4);
        }
        double size = sizeAt(at[0], at[1], at[2]);
        Point2D.Double ground = project(at[0], at[1]);
        double air = at[2] - DIE_HALF;
        double sr = unit * size * DIE_HALF * (2.0 + air * 0.35);
        glow(g, Color.BLACK, ground.x + sr * 0.16, ground.y + sr * 0.06, sr, sr * tilt, 0.75 / (1 + air * 1.1));

        // the three edges of the die as the camera sees them
        double steep = Math.sqrt(1 - tilt * tilt);
        double[] m = new double[9];
        for (int i = 0; i < 3; i++) {
            double[] edge = {0, 0, 0};
            edge[i] = 1;
            double[] v = spin(edge, at[3], at[4], at[5]);
            double rx = v[0] * Math.cos(turn) - v[1] * Math.sin(turn);
            double ry = v[0] * Math.sin(turn) + v[1] * Math.cos(turn);
            m[i] = rx;
            m[3 + i] = ry * tilt - v[2] * steep;
            m[6 + i] = ry * steep + v[2] * tilt;
        }
        // while it tumbles fast nobody sees fine edges: it is worked out at half the size (a quarter
        // of the work) and drawn twice as big
        boolean tumbling = Math.abs(at[3]) + Math.abs(at[4]) > 0.08;
        double detail = tumbling ? 0.5 : 1;
        double pixels = unit * size * sharp * detail;
        int box = (int) Math.ceil(pixels * DIE_HALF * 3.7) + 4;
        int body = Theme.player(die.color()).getRGB() & 0xFFFFFF;
        // worked out in 3D only when the die looks different: while it lies still the camera
        // turns so slowly that the same picture is used for several frames
        StringBuilder key = new StringBuilder().append(box).append(':').append(body).append(':')
                .append(Math.round(pixels * 4)).append(java.util.Arrays.toString(dieNumbers));
        // lying still it only turns with the slow camera: a new picture about every degree
        // (less than half a pixel at its size) instead of nearly every frame
        double steps = tumbling ? 256 : 64;
        for (double e : m) {
            key.append(',').append(Math.round(e * steps));
        }
        BufferedImage picture = dieKey.equals(key.toString()) ? diePicture : null;
        if (picture == null) {
            picture = Render3D.render(dieMesh, m, pixels, box, box, box / 2.0, box / 2.0,
                    (x, y, z) -> dieColor(body, x, y, z), tumbling ? 1 : 2);
            diePicture = picture;
            dieKey = key.toString();
        }
        Point2D.Double middle = project(at[0], at[1], at[2]);
        AffineTransform place = AffineTransform.getTranslateInstance(middle.x, middle.y);
        place.scale(1 / (sharp * detail), 1 / (sharp * detail));
        place.translate(-box / 2.0, -box / 2.0);
        g.drawImage(picture, place, null);
    }

    /** The last picture of the die, and what it was made for. */
    private BufferedImage diePicture;
    private String dieKey = "";

    /** The color of a point of the die: white inside a dot, the player's color everywhere else. */
    private int dieColor(int body, double x, double y, double z) {
        double ax = Math.abs(x);
        double ay = Math.abs(y);
        double az = Math.abs(z);
        double flat = DIE_HALF - 0.01;
        int side;
        double u;
        double v;
        if (az >= ax && az >= ay) {
            side = z > 0 ? 0 : 1;
            u = x;
            v = y;
        } else if (ax >= ay) {
            side = x > 0 ? 2 : 3;
            u = y;
            v = z;
        } else {
            side = y > 0 ? 4 : 5;
            u = x;
            v = z;
        }
        if (Math.max(az, Math.max(ax, ay)) < flat) {
            return body; // on a round edge
        }
        for (int[] dot : DOTS[dieNumbers[side] - 1]) {
            double du = u - dot[0] * 0.25;
            double dv = v - dot[1] * 0.25;
            if (du * du + dv * dv < 0.092 * 0.092) { // inside the dot (no square root: this runs for every pixel)
                return 0xFFFFFF;
            }
        }
        return body;
    }

    /** The outline of a pawn from bottom to top: a round foot, a body, a collar and a ball as head. */
    private static double[][] pawnProfile() {
        List<double[]> p = new ArrayList<>(List.of(new double[]{0, 0}, new double[]{0.9, 0}, new double[]{0.98, 0.03},
                new double[]{1, 0.1}, new double[]{1, 0.2}, new double[]{0.97, 0.27}, new double[]{0.9, 0.32},
                new double[]{0.8, 0.35}));
        // the body gets narrow towards the neck
        for (int i = 0; i <= 14; i++) {
            double u = i / 14.0;
            p.add(new double[]{0.28 + 0.48 * Math.pow(1 - u, 2.1), 0.38 + 1.34 * u});
        }
        p.addAll(List.of(new double[]{0.4, 1.74}, new double[]{0.47, 1.79}, new double[]{0.47, 1.84},
                new double[]{0.4, 1.89}, new double[]{0.3, 1.93}));
        for (int i = 0; i <= 16; i++) {
            double a = Math.toRadians(-52 + 142.0 * i / 16);
            p.add(new double[]{0.55 * Math.cos(a), 2.36 + 0.55 * Math.sin(a)});
        }
        return p.toArray(new double[0][]);
    }

    /** The picture of a pawn of one color. It is worked out in 3D once and then only copied. */
    private Sprite pawnSprite(PlayerColor color) {
        Sprite sprite = pawns.get(color);
        if (sprite != null) {
            return sprite;
        }
        // making a pawn picture takes a while: while the board fades in, make one per frame
        // instead of all four in the first frame, so opening Home doesn't stutter
        if (madeSprite && intro < 1) {
            return null;
        }
        madeSprite = true;
        if (pawnMesh == null) {
            pawnMesh = Render3D.lathe(pawnProfile(), 56);
        }
        double foot = spritesFor * PAWN;
        double steep = Math.sqrt(1 - TILT * TILT);
        int w = (int) Math.ceil(foot * 2.3);
        double up = foot * (2.91 * steep + 0.25);
        int h = (int) Math.ceil(up + foot * (TILT + 0.15));
        // the camera looks down at the pawn at the same angle as at the board
        double[] look = {1, 0, 0, 0, TILT, -steep, 0, steep, TILT};
        int body = Theme.player(color).getRGB() & 0xFFFFFF;
        int collar = Theme.mix(Theme.player(color), Color.WHITE, 0.6f).getRGB() & 0xFFFFFF;
        BufferedImage image = Render3D.render(pawnMesh, look, foot, w, h, w / 2.0, up,
                (x, y, z) -> z > 1.75 && z < 1.9 ? collar : body, 3);
        sprite = new Sprite(image, w / 2.0, up, spritesFor);
        pawns.put(color, sprite);
        return sprite;
    }

    /** A pawn on the board, with its soft shadow. Squash, stretch and lean come from the pose. */
    private void paintPawn(Graphics2D g, Pose pose, PlayerColor color) {
        if (pose.scale() < 0.03 || pose.alpha() <= 0.01) {
            return;
        }
        float alpha = (float) Anim.clamp01(pose.alpha());
        double size = sizeAt(pose.x(), pose.y(), pose.z());
        double r = unit * PAWN * size * pose.scale();
        Point2D.Double ground = project(pose.x(), pose.y());
        // shadow on the board: a wide soft one and a small dark one right under the foot
        double near = 1 / (1 + pose.z() * 1.5);
        double wide = r * (1.9 + 0.5 * (1 - near));
        glow(g, Color.BLACK, ground.x + r * 0.42, ground.y + r * 0.14, wide, wide * tilt, 0.5 * near * alpha);
        double tight = r * (0.8 + 0.5 * near);
        glow(g, Color.BLACK, ground.x + r * 0.08, ground.y + r * 0.03, tight, tight * tilt, 0.85 * near * alpha);

        Sprite sprite = pawnSprite(color);
        if (sprite == null) {
            return; // made in one of the next frames, while the board is still fading in
        }
        Point2D.Double at = project(pose.x(), pose.y(), pose.z());
        double k = unit * size * pose.scale() / sprite.pixelsPerSquare();
        AffineTransform place = AffineTransform.getTranslateInstance(at.x, at.y);
        place.shear(-pose.lean(), 0);
        place.scale(k / Math.sqrt(pose.stretch()), k * pose.stretch());
        place.translate(-sprite.footX(), -sprite.footY());
        Composite old = g.getComposite();
        if (alpha < 1 && old instanceof AlphaComposite now) {
            g.setComposite(now.derive(now.getAlpha() * alpha));
        }
        g.drawImage(sprite.image(), place, null);
        g.setComposite(old);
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
