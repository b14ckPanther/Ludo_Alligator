package Model;

/** Lets tests of the other packages put a piece on a square, which only the rules may do in the game. */
public final class Place {
    private Place() { }

    public static void piece(Piece piece, int position) {
        piece.moveTo(position);
    }
}
