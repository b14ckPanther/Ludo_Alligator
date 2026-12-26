package Model;

/** How badly the alligator is hurt, and what it does to the board. */
public enum HuntStage {
    CALM,
    /** Water covers squares, and nobody is safe in the water. */
    WOUNDED,
    /** Squares break, the lanterns go out, and it runs twice as far. */
    FURIOUS;

    /** How many squares it runs after a wrong answer. A bigger team makes it angrier. */
    public int reach(int players) {
        int squares = 4 + 2 * players;
        return this == FURIOUS ? squares * 2 : squares;
    }

    public static HuntStage of(int life, int fullLife) {
        if (life * 3 > fullLife * 2) {
            return CALM;
        }
        return life * 3 > fullLife ? WOUNDED : FURIOUS;
    }
}
