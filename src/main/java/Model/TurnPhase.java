package Model;

/** What the game is waiting for right now. Every action checks the phase first. */
public enum TurnPhase {
    /** The current player has to roll. */
    ROLL,
    /** The current player has to pick one of the legal moves. */
    CHOOSE_MOVE,
    /** The current player has to answer the question of the square their piece landed on. */
    ANSWER_QUESTION,
    /** The game has ended. */
    GAME_OVER
}
