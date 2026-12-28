package Model;

/** A little of everything: finish, capture, safety and danger. */
final class NormalStrategy implements MoveStrategy {
    @Override
    public double score(Game game, Move move) {
        Trace.here();
        BoardSight sight = new BoardSight(game, move);
        double score = 0;
        if (sight.finishes()) {
            score += 100;
        }
        if (move.isEnter()) {
            score += 40;
        }
        if (sight.target().isProtected()) {
            score += 15;
        } else {
            score += sight.victim() != null ? 60 : 0;
        }
        if (sight.target().type() == SquareType.HOME) {
            score += 20;
        }
        if (sight.target().type() == SquareType.SURPRISE) {
            score += 8;
        }
        if (sight.inDangerAfter()) {
            score -= 30;
        }
        if (sight.inDangerBefore()) {
            score += 20;
        }
        return score + move.to() * 0.1;
    }
}
