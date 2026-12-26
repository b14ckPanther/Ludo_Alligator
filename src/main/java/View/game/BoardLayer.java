package View.game;

import java.awt.Graphics2D;

/** Something a mode draws on the board besides the pieces. */
interface BoardLayer {
    /** On the squares, under the pieces. */
    void paintUnder(Graphics2D g);

    /** Over the pieces. */
    void paintOver(Graphics2D g);

    /** True while it moves fast and needs every frame. */
    boolean isBusy();
}
