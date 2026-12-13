package View.game;

import Model.Square;

/**
 * What every kind of square does, in one sentence (P-CTL-3). Used by the
 * tip that shows when the mouse is on a square, so a new player can learn
 * the board while playing (USE-1).
 */
final class SquareGuide {
    private SquareGuide() { }

    /** A short title, for example "Red start" or "Hard question". */
    static String title(Square square) {
        String color = square.owner() == null ? "" : square.owner().displayName() + " ";
        return switch (square.type()) {
            case NORMAL -> "Track";
            case START -> color + "start";
            case SAFE -> "Safe square";
            case ARROW -> color + "arrow";
            case HOME -> color + "home column";
            case FINISH -> color + "finish";
            case QUESTION -> square.questionLevel().displayName() + " question";
            case SURPRISE -> "Surprise";
        };
    }

    /** One sentence on what happens there. */
    static String text(Square square) {
        return switch (square.type()) {
            case NORMAL -> "Land on one opponent piece here to send it home";
            case START -> "A six brings a piece out here. Pieces here are safe";
            case SAFE -> "Pieces on a star can't be captured";
            case ARROW -> "Here this color turns in to the next ring or home";
            case HOME -> "Only this color. Move with the step die only";
            case FINISH -> "The exact roll brings a piece home";
            case QUESTION -> "Right answer: " + square.questionLevel().steps() + " forward. Wrong: "
                    + square.questionLevel().steps() + " back";
            case SURPRISE -> "Opens a surprise: good or bad luck";
        };
    }
}
