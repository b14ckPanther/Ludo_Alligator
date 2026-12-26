package Model;

/** What The Hunt waits for. */
public enum HuntPhase {
    ROLL,
    MOVE,
    ANSWER,
    /** The alligator is about to bite, and the owner of the piece may push a friend into the bite instead. */
    BETRAY,
    OVER
}
