package View.game;

import View.ui.Quality;
import Model.Board;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionLevel;
import Model.Square;
import Model.SquareType;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Draws the board and the pieces.
 *
 * <p>Positions are worked out in "grid units" (x = column, y = row, one
 * square = 1) and turned into pixels when painting, so the board grows and
 * shrinks with the window. The board itself doesn't change during a game, so
 * it is drawn once into an image and only the pieces are drawn every time.
 */
public final class BoardView extends JComponent {
    private static final double PIECE_SIZE = 0.74;
    private static final double TRAIL_TIME = 0.34;
    private static final double TOAST_TIME = 2.4;
    private static final Color DUST_COLOR = new Color(0xCDBFA6);
    static final Color SURPRISE_FILL = new Color(0x8B5CF6);

    private final Game game;
    private final Board board;
    private final int n;
    /** Rings drawn around the classic cross: 0 on Easy, 1 on Medium. */
    private final int off;

    private BufferedImage cache;
    private double cacheScale;
    private int cacheW;
    private int cacheH;

    private double cell;
    private double ox;
    private double oy;
    private double intro = 1;

    /**
     * Where each piece is drawn right now. During an animation this is
     * behind the model: the model already has the new position, the screen
     * still walks the piece there square by square.
     */
    private final Map<Piece, Integer> shown = new IdentityHashMap<>();
    private Square tipSquare;
    /** Piece that is moving right now, with its position between two squares. */
    private Piece walking;
    private Point2D.Double walkAt;
    private double hop;
    private Consumer<Piece> onPick = p -> { };
    private Point2D.Double captureAt;
    private Color captureColor;
    private double captureT;
    private double shake;
    /** Pieces the current player can move with this roll, and where each would go (P-DIC-8). */
    private Map<Piece, Move> movable = Map.of();
    private Piece hovered;
    private final long born = System.nanoTime();
    /** The only timer of the board: highlights, idle effects and particles. Stops when there is nothing to show. */
    private final Timer pulse = new Timer(1000 / 40, e -> tick());
    private long lastTick;
    /** Idle effects (twinkling stars, breathing castle...) are on while the game screen is shown and not paused. */
    private boolean ambient;
    private PlayerColor turn;
    private final List<Square> specials = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    /** Last places of the moving piece: x, y, time. Drawn as a fading trail. */
    private final ArrayDeque<double[]> trail = new ArrayDeque<>();
    private Color trailColor = Color.WHITE;
    private Piece landed;
    private double landedAt = -10;
    private double drop = 1;
    private double deviceScale = 1;
    private String toastText;
    private Color toastColor = Color.WHITE;
    private double toastAt = -10;
    private final Random random = new Random();
    private final Map<Piece, Integer> dropOrder = new IdentityHashMap<>();

    public BoardView(Game game) {
        this.game = game;
        this.board = game.board();
        this.n = board.size();
        this.off = (n - 15) / 2;
        setOpaque(false);
        for (Player p : game.players()) {
            for (Piece piece : p.pieces()) {
                shown.put(piece, piece.position());
                dropOrder.put(piece, dropOrder.size());
            }
        }
        for (Square sq : board.squares()) {
            if (sq.type() == SquareType.SAFE || sq.type() == SquareType.QUESTION || sq.type() == SquareType.SURPRISE) {
                specials.add(sq);
            }
        }
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Piece piece = pieceAt(e.getX(), e.getY());
                if (piece != null) {
                    onPick.accept(piece);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setHovered(pieceAt(e.getX(), e.getY()));
                setTipSquare(squareAt(e.getX(), e.getY()));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                setHovered(null);
                setTipSquare(null);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** Turns the idle effects on or off (off while paused or when the screen is not shown). */
    public void setAmbient(boolean on) {
        ambient = on;
        if (on) {
            wake();
        }
        repaint();
    }

    /** A short message over the top of the board for a big moment, like a capture. It goes away by itself. */
    public void toast(String text, Color color) {
        toastText = text;
        toastColor = color;
        toastAt = time();
        wake();
        repaint();
    }

    /** The player whose castle glows. */
    public void setTurn(PlayerColor color) {
        turn = color;
        repaint();
    }

    private boolean lively() {
        return ambient && Quality.particles();
    }

    private double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    private void wake() {
        if (!pulse.isRunning()) {
            lastTick = System.nanoTime();
            pulse.start();
        }
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastTick) / 1e9);
        lastTick = now;
        for (Spark s : sparks) {
            s.age += dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vy += s.gravity * dt;
            s.vx *= 1 - s.drag * dt;
            s.vy *= 1 - s.drag * dt;
            s.rot += s.spin * dt;
        }
        sparks.removeIf(s -> s.age >= s.life);
        double t = time();
        while (!trail.isEmpty() && t - trail.peekFirst()[2] > TRAIL_TIME) {
            trail.removeFirst();
        }
        boolean busy = lively() || !movable.isEmpty() || !sparks.isEmpty() || !trail.isEmpty() || t - landedAt < 0.4
                || t - toastAt < TOAST_TIME;
        if (!busy) {
            pulse.stop();
        }
        repaint();
    }

    /** Hides the square tip until the mouse moves again, e.g. when a card opens over the board. */
    public void hideTip() {
        setTipSquare(null);
    }

    /** Shows which pieces can move. Pass an empty list to clear. */
    public void setMovable(List<Move> moves) {
        Map<Piece, Move> map = new IdentityHashMap<>();
        for (Move m : moves) {
            map.put(m.piece(), m);
        }
        movable = map;
        if (map.isEmpty()) {
            hovered = null;
        } else {
            wake();
        }
        updateCursor();
        repaint();
    }

    /** True if this piece is one of the highlighted ones. */
    public boolean isMovable(Piece piece) {
        return movable.containsKey(piece);
    }

    public void clearMovable() {
        setMovable(List.of());
    }

    private void setHovered(Piece piece) {
        if (piece != hovered) {
            hovered = piece;
            updateCursor();
            repaint();
        }
    }

