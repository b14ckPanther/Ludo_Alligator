package View.game;

import View.ui.Quality;
import View.ui.Settings;
import Model.Board;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionLevel;
import Model.Square;
import View.ui.Anim;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Draws the board and the pieces.
 *
 * <p>Positions are worked out in "grid units" (x = column, y = row, one
 * square = 1) and turned into pixels when painting, so the board grows and
 * shrinks with the window. The board itself doesn't change during a game, so
 * it is drawn once into an image and only the pieces are drawn every time.
 *
 * <p>This class keeps the state of the board on the screen, handles the
 * mouse and works out where things are. The drawing and the animations are
 * done by smaller helpers: {@link BoardPainter} (the board image),
 * {@link AmbientPainter} (idle effects), {@link HintPainter} (help for the
 * player), {@link PiecePainter} (the pieces), {@link BoardEffects} (sparks,
 * trail, capture flash and messages) and {@link MoveAnimator} (the moves).
 */
public final class BoardView extends JComponent {
    static final Color SURPRISE_FILL = new Color(0x8B5CF6);

    final Game game;
    final Board board;
    final int n;
    /** Rings drawn around the classic cross: 0 on Easy, 1 on Medium. */
    final int off;

    private double cell;
    private double ox;
    private double oy;
    /** From squares to pixels. The classic board is seen from above, the Damascus board at an angle. */
    private Projection projection = Projection.flat(0, 0, 1);
    /** The Damascus board and everything on it, or null for the classic board. */
    private final DamascusBoard damascus;
    /** How far the opening animation is, from 0 to 1. Read by the painters. */
    double intro = 1;
    /** How far the pieces have dropped into their places at the start, from 0 to 1. */
    double drop = 1;

    /**
     * Where each piece is drawn right now. During an animation this is
     * behind the model: the model already has the new position, the screen
     * still walks the piece there square by square.
     */
    private final Map<Piece, Integer> shown = new IdentityHashMap<>();
    /** The square under the mouse, which gets a tip. */
    Square tipSquare;
    private Consumer<Piece> onPick = p -> { };
    /** Pieces the current player can move with this roll, and where each would go (P-DIC-8). */
    Map<Piece, Move> movable = Map.of();
    Piece hovered;
    private final long born = System.nanoTime();
    /** The only timer of the board: highlights, idle effects and particles. Stops when there is nothing to show. */
    private final Timer pulse = new Timer(1000 / 40, e -> tick());
    private long lastTick;
    /** Idle effects (twinkling stars, breathing castle...) are on while the game screen is shown and not paused. */
    private boolean ambient;
    private boolean held;
    /** The player whose castle glows. */
    PlayerColor turn;

    private final BoardPainter boardPainter;
    private final AmbientPainter ambientPainter;
    private final HintPainter hints;
    private final PiecePainter pieces;
    private final BoardEffects effects;
    private final MoveAnimator moves;

    public BoardView(Game game) {
        this.game = game;
        this.board = game.board();
        this.n = board.size();
        this.off = (n - 15) / 2;
        setOpaque(false);
        for (Player p : game.players()) {
            for (Piece piece : p.pieces()) {
                shown.put(piece, piece.position());
            }
        }
        damascus = Settings.board() == Settings.Board.DAMASCUS ? new DamascusBoard(this) : null;
        boardPainter = new BoardPainter(this);
        ambientPainter = new AmbientPainter(this);
        hints = new HintPainter(this);
        pieces = new PiecePainter(this);
        effects = new BoardEffects(this);
        moves = new MoveAnimator(this, effects, pieces);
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
        effects.toast(text, color, time());
        wake();
        repaint();
    }

    /** The player whose castle glows. */
    public void setTurn(PlayerColor color) {
        turn = color;
        repaint();
    }

    boolean lively() {
        return ambient && Quality.particles();
    }

    double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    /** Starts the board timer if it is not running. */
    void wake() {
        if (!pulse.isRunning()) {
            lastTick = System.nanoTime();
            pulse.setDelay(damascus == null ? 1000 / 40 : 1000 / 62);
            pulse.start();
        }
    }

    /** While something lies over the board, the board stands still and is not painted for nothing. */
    void hold(boolean on) {
        held = on;
    }

