package Model;

/**
 * Level of a question square (P-QUE-1). The color of the square shows the
 * level: green easy, yellow medium, red hard. A right answer moves the piece
 * forward by steps(), a wrong one back by the same number (P-QUE-5).
 */
public enum QuestionLevel {
    EASY("Easy", 1),
    MEDIUM("Medium", 2),
    HARD("Hard", 3);

    private final String displayName;
    private final int steps;

    QuestionLevel(String displayName, int steps) {
        this.displayName = displayName;
        this.steps = steps;
    }

    public String displayName() {
        return displayName;
    }

    /** Squares to move after the answer: 1, 2 or 3. */
    public int steps() {
        return steps;
    }
}
