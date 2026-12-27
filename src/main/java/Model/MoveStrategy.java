package Model;

/**
 * How one computer character thinks (Strategy pattern, like {@link DiceStrategy}). The computer player asks it for
 * every legal move and plays the one with the highest score.
 */
interface MoveStrategy {
    double score(Game game, Move move);

    /** The chance to know the answer to a question of this level. */
    default double knows(QuestionLevel level) {
        return switch (level) {
            case EASY -> ComputerPlayer.KNOWS_EASY;
            case MEDIUM -> ComputerPlayer.KNOWS_MEDIUM;
            case HARD -> ComputerPlayer.KNOWS_HARD;
        };
    }
}
