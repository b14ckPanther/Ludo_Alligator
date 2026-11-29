package Model;

/**
 * One square of the board, found by its row and column on the grid.
 * A square doesn't remember which pieces are on it; the game works that
 * out from the piece positions, so there is only one place to update.
 */
public final class Square {
    private final int row;
    private final int col;
    private final int ring;
    private SquareType type = SquareType.NORMAL;
    private PlayerColor owner;
    private QuestionLevel questionLevel;

    /**
     * @param ring which track ring the square is on: 0 is the outermost ring;
     *             -1 for home and finish squares, which are not on the shared track
     */
    public Square(int row, int col, int ring) {
        this.row = row;
        this.col = col;
        this.ring = ring;
    }

    public int row() {
        return row;
    }

    public int col() {
        return col;
    }

    public SquareType type() {
        return type;
    }

    /** The color this square belongs to (start, arrow, home, finish), otherwise null. */
    public PlayerColor owner() {
        return owner;
    }

    /** True if this square is on the track that all players share. */
    public boolean isTrack() {
        return ring >= 0;
    }

    /** Ring of the shared track (0 = outermost), or -1 for home and finish squares. */
    public int ring() {
        return ring;
    }

    /** Level of a question square, otherwise null. */
    public QuestionLevel questionLevel() {
        return questionLevel;
    }

    public boolean isProtected() {
        return type.isProtected();
    }

    void mark(SquareType type, PlayerColor owner) {
        this.type = type;
        this.owner = owner;
    }

    void markQuestion(QuestionLevel level) {
        this.type = SquareType.QUESTION;
        this.questionLevel = level;
    }

    @Override
    public String toString() {
        return type + "(" + row + "," + col + ")";
    }
}
