package Model;

/**
 * Observer for game events. The screens implement it to update themselves
 * when the model changes. All methods have an empty default, so a listener
 * only overrides what it needs.
 */
public interface GameListener {

    /** A new turn started for this player. */
    default void turnStarted(Player player) { }

    /** The current player rolled. */
    default void rolled(Player player, DiceRoll roll) { }

    /**
     * A piece moved along its route.
     *
     * @param from route index before ({@link Piece#IN_CASTLE} if it came out of the castle)
     * @param to   route index after ({@link Piece#IN_CASTLE} if it was captured)
     */
    default void pieceMoved(Piece piece, int from, int to) { }

    /** {@code attacker} captured {@code victim}; a pieceMoved event back to the castle follows. */
    default void captured(Piece attacker, Piece victim) { }

    /** A player brought all four pieces home and got this place (1 = first). */
    default void playerFinished(Player player, int rank) { }

    /** The game is over. The list has every player in finishing order. */
    default void gameOver(java.util.List<Player> ranking) { }

    /** Only with teams: this player has all pieces home and moves the pieces of the partner from now on. */
    default void helpStarted(Player player, Player partner) { }

    /** Only with teams: these two brought all their pieces home, {@code first} before {@code second}. */
    default void teamWon(Player first, Player second) { }

    /**
     * A dice move ended on a question square and the player has to answer
     * (P-QUE-1). The game waits in {@link TurnPhase#ANSWER_QUESTION}.
     */
    default void questionAsked(Player player, Piece piece, Question question) { }

    /**
     * The player answered (or the time ran out, then {@code chosen} is -1).
     * A pieceMoved event for the question move follows if the piece moves.
     */
    default void questionAnswered(Player player, Question question, int chosen, boolean correct) { }

    /**
     * A dice move ended on a surprise square and this outcome was drawn
     * (P-SUR-1). The moves it causes follow as pieceMoved events.
     */
    default void surpriseOpened(Player player, Piece piece, Surprise surprise) { }

    /** The step die was rolled for a push-back surprise: {@code target} goes back {@code steps}. */
    default void pushBackRolled(Player player, Piece target, int die, int steps) { }

    /** The guardian brought this player the power (only in a game with powers). */
    default void powerGained(Player player, Power power) { }

    /** The player used the power on this piece, or on no piece (null). What it does follows as other events. */
    default void powerUsed(Player player, Power power, Piece piece) { }

    /** The shield around this piece is gone. */
    default void shieldEnded(Piece piece) { }

    /**
     * The last duel begins: both players have to answer this question. The game waits in
     * {@link TurnPhase#ANSWER_QUESTION} and {@link Game#inDuel()} is true.
     * {@code left} is the first of them in the turn order.
     */
    default void duelStarted(Player left, Player right, Question question) { }

    /** One of them answered. After a wrong answer only the other one can still answer. */
    default void duelAnswered(Player player, Question question, int chosen, boolean correct) { }

    /** The duel is decided: the winner rolls now, or nobody was right (null). */
    default void duelEnded(Player winner, Question question) { }

    /** This player misses the turn, because of a lose-a-turn surprise. */
    default void turnSkipped(Player player) { }

    /** The roll gave no move (or was a cancelled third six), so the turn passes; reason is the log text. */
    default void noMove(Player player, String reason) { }

    /** The game was paused (true) or resumed (false), P-CTL-2. */
    default void pauseChanged(boolean paused) { }

    /** The game now waits for something else (see {@link TurnPhase}). */
    default void phaseChanged(TurnPhase phase) { }

    /** A line for the game log, for example why a turn was passed. */
    default void log(String message) { }
}
