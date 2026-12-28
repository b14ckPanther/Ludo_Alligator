package View;

/** A game window that can show the desktop around it for a moment, and then covers the screen again. */
public interface DesktopWindow {
    /** False when this system can't do it; then the scene stays inside the window. */
    boolean canStepBack();

    /** A full screen game becomes a smaller window at the right side; {@code arrived} runs when it is there. */
    void stepBack(Runnable arrived);

    /** As it was before {@link #stepBack}. Does nothing when the window never stepped back. */
    void comeBack();
}