    private void updateCursor() {
        boolean canClick = hovered != null && movable.containsKey(hovered);
        setCursor(Cursor.getPredefinedCursor(canClick ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    /** The square the mouse is on gets a tip that says what it does (P-CTL-3). */
    private void setTipSquare(Square square) {
        if (square != tipSquare) {
            tipSquare = square;
            repaint();
        }
    }

    /** The board square at this pixel (track, home or finish), or null. */
    private Square squareAt(int x, int y) {
        layoutBoard();
        int col = (int) Math.floor((x - ox) / cell);
        int row = (int) Math.floor((y - oy) / cell);
        if (row < 0 || col < 0 || row >= n || col >= n) {
            return null;
        }
        Square square = board.at(row, col);
        if (square == null) {
            for (Model.PlayerColor color : Model.PlayerColor.values()) {
                Square finish = board.finish(color);
                if (finish.row() == row && finish.col() == col) {
                    return finish;
                }
            }
        }
        return square;
    }

    /** Called with the piece the player clicked on. */
    public void onPick(Consumer<Piece> listener) {
        this.onPick = listener;
    }

    /** The piece drawn at this pixel, or null. */
    private Piece pieceAt(int x, int y) {
        layoutBoard();
        Piece best = null;
        double bestDistance = cell * 0.5;
        for (Piece piece : shown.keySet()) {
            Point2D.Double p = pointOf(piece);
            double d = Math.hypot(px(p.x) - x, py(p.y) - y);
            if (d < bestDistance) {
                bestDistance = d;
                best = piece;
            }
        }
        return best;
    }

    /**
     * Walks a piece from one route index to another, one square at a time,
     * and calls done when it has arrived.
     */
    /** How fast moves are shown: 1 for a person, less (faster) for a computer player. */
    private double pace = 1;

    /** Sets how fast the next moves are shown (1 = normal, 0.5 = twice as fast). */
    public void setPace(double pace) {
        this.pace = Math.max(0.1, Math.min(1, pace));
    }

    public void animateMove(Piece piece, int from, int to, Runnable done) {
        if (to == Piece.IN_CASTLE) {
            // captured: a high jump back to its place in the castle
            Point2D.Double a = pointOf(piece);
            Point2D.Double b = castleSlot(piece.color(), piece.number());
            Sfx.get().play(Sfx.Sound.STEP, 0.35f, 0.7f);
            trail.clear();
            jump(piece, a, b, 2.6, (int) (650 * pace), () -> land(piece, to, done));
            return;
        }
        if (from == Piece.IN_CASTLE) {
            // out of the castle: one jump onto the start square
            Point2D.Double a = castleSlot(piece.color(), piece.number());
            Point2D.Double b = routePoint(piece, 0);
            Sfx.get().play(Sfx.Sound.ENTER);
            trail.clear();
            jump(piece, a, b, 1.2, (int) (420 * pace), () -> land(piece, to, done));
            return;
        }
        int steps = Math.max(1, to - from);
        int perSquare = (int) (Math.max(70, Math.min(160, 1800.0 / steps)) * pace);
        trail.clear();
        step(piece, from, from, to, perSquare, done);
    }

    private void step(Piece piece, int first, int at, int to, int ms, Runnable done) {
        if (at >= to) {
            if (to == board.finishIndex()) {
                Sfx.get().play(Sfx.Sound.PIECE_HOME);
                burstFinish(piece);
            }
            land(piece, to, done);
            return;
        }
        Sfx.get().step(at - first);
        Point2D.Double a = routePoint(piece, at);
        Point2D.Double b = routePoint(piece, at + 1);
        jump(piece, a, b, 0.42, ms, () -> {
            shown.put(piece, at + 1);
            step(piece, first, at + 1, to, ms, done);
        });
    }

    /** Moves the piece in a small arc from a to b. */
    private void jump(Piece piece, Point2D.Double a, Point2D.Double b, double height, int ms, Runnable done) {
        walking = piece;
        Anim.run(ms, Anim.Ease.LINEAR, t -> {
            double e = Anim.Ease.IN_OUT_CUBIC.apply(t);
            walkAt = new Point2D.Double(Anim.lerp(a.x, b.x, e), Anim.lerp(a.y, b.y, e));
            hop = Math.sin(Math.PI * t) * height;
            if (Quality.particles()) {
                trailColor = Theme.player(piece.color());
                trail.addLast(new double[]{walkAt.x, walkAt.y - hop, time()});
                wake();
            }
            repaint();
        }, done);
    }

    private void land(Piece piece, int to, Runnable done) {
        shown.put(piece, to);
        walking = null;
        walkAt = null;
        hop = 0;
        if (Quality.particles()) {
            // squash and a little dust where the piece comes down
            landed = piece;
            landedAt = time();
            Point2D.Double p = pointOf(piece);
            for (int i = 0; i < 7; i++) {
                double a = Math.PI + (i / 6.0) * Math.PI;
                Spark s = new Spark(Spark.DUST, p.x + Math.cos(a) * 0.18, p.y + 0.24, DUST_COLOR);
                s.vx = Math.cos(a) * (0.9 + random.nextDouble() * 0.8);
                s.vy = Math.sin(a) * 0.35 - 0.1;
                s.drag = 3.2;
                s.life = 0.38 + random.nextDouble() * 0.16;
                s.size = 0.13 + random.nextDouble() * 0.09;
                sparks.add(s);
            }
            wake();
        }
        repaint();
        done.run();
    }

    /** Gold and colored sparkles when a piece reaches the finish. */
    private void burstFinish(Piece piece) {
        if (!Quality.particles()) {
            return;
        }
        Point2D.Double at = FinishLayout.middle(piece.color(), n);
        Color c = Theme.player(piece.color());
        Spark ring = new Spark(Spark.RING, at.x, at.y, Theme.GOLD);
        ring.life = 0.7;
        ring.size = 1.9;
        sparks.add(ring);
        for (int i = 0; i < 26; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double v = 1.6 + random.nextDouble() * 3.4;
            Color color = i % 3 == 0 ? Color.WHITE : i % 3 == 1 ? Theme.GOLD : Theme.mix(c, Color.WHITE, 0.25f);
            Spark s = new Spark(Spark.STAR, at.x, at.y, color);
            s.vx = Math.cos(a) * v;
            s.vy = Math.sin(a) * v - 0.6;
            s.gravity = 2.2;
            s.drag = 1.8;
            s.life = 0.7 + random.nextDouble() * 0.6;
            s.size = 0.16 + random.nextDouble() * 0.2;
            s.spin = (random.nextDouble() - 0.5) * 9;
            sparks.add(s);
        }
        wake();
    }

    /**
     * Short effect where a capture happened: a ring in the attacker's color
     * grows and fades, and the board shakes a little.
     */
    public void animateCapture(Piece attacker, Piece victim, Runnable done) {
        Point2D.Double at = pointOf(victim);
        captureAt = at;
        captureColor = Theme.player(attacker.color());
        if (Quality.particles()) {
            // the captured piece breaks into bits of its own color
            Color own = Theme.player(victim.color());
            for (int i = 0; i < 22; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                double v = 1.4 + random.nextDouble() * 3.6;
                Spark s = new Spark(i % 4 == 0 ? Spark.STAR : Spark.DOT, at.x, at.y,
                        i % 4 == 0 ? Color.WHITE : Theme.mix(own, Color.WHITE, random.nextFloat() * 0.4f));
                s.vx = Math.cos(a) * v;
                s.vy = Math.sin(a) * v - 1.2;
                s.gravity = 5;
                s.drag = 2.2;
                s.life = 0.45 + random.nextDouble() * 0.45;
                s.size = 0.09 + random.nextDouble() * 0.12;
                s.spin = (random.nextDouble() - 0.5) * 12;
                sparks.add(s);
            }
            Spark ring = new Spark(Spark.RING, at.x, at.y, captureColor);
            ring.life = 0.62;
            ring.size = 2.3;
            sparks.add(ring);
            wake();
        }
        Anim.run(420, Anim.Ease.OUT_CUBIC, t -> {
            captureT = t;
            shake = (1 - t) * 0.1;
            repaint();
        }, () -> {
            captureAt = null;
            shake = 0;
            repaint();
            done.run();
        });
    }

    /** Center of a route square (the finish uses the middle of the color's triangle). */
    private Point2D.Double routePoint(Piece piece, int index) {
        if (index == board.finishIndex()) {
            return finishSpot(piece);
        }
        Square sq = board.route(piece.color()).get(index);
        return new Point2D.Double(sq.col() + 0.5, sq.row() + 0.5);
    }

    /** Short opening animation: the board grows in from the middle. */
    public void playIntro() {
        Anim.run(900, Anim.Ease.OUT_CUBIC, t -> {
            intro = t;
            repaint();
        });
        // the pieces drop into their places one after the other
        Anim.run(1500, Anim.Ease.LINEAR, t -> {
            drop = t;
            repaint();
        });
    }

    // ------------------------------------------------------------------ positions

    private void layoutBoard() {
        double size = Math.min(getWidth(), getHeight()) * 0.96;
        cell = size / (n + 0.7);
        ox = (getWidth() - cell * n) / 2.0;
        oy = (getHeight() - cell * n) / 2.0;
    }

    private double px(double gx) {
        return ox + gx * cell;
    }

    private double py(double gy) {
        return oy + gy * cell;
    }

    /** Turns a point 90 degrees clockwise around the board center, once per turn. */
    private Point2D.Double rot(double x, double y, int turns) {
        for (int i = 0; i < turns; i++) {
            double nx = n - y;
            double ny = x;
            x = nx;
            y = ny;
        }
        return new Point2D.Double(x, y);
    }

    /** The 4 places for pieces inside a castle. Written for Red and turned for the others. */
    Point2D.Double castleSlot(PlayerColor color, int slot) {
        double[][] slots = {{1.9, 1.9}, {4.1, 1.9}, {1.9, 4.1}, {4.1, 4.1}};
        return rot(off + slots[slot][0], off + slots[slot][1], color.quadrant());
    }

    /**
     * Where a finished piece is drawn, inside the color's triangle in the
     * middle: its place among the pieces of its color that are there (see
     * {@link FinishLayout}), so they stand side by side and never on each other.
     */
    Point2D.Double finishSpot(Piece piece) {
        int[] place = finishPlace(piece);
        return FinishLayout.spot(piece.color(), place[0], place[1], n);
    }

    /**
     * Which place a piece takes in the finish and how many share it: the
     * pieces of its color that are there (or arriving, like this one) in the
     * order of their numbers.
     */
    private int[] finishPlace(Piece piece) {
        int index = 0;
        int count = 1;
        for (Player p : game.players()) {
            for (Piece other : p.pieces()) {
                if (other == piece || other.color() != piece.color() || shown.get(other) != board.finishIndex()
                        || other == walking) {
                    continue;
                }
                count++;
                if (other.number() < piece.number()) {
                    index++;
                }
            }
        }
        return new int[]{index, count};
    }

    /**
     * Where a piece is drawn. If more than one piece is on the same square
     * they are moved a little apart in a circle so all of them can be seen.
     */
    Point2D.Double pointOf(Piece piece) {
        if (piece == walking && walkAt != null) {
            return walkAt;
        }
        int at = shown.get(piece);
        if (at == Piece.IN_CASTLE) {
            return castleSlot(piece.color(), piece.number());
        }
        if (at == board.finishIndex()) {
            return finishSpot(piece);
        }
        Square square = board.route(piece.color()).get(at);
        List<Piece> here = piecesOn(square);
        double cx = square.col() + 0.5;
        double cy = square.row() + 0.5;
        if (here.size() <= 1) {
            return new Point2D.Double(cx, cy);
        }
        int i = here.indexOf(piece);
        double a = -Math.PI / 4 + i * 2 * Math.PI / here.size();
        return new Point2D.Double(cx + Math.cos(a) * 0.2, cy + Math.sin(a) * 0.2);
    }

    /** Pieces on a shared square are drawn smaller, finished ones even smaller. */
    double scaleOf(Piece piece) {
        if (piece == walking) {
            return 1;
        }
        int at = shown.get(piece);
        if (at == Piece.IN_CASTLE) {
            return 1;
        }
        if (at == board.finishIndex()) {
            return FinishLayout.scale(finishPlace(piece)[1]);
        }
        return piecesOn(board.route(piece.color()).get(at)).size() > 1 ? 0.72 : 1;
    }

    /** Pieces drawn on a square right now (not the one that is moving). */
    private List<Piece> piecesOn(Square square) {
        List<Piece> result = new ArrayList<>();
        for (Player p : game.players()) {
            for (Piece piece : p.pieces()) {
                int at = shown.get(piece);
                if (piece != walking && at >= 0 && at < board.finishIndex()
                        && board.route(piece.color()).get(at) == square) {
                    result.add(piece);
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        layoutBoard();
        if (shake > 0) {
            // smooth shake that dies out, not a random jitter
            double st = time() * 60;
            g.translate(Math.sin(st * 1.7) * shake * cell * 0.7, Math.sin(st * 2.3) * shake * cell * 0.5);
        }
        double scale = g.getTransform().getScaleX();
        deviceScale = scale;
        if (cache == null || cacheW != getWidth() || cacheH != getHeight() || cacheScale != scale) {
            cache = renderBoard(scale);
            cacheW = getWidth();
            cacheH = getHeight();
            cacheScale = scale;
        }

        Graphics2D gb = (Graphics2D) g.create();
        if (intro < 1) {
            // grow from 94% and open a circle from the middle
            double cx = getWidth() / 2.0;
            double cy = getHeight() / 2.0;
            double s = 0.94 + 0.06 * intro;
            gb.translate(cx, cy);
            gb.scale(s, s);
            gb.translate(-cx, -cy);
            double r = Math.hypot(getWidth(), getHeight()) * 0.6 * intro;
            gb.clip(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            gb.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, intro * 1.5)));
        }
        gb.drawImage(cache, 0, 0, getWidth(), getHeight(), null);
        gb.dispose();

        paintAmbient(g);
        paintBlocks(g);
        paintHighlights(g);
        paintTrail(g);
        paintPieces(g);
        paintCapture(g);
        paintSparks(g);
        paintToast(g);
        paintTip(g);
        g.dispose();
    }

    /** A small dark label above the square under the mouse: what the square does. */
    private void paintTip(Graphics2D g) {
        if (tipSquare == null || walking != null) {
            return;
        }
        String title = SquareGuide.title(tipSquare);
        String text = SquareGuide.text(tipSquare);
        if (game.isBlockedFor(tipSquare, game.currentPlayer().color())) {
            text = "Double Block: you can't land here or pass it";
        }
        java.awt.Font titleFont = Theme.ui(700, 13f);
        java.awt.Font textFont = Theme.ui(500, 12.5f);
        int w = Math.max(g.getFontMetrics(titleFont).stringWidth(title), g.getFontMetrics(textFont).stringWidth(text)) + 24;
        int h = 46;
        double sx = px(tipSquare.col()) + cell / 2;
        double sy = py(tipSquare.row());
        int x = (int) Math.max(4, Math.min(getWidth() - w - 4, sx - w / 2.0));
        int y = (int) (sy - h - 6);
        if (y < 4) {
            y = (int) (sy + cell + 6);
        }
        g.setColor(new Color(6, 23, 27, 235));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        g.setColor(Theme.LINE_STRONG);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 12, 12));
        g.setFont(titleFont);
        g.setColor(Theme.CHALK);
        g.drawString(title, x + 12, y + 19);
        g.setFont(textFont);
        g.setColor(Theme.CHALK_DIM);
        g.drawString(text, x + 12, y + 36);
    }

    /**
     * A Double Block (P-MOV-6) gets a thick ring in its color round the
     * square, so players see where they can't land or pass.
     */
    private void paintBlocks(Graphics2D g) {
        for (Square square : board.track()) {
            List<Piece> here = piecesOn(square);
            for (PlayerColor color : PlayerColor.values()) {
                if (here.stream().filter(p -> p.color() == color).count() >= 2) {
                    double pad = cell * 0.02;
                    g.setColor(Theme.playerDeep(color));
                    g.setStroke(new BasicStroke((float) (cell * 0.09)));
                    g.draw(new RoundRectangle2D.Double(px(square.col()) + pad, py(square.row()) + pad,
                            cell - pad * 2, cell - pad * 2, cell * 0.3, cell * 0.3));
                }
            }
        }
    }

    /** Draws everything that doesn't move into an image (at screen resolution, so it stays sharp). */
    private BufferedImage renderBoard(double scale) {
        int w = (int) Math.ceil(getWidth() * scale);
        int h = (int) Math.ceil(getHeight() * scale);
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(img.getGraphics());
        g.scale(scale, scale);
        paintSlab(g);
        for (PlayerColor c : PlayerColor.values()) {
            paintCastle(g, c);
        }
        for (Square sq : board.squares()) {
            paintSquare(g, sq);
        }
        paintCenter(g);
        g.dispose();
        return img;
    }

    /** The cream board under everything, with a soft shadow. */
    private void paintSlab(Graphics2D g) {
        double m = cell * 0.32;
        double x = px(0) - m;
        double y = py(0) - m;
        double s = cell * n + m * 2;
        for (int i = 8; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 14));
            double spread = i * cell * 0.09;
            g.fill(new RoundRectangle2D.Double(x - spread * 0.6, y - spread * 0.2 + cell * 0.25, s + spread * 1.2,
                    s + spread * 1.2, cell * 1.2 + spread, cell * 1.2 + spread));
        }
        // the side of the board, seen a little from above
        double thick = cell * 0.2;
        g.setPaint(new GradientPaint((float) x, 0, new Color(0x8E8168), (float) (x + s), 0, new Color(0x6F644F)));
        g.fill(new RoundRectangle2D.Double(x, y + thick, s, s, cell * 1.1, cell * 1.1));
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 1, y + thick - 1, s - 2, s, cell * 1.1, cell * 1.1));
        RoundRectangle2D slab = new RoundRectangle2D.Double(x, y, s, s, cell * 1.1, cell * 1.1);
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(Theme.SLAB, Color.WHITE, 0.35f), (float) x,
                (float) (y + s), Theme.mix(Theme.SLAB, Theme.SLAB_EDGE, 0.5f)));
        g.fill(slab);
        g.setColor(Theme.alpha(Color.WHITE, 0.7f));
        g.setStroke(new BasicStroke((float) (cell * 0.04)));
        g.draw(new RoundRectangle2D.Double(x + cell * 0.04, y + cell * 0.04, s - cell * 0.08, s - cell * 0.08, cell, cell));
        g.setColor(Theme.alpha(Theme.SLAB_EDGE, 0.8f));
        g.setStroke(new BasicStroke(1f));
        g.draw(slab);

        // fine grain and a soft light from the top left, so the board looks like a real surface
        Graphics2D gs = (Graphics2D) g.create();
        gs.clip(slab);
        Random grain = new Random(11);
        for (int i = 0; i < 900; i++) {
            double gx = x + grain.nextDouble() * s;
            double gy = y + grain.nextDouble() * s;
            double gr = cell * (0.015 + grain.nextDouble() * 0.03);
            gs.setColor(grain.nextBoolean() ? new Color(120, 98, 60, 16) : new Color(255, 255, 255, 46));
            gs.fill(new Ellipse2D.Double(gx, gy, gr, gr));
        }
        gs.setPaint(new RadialGradientPaint(new Point2D.Double(x + s * 0.22, y + s * 0.16), (float) (s * 0.95),
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(255, 255, 255, 70), new Color(255, 255, 255, 0), new Color(90, 70, 40, 44)}));
        gs.fill(slab);
        // darker line inside the bottom edge: the board has some thickness
        gs.setColor(new Color(110, 90, 60, 70));
        gs.setStroke(new BasicStroke((float) (cell * 0.1)));
        gs.draw(new RoundRectangle2D.Double(x, y - cell * 0.07, s, s, cell * 1.1, cell * 1.1));
        gs.dispose();
    }

    /** A 6x6 castle in the player's corner (inside the outer rings) with 4 round places for the pieces. */
    private void paintCastle(Graphics2D g, PlayerColor color) {
        Point2D.Double a = rot(off, off, color.quadrant());
        Point2D.Double b = rot(off + 6, off + 6, color.quadrant());
        double inset = 0.1;
        double x = px(Math.min(a.x, b.x) + inset);
        double y = py(Math.min(a.y, b.y) + inset);
        double s = cell * (6 - inset * 2);
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);
        // raised plate: soft shadow, dark side, then the top
        g.setColor(new Color(60, 40, 10, 40));
        g.fill(new RoundRectangle2D.Double(x - cell * 0.03, y + cell * 0.12, s + cell * 0.12, s + cell * 0.04, cell * 0.95, cell * 0.95));
        g.setColor(Theme.mix(deep, Color.BLACK, 0.3f));
        g.fill(new RoundRectangle2D.Double(x, y + cell * 0.09, s, s, cell * 0.9, cell * 0.9));
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(base, Color.WHITE, 0.12f), (float) (x + s),
                (float) (y + s), deep));
        g.fill(new RoundRectangle2D.Double(x, y, s, s, cell * 0.9, cell * 0.9));
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke((float) (cell * 0.03)));
        g.draw(new RoundRectangle2D.Double(x + cell * 0.05, y + cell * 0.05, s - cell * 0.1, s - cell * 0.1,
                cell * 0.8, cell * 0.8));
        // glossy band over the top of the castle
        Graphics2D gc = (Graphics2D) g.create();
        gc.clip(new RoundRectangle2D.Double(x, y, s, s, cell * 0.9, cell * 0.9));
        gc.setPaint(new GradientPaint((float) x, (float) y, new Color(255, 255, 255, 80), (float) x,
                (float) (y + s * 0.43), new Color(255, 255, 255, 0)));
        gc.fill(new Ellipse2D.Double(x - s * 0.3, y - s * 0.62, s * 1.6, s * 1.05));
        gc.setColor(new Color(0, 0, 0, 34));
        gc.setStroke(new BasicStroke((float) (cell * 0.12)));
        gc.draw(new RoundRectangle2D.Double(x, y - cell * 0.08, s, s, cell * 0.9, cell * 0.9));
        gc.dispose();

        double yi = cell * 0.9;
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new RoundRectangle2D.Double(x + yi, y + yi + cell * 0.06, s - yi * 2, s - yi * 2, cell * 0.8, cell * 0.8));
        g.setPaint(new GradientPaint((float) x, (float) (y + yi), Theme.TILE, (float) x, (float) (y + s - yi),
                Theme.mix(Theme.TILE, Theme.SLAB, 0.6f)));
        g.fill(new RoundRectangle2D.Double(x + yi, y + yi, s - yi * 2, s - yi * 2, cell * 0.8, cell * 0.8));

        for (int i = 0; i < 4; i++) {
            Point2D.Double p = castleSlot(color, i);
            double r = cell * 0.5;
            g.setColor(Theme.alpha(deep, 0.16f));
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r + cell * 0.04, r * 2, r * 2));
            // a shallow pit: darker at the top, lighter at the bottom
            g.setPaint(new GradientPaint(0, (float) (py(p.y) - r), Theme.mix(Theme.playerLight(color), deep, 0.22f), 0,
                    (float) (py(p.y) + r), Theme.mix(Theme.playerLight(color), Color.WHITE, 0.4f)));
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
            g.setColor(Theme.alpha(deep, 0.35f));
            g.setStroke(new BasicStroke((float) (cell * 0.04)));
            g.draw(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
        }
    }

    /**
     * One square. Special squares get a symbol and not only a color, so
     * color-blind players can tell them apart (P-BRD-6): # start, star safe,
     * arrow for the turn into the home column, ? with 1-3 dots for questions
     * and a gift for surprises.
     */
    private void paintSquare(Graphics2D g, Square sq) {
        double pad = cell * 0.055;
        double x = px(sq.col()) + pad;
        double y = py(sq.row()) + pad;
        double s = cell - pad * 2;
        double arc = cell * 0.26;
        Color fill = switch (sq.type()) {
            case START -> Theme.player(sq.owner());
            case HOME -> Theme.mix(Theme.player(sq.owner()), Color.WHITE, 0.08f);
            case ARROW -> Theme.playerLight(sq.owner());
            case QUESTION -> questionColor(sq.questionLevel());
            case SURPRISE -> SURPRISE_FILL;
            default -> Theme.TILE;
        };
        // darker copy a bit lower, so the square looks pressed into the board
        g.setColor(Theme.mix(fill, Color.BLACK, 0.16f));
        g.fill(new RoundRectangle2D.Double(x, y + cell * 0.035, s, s, arc, arc));
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.mix(fill, Color.WHITE, 0.18f), (float) x,
                (float) (y + s), fill));
        RoundRectangle2D tile = new RoundRectangle2D.Double(x, y, s, s, arc, arc);
        g.fill(tile);
        // glossy top and a soft shade at the bottom, like an enamel tile
        boolean plain = sq.owner() == null && sq.type() != SquareType.QUESTION && sq.type() != SquareType.SURPRISE;
        g.setPaint(new GradientPaint(0, (float) (y + s * 0.5), new Color(40, 30, 10, 0), 0, (float) (y + s),
                new Color(40, 30, 10, plain ? 20 : 44)));
        g.fill(tile);
        g.setPaint(new GradientPaint(0, (float) y, new Color(255, 255, 255, 96), 0, (float) (y + s * 0.5),
                new Color(255, 255, 255, 6)));
        g.fill(new RoundRectangle2D.Double(x + s * 0.07, y + s * 0.06, s * 0.86, s * 0.42, arc * 0.75, arc * 0.75));
        if (sq.owner() == null && sq.type() != SquareType.QUESTION && sq.type() != SquareType.SURPRISE) {
            g.setColor(Theme.TILE_LINE);
            g.setStroke(new BasicStroke(1f));
            g.draw(tile);
        }

        double is = s * 0.62;
        double ix = x + (s - is) / 2;
        double iy = y + (s - is) / 2;
        switch (sq.type()) {
            case SAFE -> {
                GeneralPath star = Icons.star(x + s / 2, y + s / 2 + s * 0.02, s * 0.36, s * 0.16);
                g.setColor(new Color(0xF6C54B));
                g.fill(star);
                g.setColor(new Color(0xA77A12));
                g.setStroke(new BasicStroke((float) (cell * 0.035), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(star);
            }
            case START -> Icons.draw(g, Icon.HASH, ix, iy, is, Color.WHITE);
            case ARROW -> {
                // the arrow points into the color's home column
                Graphics2D ga = (Graphics2D) g.create();
                ga.rotate(sq.owner().quadrant() * Math.PI / 2, x + s / 2, y + s / 2);
                Icons.draw(ga, Icon.ARROW, ix, iy, is, Theme.playerDeep(sq.owner()));
                ga.dispose();
            }
            case HOME -> {
                g.setColor(Theme.alpha(Color.WHITE, 0.35f));
                g.fill(new Ellipse2D.Double(x + s * 0.4, y + s * 0.4, s * 0.2, s * 0.2));
            }
            case QUESTION -> {
                // "?" and one dot per step (1 easy, 2 medium, 3 hard), so the level doesn't depend on color only
                double qs = s * 0.56;
                Icons.draw(g, Icon.QUESTION, x + (s - qs) / 2, y + s * 0.08, qs, Color.WHITE);
                int dots = sq.questionLevel().steps();
                double d = s * 0.11;
                double gap = s * 0.06;
                double startX = x + (s - dots * d - (dots - 1) * gap) / 2;
                g.setColor(Theme.alpha(Color.WHITE, 0.9f));
                for (int i = 0; i < dots; i++) {
                    g.fill(new Ellipse2D.Double(startX + i * (d + gap), y + s * 0.74, d, d));
                }
            }
            // the gift on a surprise square moves, so it is drawn in paintAmbient
            default -> { }
        }
    }

    /** Question squares use the level colors: green easy, yellow medium, red hard (P-QUE-1). */
    static Color questionColor(QuestionLevel level) {
        return Theme.level(level);
    }

    /** The finish in the middle: four triangles in the player colors and a crown. */
    private void paintCenter(Graphics2D g) {
        double mid = n / 2.0;
        for (PlayerColor color : PlayerColor.values()) {
            Point2D.Double a = rot(off + 6, off + 6, color.quadrant());
            Point2D.Double b = rot(off + 6, off + 9, color.quadrant());
            GeneralPath tri = new GeneralPath();
            tri.moveTo(px(a.x), py(a.y));
            tri.lineTo(px(b.x), py(b.y));
            tri.lineTo(px(mid), py(mid));
            tri.closePath();
            Color base = Theme.player(color);
            g.setPaint(new GradientPaint((float) px((a.x + b.x) / 2), (float) py((a.y + b.y) / 2),
                    Theme.mix(base, Color.WHITE, 0.15f), (float) px(mid), (float) py(mid), Theme.playerDeep(color)));
            g.fill(tri);
            g.setColor(Theme.alpha(Color.WHITE, 0.6f));
            g.setStroke(new BasicStroke((float) (cell * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(tri);
        }
        double r = cell * 0.42;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px(mid) - r * 0.3, py(mid) - r * 0.3), (float) (r * 1.4),
                new float[]{0, 1}, new Color[]{Color.WHITE, Theme.SLAB}));
        g.fill(new Ellipse2D.Double(px(mid) - r, py(mid) - r, r * 2, r * 2));
        Icons.draw(g, Icon.CROWN, px(mid) - r * 0.62, py(mid) - r * 0.66, r * 1.24, new Color(0xC8952A));
        g.setColor(Theme.alpha(new Color(0xC8952A), 0.55f));
        g.setStroke(new BasicStroke((float) (cell * 0.035)));
        g.draw(new Ellipse2D.Double(px(mid) - r, py(mid) - r, r * 2, r * 2));
    }

    /**
     * A pulsing ring around every piece that can move. When the mouse is on
     * one of them, dots show the way and a dashed ring shows where it will
     * land, so the player sees the result before clicking.
     */
    private void paintHighlights(Graphics2D g) {
        if (movable.isEmpty() || walking != null) {
            return;
        }
        double t = (System.nanoTime() - born) / 1e9;
        double beat = 0.5 + 0.5 * Math.sin(t * 5);
        for (Piece piece : movable.keySet()) {
            Point2D.Double p = pointOf(piece);
            double r = cell * (0.42 + 0.06 * beat) * scaleOf(piece);
            Color c = Theme.player(piece.color());
            g.setColor(Theme.alpha(c, 0.25f + 0.2f * (float) beat));
            g.fill(new Ellipse2D.Double(px(p.x) - r * 1.25, py(p.y) - r * 1.25, r * 2.5, r * 2.5));
            g.setColor(Theme.alpha(Color.WHITE, 0.95f));
            g.setStroke(new BasicStroke((float) (cell * 0.06)));
            g.draw(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
        }

        Move move = hovered == null ? null : movable.get(hovered);
        if (move == null) {
            return;
        }
        PlayerColor color = hovered.color();
        g.setColor(Theme.alpha(Theme.playerDeep(color), 0.85f));
        int first = move.isEnter() ? 0 : move.from() + 1;
        for (int i = first; i < move.to(); i++) {
            Point2D.Double p = routePoint(hovered, i);
            double r = cell * 0.09;
            g.fill(new Ellipse2D.Double(px(p.x) - r, py(p.y) - r, r * 2, r * 2));
        }
        Point2D.Double dest = routePoint(hovered, move.to());
        double r = cell * 0.36;
        g.setStroke(new BasicStroke((float) (cell * 0.07), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                new float[]{(float) (cell * 0.12), (float) (cell * 0.12)}, (float) (t * cell)));
        g.setColor(Theme.player(color));
        g.draw(new Ellipse2D.Double(px(dest.x) - r, py(dest.y) - r, r * 2, r * 2));
    }

    private void paintCapture(Graphics2D g) {
        if (captureAt == null) {
            return;
        }
        double x = px(captureAt.x);
        double y = py(captureAt.y);
        // a white flash first, then the ring
        double flash = cell * (0.6 + captureT * 0.9);
        float fa = (float) Math.pow(1 - captureT, 2.4);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) flash, new float[]{0f, 0.45f, 1f},
                new Color[]{Theme.alpha(Color.WHITE, 0.9f * fa), Theme.alpha(captureColor, 0.45f * fa),
                        Theme.alpha(captureColor, 0f)}));
        g.fill(new Ellipse2D.Double(x - flash, y - flash, flash * 2, flash * 2));
        double r = cell * (0.4 + captureT * 0.9);
        g.setColor(Theme.alpha(captureColor, (float) (1 - captureT)));
        g.setStroke(new BasicStroke((float) (cell * 0.12 * (1 - captureT) + 1)));
        g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
    }

    private void paintToast(Graphics2D g0) {
        double age = time() - toastAt;
        if (toastText == null || age >= TOAST_TIME) {
            return;
        }
        // drops in with a small overshoot, stays, then fades
        double in = Anim.reducedMotion() ? 1 : Anim.Ease.OUT_BACK.apply(Anim.clamp01(age / 0.3));
        float out = (float) Anim.clamp01((TOAST_TIME - age) / 0.35);
        Graphics2D g = (Graphics2D) g0.create();
        java.awt.Font font = Theme.ui(700, 16f);
        java.awt.FontMetrics fm = g.getFontMetrics(font);
        double w = fm.stringWidth(toastText) + 58;
        double h = 42;
        double x = (getWidth() - w) / 2;
        double y = py(0) + cell * 0.3 - (1 - in) * 30;
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, out * (float) Anim.clamp01(age / 0.12)));
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new RoundRectangle2D.Double(x - 2, y + 4, w + 4, h, h, h));
        g.setColor(new Color(6, 23, 27, 240));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, h, h));
        g.setColor(Theme.alpha(toastColor, 0.9f));
        g.setStroke(new BasicStroke(2f));
        g.draw(new RoundRectangle2D.Double(x + 1, y + 1, w - 2, h - 2, h - 2, h - 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x + 24, y + h / 2), 14f, new float[]{0f, 1f},
                new Color[]{Theme.mix(toastColor, Color.WHITE, 0.5f), toastColor}));
        g.fill(new Ellipse2D.Double(x + 15, y + h / 2 - 8, 16, 16));
        g.setFont(font);
        g.setColor(Theme.CHALK);
        g.drawString(toastText, (float) (x + 42), (float) (y + (h - fm.getHeight()) / 2 + fm.getAscent()));
        g.dispose();
    }

    /** Idle effects on the special squares and the glow round the current player's castle. */
    private void paintAmbient(Graphics2D g0) {
        boolean live = lively();
        double t = time();
        float in = (float) Anim.clamp01(intro * 2 - 1);
        if (in <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        if (in < 1) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, in));
        }
        if (turn != null) {
            paintCastleGlow(g, turn, live ? t : 0.65);
        }
        double pad = cell * 0.055;
        double s = cell - pad * 2;
        double arc = cell * 0.26;
        for (Square sq : specials) {
            double x = px(sq.col()) + pad;
            double y = py(sq.row()) + pad;
            // every square has its own rhythm
            double phase = ((sq.row() * 31 + sq.col() * 17) % 23) / 23.0;
            switch (sq.type()) {
                case SAFE -> {
                    if (live) {
                        paintTwinkle(g, x + s / 2, y + s / 2, s, t, phase);
                    }
                }
                case QUESTION -> {
                    if (live) {
                        double u = frac(t / 2.6 + phase);
                        Color c = questionColor(sq.questionLevel());
                        double grow = cell * 0.17 * u;
                        g.setColor(Theme.alpha(c, (float) (0.6 * (1 - u) * (1 - u))));
                        g.setStroke(new BasicStroke((float) (cell * 0.055)));
                        g.draw(new RoundRectangle2D.Double(x - grow, y - grow, s + grow * 2, s + grow * 2,
                                arc + grow * 2, arc + grow * 2));
                        g.setColor(Theme.alpha(Color.WHITE, (float) (0.16 * (0.5 + 0.5 * Math.cos(u * Math.PI * 2)))));
                        g.fill(new RoundRectangle2D.Double(x, y, s, s, arc, arc));
                    }
                }
                case SURPRISE -> {
                    double is = s * 0.62;
                    Graphics2D gg = (Graphics2D) g.create();
                    if (live) {
                        // quick wiggle, then a rest
                        double u = frac(t / 2.8 + phase);
                        double wiggle = u < 0.35 ? Math.sin(u / 0.35 * Math.PI * 4) * (1 - u / 0.35) * 0.3 : 0;
                        double size = 1 + (u < 0.35 ? Math.sin(u / 0.35 * Math.PI) * 0.1 : 0);
                        gg.translate(x + s / 2, y + s * 0.62);
                        gg.rotate(wiggle);
                        gg.scale(size, size);
                        gg.translate(-(x + s / 2), -(y + s * 0.62));
                    }
                    Icons.draw(gg, Icon.GIFT, x + (s - is) / 2, y + (s - is) / 2, is, Color.WHITE);
                    gg.dispose();
                    double u = frac(t / 3.3 + phase * 2);
                    if (live && u < 0.28) {
                        // a band of light runs over the tile
                        double k = u / 0.28;
                        Graphics2D gl = (Graphics2D) g.create();
                        gl.clip(new RoundRectangle2D.Double(x, y, s, s, arc, arc));
                        double bx = x - s * 0.6 + k * s * 1.9;
                        GeneralPath band = Icons.poly(bx, y + s, bx + s * 0.42, y, bx + s * 0.66, y, bx + s * 0.24, y + s);
                        gl.setColor(Theme.alpha(Color.WHITE, (float) (0.34 * Math.sin(k * Math.PI))));
                        gl.fill(band);
                        gl.dispose();
                    }
                }
                default -> { }
            }
        }
        g.dispose();
    }

    /** A soft halo behind a safe star and two small sparkles that come and go. */
    private void paintTwinkle(Graphics2D g, double cx, double cy, double s, double t, double phase) {
        double u = frac(t / 3.4 + phase);
        double glow = 0.5 + 0.5 * Math.sin(u * Math.PI * 2);
        double hr = s * (0.44 + 0.06 * glow);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) hr, new float[]{0f, 1f},
                new Color[]{new Color(255, 205, 80, (int) (40 + 70 * glow)), new Color(255, 205, 80, 0)}));
        g.fill(new Ellipse2D.Double(cx - hr, cy - hr, hr * 2, hr * 2));
        twinkle(g, cx + s * 0.22, cy - s * 0.24, s * 0.26, u / 0.24);
        twinkle(g, cx - s * 0.26, cy + s * 0.2, s * 0.18, frac(u + 0.45) / 0.2);
    }

    private void twinkle(Graphics2D g, double x, double y, double size, double k) {
        if (k >= 1) {
            return;
        }
        double grow = Math.sin(k * Math.PI);
        GeneralPath shape = sparkle(x, y, size * grow, k * 1.2);
        g.setColor(Theme.alpha(new Color(0xF5B81F), (float) Math.min(1, grow * 1.4)));
        g.fill(shape);
        g.setColor(Theme.alpha(Color.WHITE, (float) (0.9 * grow)));
        g.fill(sparkle(x, y, size * grow * 0.5, k * 1.2));
    }

    /** The castle of the player whose turn it is slowly glows brighter and dimmer. */
    private void paintCastleGlow(Graphics2D g, PlayerColor color, double t) {
        Point2D.Double a = rot(off, off, color.quadrant());
        Point2D.Double b = rot(off + 6, off + 6, color.quadrant());
        double inset = 0.1;
        double x = px(Math.min(a.x, b.x) + inset);
        double y = py(Math.min(a.y, b.y) + inset);
        double s = cell * (6 - inset * 2);
        double beat = 0.5 + 0.5 * Math.sin(t * 2.4);
        Color c = Theme.player(color);
        for (int i = 0; i < 5; i++) {
            double grow = cell * (0.03 + i * 0.07 + beat * 0.025 * i);
            g.setColor(Theme.alpha(c, (float) ((0.62 - i * 0.13) * (0.35 + 0.65 * beat))));
            g.setStroke(new BasicStroke((float) (cell * 0.08)));
            g.draw(new RoundRectangle2D.Double(x - grow, y - grow, s + grow * 2, s + grow * 2, cell * 0.9 + grow * 2,
                    cell * 0.9 + grow * 2));
        }
    }

    /** The glowing tail behind a piece that is moving. */
    private void paintTrail(Graphics2D g) {
        if (trail.isEmpty()) {
            return;
        }
        double t = time();
        Color c = Theme.mix(trailColor, Color.WHITE, 0.3f);
        for (double[] p : trail) {
            double k = 1 - (t - p[2]) / TRAIL_TIME;
            if (k <= 0) {
                continue;
            }
            double r = cell * 0.3 * (0.3 + 0.7 * k);
            g.setColor(Theme.alpha(c, (float) (0.2 * k * k)));
            g.fill(new Ellipse2D.Double(px(p[0]) - r, py(p[1]) - cell * 0.3 - r, r * 2, r * 2));
        }
    }

    private void paintSparks(Graphics2D g) {
        for (Spark s : sparks) {
            double k = s.age / s.life;
            double x = px(s.x);
            double y = py(s.y);
            switch (s.kind) {
                case Spark.DOT -> {
                    double r = cell * s.size * (1 - 0.5 * k) / 2;
                    g.setColor(Theme.alpha(s.color, (float) (1 - k * k)));
                    g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
                }
                case Spark.STAR -> {
                    double r = cell * s.size * (1 - 0.6 * k);
                    // soft glow under the sparkle
                    g.setColor(Theme.alpha(s.color, (float) (0.22 * (1 - k))));
                    g.fill(new Ellipse2D.Double(x - r * 0.9, y - r * 0.9, r * 1.8, r * 1.8));
                    g.setColor(Theme.alpha(s.color, (float) (1 - k * k)));
                    g.fill(sparkle(x, y, r, s.rot));
                }
                case Spark.DUST -> {
                    double r = cell * s.size * (0.6 + 1.3 * k) / 2;
                    g.setColor(Theme.alpha(s.color, (float) (0.5 * (1 - k))));
                    g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
                }
                default -> {
                    double e = Anim.Ease.OUT_CUBIC.apply(k);
                    double r = cell * (0.3 + s.size / 2 * e);
                    g.setColor(Theme.alpha(s.color, (float) (0.9 * (1 - k))));
                    g.setStroke(new BasicStroke((float) (cell * 0.16 * (1 - k) + 0.6)));
                    g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
                    g.setColor(Theme.alpha(Color.WHITE, (float) (0.6 * (1 - k))));
                    g.setStroke(new BasicStroke((float) (cell * 0.05 * (1 - k) + 0.4)));
                    g.draw(new Ellipse2D.Double(x - r * 0.72, y - r * 0.72, r * 1.44, r * 1.44));
                }
            }
        }
    }

    /** A four-point sparkle with thin arms. */
    private static GeneralPath sparkle(double cx, double cy, double r, double angle) {
        GeneralPath p = new GeneralPath();
        p.moveTo(cx + Math.cos(angle) * r, cy + Math.sin(angle) * r);
        for (int i = 1; i <= 4; i++) {
            double a = angle + i * Math.PI / 2;
            p.quadTo(cx, cy, cx + Math.cos(a) * r, cy + Math.sin(a) * r);
        }
        p.closePath();
        return p;
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    /** Goes from 0 to 1 like a ball that falls and bounces a few times. */
    private static double bounce(double t) {
        double n = 7.5625;
        double d = 2.75;
        if (t < 1 / d) {
            return n * t * t;
        }
        if (t < 2 / d) {
            t -= 1.5 / d;
            return n * t * t + 0.75;
        }
        if (t < 2.5 / d) {
            t -= 2.25 / d;
            return n * t * t + 0.9375;
        }
        t -= 2.625 / d;
        return n * t * t + 0.984375;
    }

    private void paintPieces(Graphics2D g) {
        List<Piece> all = new ArrayList<>();
        for (Player p : game.players()) {
            all.addAll(p.pieces());
        }
        // draw from top to bottom so lower pieces overlap the ones above them
        // the moving piece last, so it is on top
        all.sort(Comparator.comparingDouble(p -> p == walking ? Double.MAX_VALUE : pointOf(p).y));
        double t = time();
        boolean eager = !movable.isEmpty() && walking == null && !Anim.reducedMotion();
        for (Piece piece : all) {
            Point2D.Double p = pointOf(piece);
            double lift = piece == walking ? hop * cell : 0;
            double grow = piece == hovered && movable.containsKey(piece) ? 1.08 : 1;
            double d = cell * PIECE_SIZE * scaleOf(piece) * grow;
            float alpha = (float) intro;
            if (drop < 1) {
                double ti = Anim.clamp01((drop * 1500 - 300 - dropOrder.get(piece) * 45) / 420.0);
                lift += (1 - bounce(ti)) * cell * 1.8;
                alpha = (float) Math.min(1, ti * 4);
            }
            if (eager && movable.containsKey(piece)) {
                // pieces that can move hop a little on the spot
                lift += cell * 0.1 * Math.abs(Math.sin(t * 4.4));
            }
            Graphics2D gp = g;
            double a = (t - landedAt) / 0.36;
            if (piece == landed && a < 1) {
                // wide and flat on landing, then back to normal
                double k = Math.exp(-3.5 * a) * Math.cos(a * Math.PI * 2.5) * 0.24;
                double bx = px(p.x);
                double by = py(p.y) + d * 0.2;
                gp = (Graphics2D) g.create();
                gp.translate(bx, by);
                gp.scale(1 + k, 1 - k);
                gp.translate(-bx, -by);
            }
            paintPawn(gp, piece.color(), px(p.x), py(p.y), d, alpha, lift, deviceScale);
            if (gp != g) {
                gp.dispose();
            }
        }
    }

    /**
     * A standing 3D pawn on the square at (cx, cy). The shadow stays on the
     * board when the pawn is lifted, and gets smaller and lighter.
     *
     * @param d      size of the piece (about one square)
     * @param pixels screen pixels per unit of g, so the picture is sharp on HiDPI screens
     */
    static void paintPawn(Graphics2D g0, PlayerColor color, double cx, double cy, double d, float alpha, double lift,
                          double pixels) {
        if (alpha <= 0 || d <= 0.5) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1, alpha)));
        double foot = d * 0.5;
        double fy = cy + d * 0.2;
        double near = 1 / (1 + lift / d * 0.9);
        // long soft shadow away from the light, and a dark one right under the foot
        double sw = foot * (1.2 + 0.5 * near);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx + foot * 0.5, fy + foot * 0.22), (float) sw,
                new float[]{0f, 0.5f, 1f}, new Color[]{new Color(20, 12, 0, (int) (96 * near)),
                        new Color(20, 12, 0, (int) (40 * near)), new Color(20, 12, 0, 0)}));
        g.fill(new Ellipse2D.Double(cx + foot * 0.5 - sw, fy + foot * 0.22 - sw * 0.5, sw * 2, sw));
        g.setColor(new Color(10, 6, 0, (int) (70 * near)));
        g.fill(new Ellipse2D.Double(cx - foot * 0.98, fy - foot * 0.52, foot * 1.96, foot * 1.16));

        Piece3D.Sprite sprite = Piece3D.pawn(Theme.player(color), (int) Math.round(foot * pixels));
        Piece3D.draw(g, sprite, cx, fy - lift, foot);
        g.dispose();
    }

    /** A flat round token with a shadow, a light spot and a ring. Used in the side panel and the key. */
    static void paintToken(Graphics2D g0, PlayerColor color, double cx, double cy, double d, float alpha) {
        if (alpha <= 0 || d <= 0.5) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1, alpha)));
        Color base = Theme.player(color);
        Color deep = Theme.playerDeep(color);

        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - d * 0.5, cy - d * 0.18 + d * 0.28, d, d * 0.42));

        double r = d / 2;
        g.translate(cx, cy - d * 0.08);
        // the side of the piece
        g.setPaint(new GradientPaint(0, (float) -r, deep, 0, (float) (r + d * 0.1), Theme.mix(deep, Color.BLACK, 0.35f)));
        g.fill(new Ellipse2D.Double(-r, -r + d * 0.1, d, d));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-r * 0.35, -r * 0.45), (float) (r * 1.6),
                new float[]{0f, 0.55f, 1f}, new Color[]{Theme.mix(base, Color.WHITE, 0.45f), base, deep}));
        g.fill(new Ellipse2D.Double(-r, -r, d, d));
        // light on the edge: bright top left, a thin line bottom right
        double e = r - d * 0.025;
        g.setStroke(new BasicStroke((float) (d * 0.045), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Color.WHITE, 0.5f));
        g.draw(new Arc2D.Double(-e, -e, e * 2, e * 2, 100, 70, Arc2D.OPEN));
        g.setColor(Theme.alpha(Theme.mix(base, Color.WHITE, 0.6f), 0.5f));
        g.draw(new Arc2D.Double(-e, -e, e * 2, e * 2, -75, 60, Arc2D.OPEN));

        double ir = r * 0.58;
        g.setColor(Theme.alpha(Color.WHITE, 0.92f));
        g.setStroke(new BasicStroke((float) (d * 0.07)));
        g.draw(new Ellipse2D.Double(-ir, -ir, ir * 2, ir * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-ir * 0.3, -ir * 0.3), (float) (ir * 1.3),
                new float[]{0f, 1f}, new Color[]{Theme.mix(base, Color.WHITE, 0.3f), Theme.mix(base, deep, 0.3f)}));
        g.fill(new Ellipse2D.Double(-ir * 0.8, -ir * 0.8, ir * 1.6, ir * 1.6));
        // gloss over the top half and a small bright dot
        g.setPaint(new GradientPaint(0, (float) (-r * 0.84), new Color(255, 255, 255, 150), 0, (float) (-r * 0.05),
                new Color(255, 255, 255, 0)));
        g.fill(new Ellipse2D.Double(-r * 0.64, -r * 0.84, r * 1.28, r * 0.8));
        g.setColor(Theme.alpha(Color.WHITE, 0.9f));
        g.fill(new Ellipse2D.Double(-r * 0.5, -r * 0.6, r * 0.2, r * 0.14));
        g.dispose();
    }

    /** One short-lived bit of an effect: a dot, a sparkle, a dust puff or a growing ring. Sizes are in squares. */
    private static final class Spark {
        static final int DOT = 0;
        static final int STAR = 1;
        static final int DUST = 2;
        static final int RING = 3;

        final int kind;
        final Color color;
        double x;
        double y;
        double vx;
        double vy;
        double gravity;
        double drag;
        double age;
        double life = 0.5;
        double size = 0.1;
        double rot;
        double spin;

        Spark(int kind, double x, double y, Color color) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.color = color;
        }
    }
}
