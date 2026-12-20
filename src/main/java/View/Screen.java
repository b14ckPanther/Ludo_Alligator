package View;

import javax.swing.JPanel;
import java.awt.BorderLayout;

/** Base class for a full-window screen (Home, Setup, Board, Results, History). */
public abstract class Screen extends JPanel {

    protected Screen() {
        super(new BorderLayout());
        setOpaque(false);
    }

    /** Called right after the screen is put in the window. */
    public void onShow() { }

    /** Called right before the screen is replaced by another one. */
    public void onHide() { }

    /**
     * True if the screen paints its own picture over the whole window, so the
     * animated background behind it can't be seen and doesn't need to move.
     */
    public boolean coversBackdrop() {
        return false;
    }

    /**
     * True if this screen shows the same picture as the screen before it.
     * The window then only fades from one to the other and does not move the
     * new screen in, so the picture behind them stays still.
     */
    public boolean keepsPlaceAfter(Screen previous) {
        return false;
    }

    /**
     * What would be lost if the game closed now, said in the "Leave Ludo?"
     * question; null if nothing.
     */
    public String leaveWarning() {
        return null;
    }

    /** An option changed (for example the graphics quality); the screen follows at once. */
    public void settingsChanged() {
        repaint();
    }
}
