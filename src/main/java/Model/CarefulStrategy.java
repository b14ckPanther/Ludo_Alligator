package Model;

/** Goes from safe square to safe square, and first of all takes its pieces out of danger. */
final class CarefulStrategy implements MoveStrategy {
    @Override
    public double score(Game game, Move move) {
        Trace.here();
        BoardSight sight = new BoardSight(game, move);
        double score = sight.finishes() ? 120 : 0;
        if (sight.isSafeAfter()) {
            score += 60;
        }
        if (sight.inDangerBefore()) {
            score += 50;
        }
        if (sight.inDangerAfter() && !sight.isSafeAfter()) {
            score -= 90;
        }
        if (!move.isEnter() && sight.isSafeAt(move.from())) {
            score -= 25; // why leave a good place
        }
        if (sight.victim() != null) {
            score += 45;
        }
        return score + move.to() * 0.1;
    }
}
