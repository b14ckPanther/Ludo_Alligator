package View.game;

import Model.Board;
import Model.Game;
import Model.Piece;
import Model.PlayerColor;
import Model.Square;

import java.util.List;

/** What the board view needs to know about the game that is played on it. */
interface Table {
    Board board();

    /** Every piece that is drawn. */
    List<Piece> pieces();

    /** The square of this piece when it is at {@code at}. */
    Square square(Piece piece, int at);

    /** True if the player whose turn it is can't land on this square. */
    boolean isBlocked(Square square);

    /** True if two pieces of a color on one square get the ring of a Double Block. */
    boolean showsBlocks();

    /** True for the colors of two partners, who make a Double Block together. */
    default boolean arePartners(PlayerColor one, PlayerColor other) {
        return false;
    }

    /** A piece that is not drawn at the moment, although it belongs to the game. */
    default boolean isHidden(Piece piece) {
        return false;
    }

    /** The table of a normal game. */
    static Table of(Game game) {
        List<Piece> pieces = game.players().stream().flatMap(p -> p.pieces().stream()).toList();
        return new Table() {
            @Override
            public Board board() {
                return game.board();
            }

            @Override
            public List<Piece> pieces() {
                return pieces;
            }

            @Override
            public Square square(Piece piece, int at) {
                return game.board().route(piece.color()).get(at);
            }

            @Override
            public boolean isBlocked(Square square) {
                PlayerColor color = game.currentPlayer().color();
                return game.isBlockedFor(square, color);
            }

            @Override
            public boolean arePartners(PlayerColor one, PlayerColor other) {
                return one != other && game.teams().together(one, other);
            }

            @Override
            public boolean showsBlocks() {
                return true;
            }
        };
    }
}