    private void tick() {
        if (held) {
            lastTick = System.nanoTime();
            return;
        }
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastTick) / 1e9);
        lastTick = now;
        double t = time();
        effects.update(dt, t);
        if (damascus != null) {
            damascus.update(dt);
        }
        boolean busy = lively() || !movable.isEmpty() || effects.busy(t) || pieces.squashing(t)
                || damascus != null && damascus.busy();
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
        Point2D.Double on = projection.toBoard(x, y);
        int col = (int) Math.floor(on.x);
        int row = (int) Math.floor(on.y);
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
        if (damascus != null) {
            return damascus.pieceAt(x, y, shown.keySet());
        }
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

    /** Sets how fast the next moves are shown (1 = normal, 0.5 = twice as fast). */
    public void setPace(double pace) {
        moves.setPace(pace);
    }

    /**
     * Walks a piece from one route index to another, one square at a time,
     * and calls done when it has arrived.
     */
    public void animateMove(Piece piece, int from, int to, Runnable done) {
        moves.animateMove(piece, from, to, done);
    }

    /**
     * Short effect where a capture happened: a ring in the attacker's color
     * grows and fades, and the board shakes a little.
     */
    public void animateCapture(Piece attacker, Piece victim, Runnable done) {
        moves.animateCapture(attacker, victim, done);
    }

    /** Short opening animation: the board grows in from the middle. */
    public void playIntro() {
        Anim.run(damascus == null ? 900 : 1500, Anim.Ease.OUT_CUBIC, t -> {
            intro = t;
            repaint();
            if (damascus != null && getParent() != null) {
                getParent().repaint(); // the whole courtyard comes out of the dark
            }
        });
        // the pieces drop into their places one after the other
        Anim.run(1500, Anim.Ease.LINEAR, t -> {
            drop = t;
            repaint();
        });
    }

    // ------------------------------------------------------------------ positions

    /** The piece that is moving right now, or null. */
    Piece walking() {
        return moves.walking();
    }

    /** How high the moving piece is in the air, in squares. */
    double hop() {
        return moves.hop();
    }

    /** How far a thrown piece has turned over, in full turns. */
    double spin() {
        return moves.spin();
    }

    /** Puts a piece on this route index on the screen. */
    void show(Piece piece, int at) {
        shown.put(piece, at);
    }

    /** The size of one square in pixels. */
    double cell() {
        return cell;
    }

    private void layoutBoard() {
        double size = Math.min(getWidth(), getHeight()) * 0.96;
        cell = size / (n + 0.7);
        ox = (getWidth() - cell * n) / 2.0;
        oy = (getHeight() - cell * n) / 2.0;
        projection = damascus == null ? Projection.flat(ox, oy, cell) : damascus.projection();
    }

    /** True for the Damascus board. */
    boolean isDamascus() {
        return damascus != null;
    }

    /** Paints the courtyard over the whole screen, behind the board and the side panel. */
    void paintRoom(Graphics2D g, int w, int h) {
        if (damascus != null) {
            damascus.paintRoom(g, w, h);
        }
    }

    /** Shows a new position of the pieces. The Damascus board is painted 60 times a second anyway, so it needs no extra frame. */
    void refresh() {
        if (damascus == null || !pulse.isRunning()) {
            repaint();
        }
    }

    /** A hit on the Damascus board: the camera moves in and anime lines shoot out. Nothing on the classic board. */
    void hit(Point2D.Double at, double zoom, double seconds) {
        if (damascus != null) {
            damascus.hit(at, zoom, seconds);
        }
    }

    /** The camera of the Damascus board moves in on the castle of this player, for example after a six. */
    public void lookAtCastle(PlayerColor color) {
        if (damascus != null) {
            damascus.look(rot(off + 3, off + 3, color.quadrant()), 1.12, 0.35);
        }
    }

    /** Where this place on the board is on the screen. */
    Point2D.Double at(double gx, double gy) {
        return projection.at(gx, gy);
    }

    /** How big a square is on the screen at this place. */
    double cellAt(double gx, double gy) {
        return projection.cell(gx, gy);
    }

    /** A shape in squares, as it lies on the board. */
    Shape lay(Shape shape) {
        return projection.lay(shape);
    }

    /** A flat ring or disc on the board, with its radius in squares. */
    Shape disc(double gx, double gy, double r) {
        return projection.lay(new Ellipse2D.Double(gx - r, gy - r, r * 2, r * 2));
    }

    double px(double gx) {
        return ox + gx * cell;
    }

    double py(double gy) {
        return oy + gy * cell;
    }

    /** Turns a point 90 degrees clockwise around the board center, once per turn. */
    Point2D.Double rot(double x, double y, int turns) {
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

    /** Center of a route square (the finish uses the middle of the color's triangle). */
    Point2D.Double routePoint(Piece piece, int index) {
        if (index == board.finishIndex()) {
            return finishSpot(piece);
        }
        Square sq = board.route(piece.color()).get(index);
        return new Point2D.Double(sq.col() + 0.5, sq.row() + 0.5);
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
        Piece walking = walking();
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
        if (piece == moves.walking() && moves.walkAt() != null) {
            return moves.walkAt();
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
        if (piece == walking()) {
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
    List<Piece> piecesOn(Square square) {
        Piece walking = walking();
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

    /** Draws the board once more, with everything the first turn needs, before it is seen. */
    void ahead(Graphics2D g) {
        paintComponent(g);
        if (damascus != null) {
            damascus.warm(g);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        layoutBoard();
        double shake = effects.shake();
        if (shake > 0) {
            // smooth shake that dies out, not a random jitter
            double st = time() * 60;
            g.translate(Math.sin(st * 1.7) * shake * cell * 0.7, Math.sin(st * 2.3) * shake * cell * 0.5);
        }
        double scale = g.getTransform().getScaleX();
        if (damascus != null) {
            damascus.paintUnder(g);
            hints.paintBlocks(g);
            hints.paintHighlights(g);
            effects.paintTrail(g);
            damascus.paintPieces(g, pieces);
            effects.paintCapture(g);
            effects.paintSparks(g);
            damascus.paintOver(g);
            effects.paintToast(g);
            hints.paintTip(g);
            g.dispose();
            return;
        }
        BufferedImage cache = boardPainter.image(scale);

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

        ambientPainter.paint(g);
        hints.paintBlocks(g);
        hints.paintHighlights(g);
        effects.paintTrail(g);
        pieces.paint(g, scale);
        effects.paintCapture(g);
        effects.paintSparks(g);
        effects.paintToast(g);
        hints.paintTip(g);
        g.dispose();
    }

    /** Question squares use the level colors: green easy, yellow medium, red hard (P-QUE-1). */
    static Color questionColor(QuestionLevel level) {
        return Theme.level(level);
    }
}
