package Model;

import java.util.List;

/** What a computer player sees on the board when it thinks about one move. It only reads the game. */
final class BoardSight {
    private static final int FACES = 6;

    private final Game game;
    private final Move move;
    private final Player me;
    private final List<Square> route;

    BoardSight(Game game, Move move) {
        this.game = game;
        this.move = move;
        this.me = game.playerOf(move.piece().color());
        this.route = game.board().route(me.color());
    }

    /** My own color, or the color of my partner. */
    private boolean isFriend(PlayerColor color) {
        return game.teams().together(color, me.color());
    }

    List<Piece> mine() {
        return me.pieces();
    }

    /** How many of my pieces are on the way now. */
    long running() {
        return me.pieces().stream().filter(p -> !p.inCastle() && !game.isFinished(p)).count();
    }

    Square target() {
        return route.get(move.to());
    }

    boolean finishes() {
        return move.to() == game.board().finishIndex();
    }

    /** The piece this move captures, or null. */
    Piece victim() {
        if (target().isProtected()) {
            return null;
        }
        List<Piece> others = game.piecesOn(target()).stream().filter(p -> !isFriend(p.color())).toList();
        return others.size() == 1 && !game.powers().protects(others.get(0)) ? others.get(0) : null;
    }

    /** The way to the finish that is behind this place: 0 at the start, 1 at the finish. */
    double progress(int position) {
        return Math.max(0, position) / (double) game.board().finishIndex();
    }

    double progressOf(Piece piece) {
        return progress(piece.position());
    }

    /** How much of the way this move goes. */
    double steps() {
        return progress(move.to()) - progress(move.from());
    }

    boolean inDangerAfter() {
        return ComputerPlayer.inDanger(game, me.color(), target());
    }

    boolean inDangerBefore() {
        return !move.isEnter() && ComputerPlayer.inDanger(game, me.color(), route.get(move.from()));
    }

    /** Nobody can capture the piece after the move: the square is safe, or a friend stands there too. */
    boolean isSafeAfter() {
        return !target().isTrack() || target().isProtected() || friendsAt(move.to()) > 0;
    }

    boolean isSafeAt(int position) {
        Square square = route.get(position);
        return !square.isTrack() || square.isProtected() || friendsAt(position) > 0;
    }

    /** My other pieces on this place, without the one that moves, and those of my partner. */
    private long friendsAt(int position) {
        return me.pieces().stream().filter(p -> p != move.piece() && p.position() == position).count() + partnersAt(position);
    }

    /** The pieces of my partner on this place of my way; none in a normal game. */
    private long partnersAt(int position) {
        if (!game.teams().areOn() || position < 0) {
            return 0;
        }
        return game.piecesOn(route.get(position)).stream()
                .filter(p -> p.color() != me.color() && isFriend(p.color())).count();
    }

    /** The chance that somebody captures this piece of mine with one roll, before the move. */
    double riskBefore(Piece piece) {
        long together = me.pieces().stream().filter(p -> p.position() == piece.position()).count()
                + partnersAt(piece.position());
        return piece.inCastle() || together > 1 || game.powers().protects(piece) ? 0 : risk(piece.position());
    }

    /** The same after the move. */
    double riskAfter(Piece piece) {
        int at = piece == move.piece() ? move.to() : piece.position();
        long together = friendsAt(at) + (at == move.to() ? 1 : 0);
        return at < 0 || together > 1 || game.powers().protects(piece) ? 0 : risk(at);
    }

    private double risk(int position) {
        Square square = route.get(position);
        if (!square.isTrack() || square.isProtected()) {
            return 0;
        }
        double free = 1;
        Piece captured = victim();
        for (Player other : game.players()) {
            int at = isFriend(other.color()) ? -1 : game.board().route(other.color()).indexOf(square);
            for (Piece piece : other.pieces()) {
                if (at >= 0 && piece != captured && !piece.inCastle()) {
                    free *= 1 - chanceOf(at - piece.position());
                }
            }
        }
        return 1 - free;
    }

    /** How good the moved piece stands for the next capture: chance times what the best victim has walked. */
    double threatAfter() {
        double best = 0;
        for (Player other : game.players()) {
            for (Piece piece : other.pieces()) {
                if (isFriend(other.color()) || piece.inCastle() || game.isFinished(piece) || piece == victim()) {
                    continue;
                }
                Square square = game.squareOf(piece);
                int at = route.indexOf(square);
                if (at >= 0 && square.isTrack() && !square.isProtected() && game.piecesOn(square).size() == 1) {
                    best = Math.max(best, chanceOf(at - move.to()) * (0.5 + progressOf(piece)));
                }
            }
        }
        return best;
    }

    /** The chance that the dice of this level move a piece exactly so far. */
    double chanceOf(int distance) {
        if (distance <= 0) {
            return 0;
        }
        int faces = game.difficulty().diceStrategy().multiplier().faces();
        if (faces == 0) {
            return distance <= FACES ? 1.0 / FACES : 0;
        }
        int hits = 0;
        for (int step = 1; step <= FACES; step++) {
            for (int face = 1; face <= faces; face++) {
                hits += step * (face - 1) == distance ? 1 : 0;
            }
        }
        return hits / (double) (FACES * faces);
    }
}
