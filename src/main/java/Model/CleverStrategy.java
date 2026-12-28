package Model;

/**
 * Thinks one turn ahead: what the move wins, against what the others could take from it with their next roll. It also
 * knows more answers.
 */
final class CleverStrategy implements MoveStrategy {
    private static final double KNOWS_MORE = 0.15;
    /** What a piece is worth on its start square; the way it has walked comes on top. */
    private static final double PIECE = 0.15;
    /** Three opponents can roll before its next turn, so a risk counts more than once. Found by playing many games. */
    private static final double CARE = 1.8;

    @Override
    public double score(Game game, Move move) {
        Trace.here();
        BoardSight sight = new BoardSight(game, move);
        double score = sight.steps();
        if (sight.finishes()) {
            score += 0.35;
        }
        if (move.isEnter()) {
            score += 1.2;
        }
        if (sight.target().type() == SquareType.HOME) {
            score += 0.1;
        }
        if (sight.victim() != null) {
            score += PIECE + sight.progressOf(sight.victim());
        }
        // what it can lose with every piece, after the move and before it
        for (Piece piece : sight.mine()) {
            boolean moved = piece == move.piece();
            double after = PIECE + sight.progress(moved ? move.to() : piece.position());
            double before = PIECE + sight.progressOf(piece);
            score += CARE * (sight.riskBefore(piece) * before - sight.riskAfter(piece) * after);
        }
        return (score + sight.threatAfter() * 0.15) * 100;
    }

    @Override
    public double knows(QuestionLevel level) {
        return MoveStrategy.super.knows(level) + KNOWS_MORE;
    }
}
