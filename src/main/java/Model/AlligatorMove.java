package Model;

/** What the player of the alligator can choose in a turn. */
public enum AlligatorMove {
    /** Eats an unsafe piece on its own side. */
    BITE,
    /** Walks to the next side, clockwise. */
    WALK_ON,
    /** Walks to the side before, backwards. */
    WALK_BACK,
    /** Goes under water. Its turn is over, and it comes up in its next turn on any side. */
    DIVE,
    /** Stays where it is, and its turn is over. */
    STAY
}
