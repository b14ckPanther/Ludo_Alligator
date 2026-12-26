package View.game;

import Model.Piece;

/** A screen that can be played by somebody else than the mouse, with the same checks as for a click. */
public interface Playable {
    /** Everything was shown and the game is not paused: it waits for a player. */
    boolean isResting();

    /** A card is open that a person has to close. */
    boolean cardWaits();

    void closeCard();

    void pressRoll();

    void pressPiece(Piece piece);

    void pressAnswer(int answer);
}
