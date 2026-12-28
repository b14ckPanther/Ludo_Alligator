package Model;

/** Brings a few pieces out, and then runs home with the one in front. It doesn't look around. */
final class RunnerStrategy implements MoveStrategy {
    private static final int RUNNERS = 3;

    @Override
    public double score(Game game, Move move) {
        Trace.here();
        if (move.isEnter()) {
            return new BoardSight(game, move).running() < RUNNERS ? 1000 : 0;
        }
        return move.to();
    }
}
