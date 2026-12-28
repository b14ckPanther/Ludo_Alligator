package View.game;

import View.ui.Anim;

import java.awt.Point;

/** How a hand moves that takes the dice, shakes them and throws them: the show does it without the mouse. */
final class HandPath {
    /** Until here the dice are shaken near their place, and then the hand swings to the board. */
    private static final double SHAKES = 0.72;
    private static final double LIFT = 0.12;
    /** The hand lets go before the middle of the board. */
    private static final double REACH = 0.62;
    private static final double WIDE = 46;

    private HandPath() { }

    /** @param t from 0, where it takes the dice, to 1, where it lets go of them */
    static Point at(Point from, Point to, double t) {
        double shake = Anim.clamp01(t / SHAKES);
        double swing = Anim.clamp01((t - SHAKES) / (1 - SHAKES));
        double way = LIFT * shake + (REACH - LIFT) * swing * swing;
        double side = Math.sin(shake * Math.PI * 6) * WIDE * (1 - swing);
        return new Point((int) Math.round(from.x + (to.x - from.x) * way + side),
                (int) Math.round(from.y + (to.y - from.y) * way - Math.abs(side) * 0.5));
    }
}
