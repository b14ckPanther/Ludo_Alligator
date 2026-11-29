package Model;

/** The kinds of squares on the board (SRS 1.3). */
public enum SquareType {
    /** Normal track square. A piece here can be captured. */
    NORMAL(false),
    /** Star square, pieces on it can't be captured. */
    SAFE(true),
    /** Where a color's pieces enter the track from the castle (#). */
    START(true),
    /** Square in a player's color. That player's pieces turn inwards here. */
    ARROW(false),
    /** One of the 5 colored squares before the finish. */
    HOME(true),
    /** Last square of a route, in the middle of the board. */
    FINISH(true),
    /** "?" square: landing here asks a question of the square's level. Not protected. */
    QUESTION(false),
    /** Gift square: landing here draws a surprise (iteration 3). Protected. */
    SURPRISE(true);

    private final boolean safe;

    SquareType(boolean safe) {
        this.safe = safe;
    }

    /** True if a piece on this kind of square can't be captured. */
    public boolean isProtected() {
        return safe;
    }
}
