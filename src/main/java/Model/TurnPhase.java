package Model;

/** What the game is waiting for right now. Every action checks the phase first. */
public enum TurnPhase {
    /** The current player has to roll. */
    ROLL,
    /** The current player has to pick one of the legal moves. */
    CHOOSE_MOVE,
    /** The current player has to answer the question of the square their piece landed on, or two players answer in the {@link LastDuel}. */
    ANSWER_QUESTION,
    /** A surprise lets the current player push back an opponent piece; they have to pick one. */
    CHOOSE_PUSH_TARGET,
    /** The game has ended. */
    GAME_OVER
}
