package View.game;

import Model.PlayerColor;

/** What the game screen needs from the window: the light behind the board. */
public interface BoardLight {
    /** The screen now covers more or less of the backdrop. */
    void updateBackdrop();

    /** Puts the light on this player's side, or in the middle (null). */
    void focusBackdrop(PlayerColor color);
}
