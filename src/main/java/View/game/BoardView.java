package View.game;

import View.MainFrame;
import View.ui.FrameClock;
import View.ui.OldLook;
import View.ui.Quality;
import View.ui.Settings;
import Model.Board;
import Model.Game;
import Model.Move;
import Model.Piece;
import Model.PlayerColor;
import Model.QuestionLevel;
import Model.Square;
import Model.Trace;
import View.ui.Anim;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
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

    final Table table;
    /** What the mode draws besides the pieces, or null. */
    private BoardLayer layer;
    final Board board;
    final int n;
    /** Rings drawn around the classic cross: 0 on Easy, 1 on Medium. */
    final int off;

    private double cell;
    /** From squares to pixels. The board is seen at an angle. */
    private Projection projection = Projection.flat(0, 0, 1);
    /** How the screen lies when no camera moves and nothing shakes. */
    private AffineTransform rest = new AffineTransform();
    /** The picture of the board and everything on it. */
    private final DamascusBoard damascus;
    /** The board of iteration 3 while it is seen instead, else null. */
    private OldBoard old;
    /** The same one before it is seen, while its pictures are drawn. */
    private OldBoard ready;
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
    /** Pieces the current player can move with this roll, and the way each would go (P-DIC-8). */
    Map<Piece, List<Integer>> movable = Map.of();
    Piece hovered;
    /** The piece chosen with the arrow keys, or null. The mouse only points, it does not choose. */
    private Piece chosen;
    private final long born = System.nanoTime();
    /** The only clock of the board: highlights, idle effects and particles. Stops when there is nothing to show. */
    private final FrameClock pulse = new FrameClock(this::tick);
    private long lastTick;
    /** Idle effects (twinkling stars, breathing castle...) are on while the game screen is shown and not paused. */
    private boolean ambient;
    private boolean held;
    /** The player whose castle glows. */
    PlayerColor turn;

    private final HintPainter hints;
    private final PiecePainter pieces;
    private final BoardEffects effects;
    private final MoveAnimator moves;
    /** Only when the film camera is turned on in the settings, else null. */
    private FilmCamera film;
    private Runnable onFilm = () -> { };
    /** The board as glass with the classes that run on it, or null when it was never turned on. */
    private Xray xray;
    private Runnable onXray = () -> { };

    public BoardView(Game game) {
        this(Table.of(game));
    }

    BoardView(Table table) {
        this.table = table;
        this.board = table.board();
        this.n = board.size();
        this.off = (n - 15) / 2;
        setOpaque(false);
        for (Piece piece : table.pieces()) {
            shown.put(piece, piece.position());
        }
        damascus = new DamascusBoard(this, Settings.board());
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
                if (film != null && !film.atRest()) {
                    return; // the pieces are not where they are seen
                }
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
        if (!on) {
            damascus.quiet();
        }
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
        return ambient && old == null && !Quality.roomsStill();
    }

    double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    /** Starts the board timer if it is not running. */
    void wake() {
        if (!pulse.isRunning()) {
            lastTick = System.nanoTime();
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
        if (old == null) {
            damascus.update(dt);
        }
        if (film != null) {
            onFilm.run();
        }
        if (xray != null) {
            xray.update(dt);
            onXray.run();
        }
        boolean quick = moves.walking() != null || effects.busy(t) || pieces.squashing(t) || old == null && damascus.busy()
                || layer != null && layer.isBusy() || xray != null && xray.isBusy();
        pulse.setQuick(quick);
        if (!quick && !lively() && movable.isEmpty()) {
            pulse.stop();
        }
        repaint();
    }

    void hideToast() {
        effects.hideToast();
    }

    /** Hides the square tip until the mouse moves again, e.g. when a card opens over the board. */
    public void hideTip() {
        setTipSquare(null);
    }

    /** Shows which pieces can move. Pass an empty list to clear. */
    public void setMovable(List<Move> moves) {
        Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
        for (Move m : moves) {
            ways.put(m.piece(), IntStream.rangeClosed(m.isEnter() ? 0 : m.from() + 1, m.to()).boxed().toList());
        }
        setWays(ways);
    }

    /** Shows which pieces can move, and for each one the places on its way; the last one is where it lands. */
    void setWays(Map<Piece, List<Integer>> map) {
        movable = map;
        chosen = null;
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

    /**
     * Goes to the next (1) or the one before (-1) of the pieces that can be picked,
     * and shows it as if the mouse was on it. Enter then picks it.
     */
    public void chooseNext(int step) {
        List<Piece> all = movable.keySet().stream()
                .sorted(Comparator.comparing(Piece::color).thenComparing(Piece::number)).toList();
        if (all.isEmpty()) {
            return;
        }
        int at = all.indexOf(chosen);
        Piece next = all.get(at < 0 ? (step > 0 ? 0 : all.size() - 1) : Math.floorMod(at + step, all.size()));
        setHovered(next);
        chosen = next;
    }

    /** The piece chosen with the arrow keys, or null. */
    public Piece chosen() {
        return chosen;
    }

    /** Shows this piece as if the mouse was on it, or none. */
    void pointAt(Piece piece) {
        setHovered(piece);
    }

    private void setHovered(Piece piece) {
        if (piece != hovered) {
            chosen = null;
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
        return old != null ? old.pieceAt(x, y, shown.keySet()) : damascus.pieceAt(x, y, shown.keySet());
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
        Trace.here();
        moves.animateMove(piece, from, to, done);
    }

    /**
     * Short effect where a capture happened: a ring in the attacker's color
     * grows and fades, and the board shakes a little.
     */
    public void animateCapture(Piece attacker, Piece victim, Runnable done) {
        Trace.here();
        moves.animateCapture(attacker, victim, done);
    }

    /** What the mode adds to the board, or null in a normal game. */
    BoardLayer layer() {
        return layer;
    }

    void setLayer(BoardLayer layer) {
        this.layer = layer;
    }

    /** Walks a piece along these places, one after the other; the first one is where it stands. */
    void animatePath(Piece piece, List<Integer> path, Runnable done) {
        moves.animatePath(piece, path, done);
    }

    double[][] camera3D() {
        return damascus.camera3D();
    }

    /** The camera moves in and anime lines shoot out, without the sparks of a capture. */
    void strike(Point2D.Double at) {
        hit(at, 1.32, 0.75);
    }

    /** A message for something that happens at this piece: on the other half of the board, so it hides nothing. */
    void toastAwayFrom(Piece piece, String text, Color color) {
        toast(text, color);
        if (piece != null && pointOf(piece).y < n / 2.0) {
            effects.lowerToast();
        }
    }

    /** One high jump from any point of the board to a place of the piece. */
    void animateJump(Piece piece, Point2D.Double from, int to, Runnable done) {
        Trace.here();
        moves.animateJump(piece, from, to, done);
    }

    /** The piece breaks into bits of its color, and the camera moves in. */
    void burst(Point2D.Double at, Color color) {
        hit(at, 1.32, 0.75);
        if (Quality.particles()) {
            effects.captureBurst(at, color, Color.WHITE);
            wake();
        }
    }

    /** A soft ring of light round a piece that came to a safe square. */
    void guard(Piece piece, int index) {
        effects.guardRing(routePoint(piece, index), Theme.player(piece.color()));
        wake();
    }

    /** Short opening animation: the board grows in from the middle. */
    public void playIntro() {
        Anim.run(1500, Anim.Ease.OUT_CUBIC, t -> {
            intro = t;
            repaint();
            if (getParent() != null) {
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
        projection = old != null ? old.projection() : damascus.projection();
    }

    /** The camera goes back to its place at once. */
    void rest() {
        damascus.rest();
        moves.dropFilm();
        onFilm.run();
    }

    /** Paints the courtyard over the whole screen, behind the board and the side panel. */
    /** Where the whole picture of the board lies in a window of this size. */
    Rectangle2D.Double pictureIn(int w, int h) {
        return damascus.pictureIn(w, h);
    }

    /** The free wall over the board in a window of this size. */
    Rectangle2D.Double wallIn(int w, int h) {
        return damascus.wallIn(w, h);
    }

    void followCamera(Graphics2D g) {
        damascus.followCamera(g);
    }

    void paintRoom(Graphics2D g, int w, int h) {
        if (old != null) {
            old.paintRoom(g, w, h);
        } else {
            damascus.paintRoom(g, w, h);
        }
    }

    /** Shows a new position of the pieces. The clock of the board paints it anyway, so it needs no extra frame. */
    void refresh() {
        if (!pulse.isRunning()) {
            repaint();
        }
    }

    /** A hit on the board: the camera moves in and anime lines shoot out. */
    void hit(Point2D.Double at, double zoom, double seconds) {
        if (old == null) {
            damascus.hit(at, zoom, seconds);
        }
    }

    /** The camera moves in on the castle of this player, for example after a six. */
    public void lookAtCastle(PlayerColor color) {
        if (old != null) {
            return; // this board has no camera
        }
        damascus.look(rot(off + 3, off + 3, color.quadrant()), 1.12, 0.35);
    }

    /** Draws this X-ray over the board while it is on; {@code moved} is called in every frame. */
    void setXray(Xray next, Runnable moved) {
        xray = next;
        onXray = moved;
        damascus.setXray(next);
    }

    /** Turns the film camera on; {@code moved} is called in every frame. */
    void setFilm(Runnable moved) {
        film = new FilmCamera();
        onFilm = moved;
        damascus.setFilm(film);
    }

    /** Weather over this board, only for the look; {@link Settings.Weather#OFF} changes nothing. */
    void setWeather(Settings.Weather weather) {
        damascus.setWeather(weather == Settings.Weather.OFF ? null : new WeatherLayer(weather, Settings.board()));
    }

    /** Every kind of weather for a few seconds, for the show. */
    void showWeather() {
        damascus.setWeather(WeatherLayer.show(Settings.board()));
    }

    /** The weather comes a moment after this is over. */
    void weatherWaitsFor(java.util.function.BooleanSupplier other) {
        damascus.weatherWaitsFor(other);
    }

    /** The film camera, or null. */
    FilmCamera film() {
        return film;
    }

    /** True when the next move may be filmed: the camera is on and the computer is fast enough for it. */
    boolean films() {
        return film != null && old == null && Quality.particles() && !Quality.roomsStill();
    }

    /** This capture comes at the end of the walk that is shown now or next. */
    void expectCapture(Piece attacker) {
        moves.expectCapture(attacker);
    }

    /** Runs this when the camera shows the whole board again. */
    void whenStill(Runnable next) {
        if (film == null) {
            next.run();
        } else {
            film.whenStill(next);
            wake();
        }
    }

    /** Ends a close picture; the game goes on at once. */
    void skipFilm() {
        moves.skipFilm();
    }

    /** True if the other pieces of this color are all home. */
    boolean isLastHome(Piece piece) {
        return table.pieces().stream().allMatch(p -> p == piece || p.color() != piece.color()
                || shown.get(p) == board.finishIndex());
    }

    Point2D.Double onStage(Point2D.Double at) {
        return damascus.onStage(at);
    }

    /** Where this place on the board is on the screen. */
    Point2D.Double at(double gx, double gy) {
        return projection.at(gx, gy);
    }

    /** The place on the board under this pixel, in squares. */
    Point2D.Double toBoard(double x, double y) {
        return projection.toBoard(x, y);
    }

    /** Squares on one side of the board. */
    int boardSize() {
        return n;
    }

    /** How big a square is on the screen at this place. */
    double cellAt(double gx, double gy) {
        return projection.cell(gx, gy);
    }

    /** How the screen lies when no camera moves and nothing shakes. */
    AffineTransform atRest() {
        return rest;
    }

    /** A shape in squares, as it lies on the board. */
    Shape lay(Shape shape) {
        return projection.lay(shape);
    }

    /** A flat ring or disc on the board, with its radius in squares. */
    Shape disc(double gx, double gy, double r) {
        return projection.lay(new Ellipse2D.Double(gx - r, gy - r, r * 2, r * 2));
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
        Square sq = table.square(piece, index);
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
        for (Piece other : table.pieces()) {
            if (other == piece || other.color() != piece.color() || shown.get(other) != board.finishIndex()
                    || other == walking) {
                continue;
            }
            count++;
            if (other.number() < piece.number()) {
                index++;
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
        Square square = table.square(piece, at);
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
        return piecesOn(table.square(piece, at)).size() > 1 ? 0.72 : 1;
    }

    /** Pieces drawn on a square right now (not the one that is moving). */
    List<Piece> piecesOn(Square square) {
        Piece walking = walking();
        List<Piece> result = new ArrayList<>();
        for (Piece piece : table.pieces()) {
            int at = shown.get(piece);
            if (piece != walking && at >= 0 && at < board.finishIndex() && table.square(piece, at) == square) {
                result.add(piece);
            }
        }
        return result;
    }

    /** The same for the whole track in one go: the squares that have pieces, with their pieces. */
    Map<Square, List<Piece>> piecesOnTrack() {
        Piece walking = walking();
        Map<Square, List<Piece>> result = new IdentityHashMap<>();
        for (Piece piece : table.pieces()) {
            int at = shown.get(piece);
            if (piece != walking && at >= 0 && at < board.finishIndex()) {
                result.computeIfAbsent(table.square(piece, at), s -> new ArrayList<>()).add(piece);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ painting

    /** Draws the board once more, with everything the first turn needs, before it is seen. */
    void ahead(Graphics2D g) {
        paintComponent(g);
        damascus.warm(g);
    }

    /** Draws the board without asking how big this part of the window is. */
    void paintAll(Graphics2D g) {
        paintComponent(g);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        AffineTransform flat = g.getTransform();
        rest = flat;
        layoutBoard();
        if (old != null) {
            paintOld(g);
            g.dispose();
            return;
        }
        double shake = effects.shake();
        if (shake > 0) {
            // smooth shake that dies out, not a random jitter
            double st = time() * 60;
            g.translate(Math.sin(st * 1.7) * shake * cell * 0.7, Math.sin(st * 2.3) * shake * cell * 0.5);
        }
        damascus.paintUnder(g);
        hints.paintBlocks(g);
        hints.paintHighlights(g);
        effects.paintTrail(g);
        if (layer != null) {
            layer.paintUnder(g);
        }
        damascus.paintPieces(g, pieces);
        if (layer != null) {
            layer.paintOver(g);
        }
        effects.paintCapture(g);
        effects.paintSparks(g);
        damascus.paintOver(g);
        if (film != null && !film.atRest()) {
            g.setTransform(flat); // the words stay in the middle of what is seen
            g.translate(film.wide() * (getParent().getWidth() - getWidth()) / 2, 0);
        }
        if (xray != null && xray.isSeen() && (film == null || !film.isClose())) {
            xray.paint(g, projection, n, getWidth(), getHeight(), MainFrame.titleBarInset(), !movable.isEmpty());
        }
        effects.paintToast(g);
        hints.paintTip(g);
        g.dispose();
    }

    /** The board of iteration 3 with the same pieces: no lights, no sparks, no messages over it. */
    private void paintOld(Graphics2D g) {
        old.paintBoard(g);
        hints.paintBlocks(g);
        hints.paintHighlights(g);
        old.paintPieces(g, pieces);
        effects.paintCapture(g);
        hints.paintTip(g);
    }

    /** Draws the pictures of the old board for a window of this size, before it is seen. */
    Runnable oldAhead(int w, int h, double scale) {
        OldBoard next = new OldBoard(this);
        next.projection();
        ready = next;
        return () -> OldLook.paint(() -> next.ahead(w, h, scale));
    }

    /** Shows the board of iteration 3 (true) or the one of today. The game on it stays the same. */
    void setOld(boolean on) {
        old = on ? ready != null ? ready : new OldBoard(this) : null;
        ready = null;
        damascus.quiet();
        layoutBoard();
        wake();
        repaint();
    }

    boolean isOld() {
        return old != null;
    }

    /** Question squares use the level colors: green easy, yellow medium, red hard (P-QUE-1). */
    static Color questionColor(QuestionLevel level) {
        return Theme.level(level);
    }
}
