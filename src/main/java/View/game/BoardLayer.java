package View.game;

import java.awt.Graphics2D;

/** Something a mode draws on the board besides the pieces. */
interface BoardLayer {
    /** On the squares, under the pieces. */
    void paintUnder(Graphics2D g);

    /** Something that stands among the pieces: those behind it are painted before it, those in front of it after it. */
    void paintStanding(Graphics2D g);

    /** The row of the board where it stands. */
    double row();

    /** Over the pieces. */
    void paintOver(Graphics2D g);

    /** True while it moves fast and needs every frame. */
    boolean isBusy();
}
