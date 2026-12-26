package View;

/** A game window that can show the desktop around it for a moment, and then covers the screen again. */
public interface DesktopWindow {
    /** False when this system can't do it; then the scene stays inside the window. */
    boolean canStepBack();

    /** The game becomes a smaller window in the middle of the screen; {@code arrived} runs when it stands still there. */
    void stepBack(Runnable arrived);

    /**
     * As it was before {@link #stepBack}. If it never stepped back, both run at once.
     *
     * @param there   when the window has its old size again; a picture of the game still covers everything
     * @param arrived when the game is seen again
     */
    void comeBack(Runnable there, Runnable arrived);
}
