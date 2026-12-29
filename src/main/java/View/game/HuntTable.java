package View.game;

import Model.Board;
import Model.Hunt;
import Model.Piece;
import Model.Square;

import java.util.List;
import java.util.function.Predicate;

/** The board of the hunt: a place is the number of a square on the ring. */
final class HuntTable implements Table {
    private final Hunt hunt;
    /** The pieces that the player has seen being eaten. */
    private final Predicate<Piece> eaten;
    private final List<Piece> pieces;

    HuntTable(Hunt hunt, Predicate<Piece> eaten) {
        this.hunt = hunt;
        this.eaten = eaten;
        pieces = hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream()).toList();
    }

    @Override
    public Board board() {
        return hunt.board();
    }

    @Override
    public List<Piece> pieces() {
        return pieces;
    }

    @Override
    public Square square(Piece piece, int at) {
        return hunt.ring().get(at);
    }

    @Override
    public boolean isBlocked(Square square) {
        return false;
    }

    @Override
    public boolean showsBlocks() {
        return false;
    }

    @Override
    public boolean isHidden(Piece piece) {
        return eaten.test(piece);
    }
}
