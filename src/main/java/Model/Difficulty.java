package Model;

/**
 * Difficulty level of a game. Everything that changes between the levels is
 * kept here, in one place, so a new level doesn't touch any screen (MNT-1).
 *
 * <pre>
 *            grid  rings         safe  arrows  questions  surprises
 *   EASY     15    52            4     4       0          0
 *   MEDIUM   17    64 + 52       8     8       2 per level 2
 *   HARD     19    72 + 64 + 52  12    12      3 per level 3
 * </pre>
 * Hard is built in iteration 3.
 */
public enum Difficulty {
    EASY("Easy", true, 15, 4, 0, 0),
    MEDIUM("Medium", false, 17, 8, 2, 2),
    HARD("Hard", false, 19, 12, 3, 3);

    private final String displayName;
    private final boolean available;
    private final int gridSize;
    private final int safeSquares;
    private final int questionsPerLevel;
    private final int surpriseSquares;

    Difficulty(String displayName, boolean available, int gridSize, int safeSquares,
               int questionsPerLevel, int surpriseSquares) {
        this.displayName = displayName;
        this.available = available;
        this.gridSize = gridSize;
        this.safeSquares = safeSquares;
        this.questionsPerLevel = questionsPerLevel;
        this.surpriseSquares = surpriseSquares;
    }

    public String displayName() {
        return displayName;
    }

    /** False for levels that can't be played yet. */
    public boolean isAvailable() {
        return available;
    }

    /** Rows (and columns) of the board grid: 15, 17 or 19. */
    public int gridSize() {
        return gridSize;
    }

    /** Track rings: 1 on Easy, 2 on Medium, 3 on Hard. */
    public int ringCount() {
        return (gridSize - 15) / 2 + 1;
    }

    public int safeSquares() {
        return safeSquares;
    }

    /** One arrow per color on every ring. */
    public int arrowSquares() {
        return ringCount() * 4;
    }

    /** Question squares of each level (easy, medium, hard). */
    public int questionsPerLevel() {
        return questionsPerLevel;
    }

    public int surpriseSquares() {
        return surpriseSquares;
    }

    /** The dice used on this level (Strategy pattern). */
    public DiceStrategy diceStrategy() {
        return switch (this) {
            case EASY -> new StandardDiceStrategy();
            case MEDIUM -> new BoostDiceStrategy();
            case HARD -> throw new UnsupportedOperationException("The UltraBoost die comes in iteration 3");
        };
    }

    /** The value written in the difficulty column of the history file (easy, medium, hard). */
    public String csvName() {
        return name().toLowerCase();
    }
}
