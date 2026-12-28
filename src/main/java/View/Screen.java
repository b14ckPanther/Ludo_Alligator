package View;

import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Graphics2D;

/** Base class for a full-window screen (Home, Setup, Board, Results, History). */
public abstract class Screen extends JPanel {

    protected Screen() {
        super(new BorderLayout());
        setOpaque(false);
    }

    /** Called right after the screen is put in the window. */
    public void onShow() { }

    /**
     * Makes the big pictures of this screen before it is seen, so its first
     * frame is as fast as the others. It runs on a thread of its own while the
     * camera still walks out of the old screen: draw only pictures here, and
     * never call paint of a component (it holds the lock of the window).
     *
     * @param g a graphics with the scale of the window that draws nowhere
     */
    public void ahead(Graphics2D g) { }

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

    /**
     * A card with help lies over the screen now. A game stops its clocks for it.
     *
     * @return ends the break
     */
    public Runnable takeBreak() {
        return () -> { };
    }

    private Runnable reset = () -> { };

    /** What Ctrl/Cmd+R and F5 do on this screen. Only Home and the three-minute tour have something for it. */
    public final void whenReset(Runnable action) {
        reset = action;
    }

    final void reset() {
        reset.run();
    }

    /** An option changed (for example the graphics quality); the screen follows at once. */
    public void settingsChanged() {
        repaint();
    }
}
