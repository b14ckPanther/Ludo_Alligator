package Model;

/** Captures whenever it can, and otherwise goes where it can capture next. Danger doesn't stop it. */
final class AttackerStrategy implements MoveStrategy {
    @Override
    public double score(Game game, Move move) {
        Trace.here();
        BoardSight sight = new BoardSight(game, move);
        if (sight.victim() != null) {
            return 200 + sight.progressOf(sight.victim()) * 100;
        }
        double score = sight.finishes() ? 90 : 0;
        if (move.isEnter()) {
            score += 60; // one more hunter on the board
        }
        return score + sight.threatAfter() * 120 + move.to() * 0.1;
    }
}
