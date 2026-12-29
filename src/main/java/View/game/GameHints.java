package View.game;

import Model.Game;

/** What a person can do now, in words: the line under the name on the turn card, and the tip that fits. */
final class GameHints {
    private final Game game;

    GameHints(Game game) {
        this.game = game;
    }

    String text() {
        return switch (game.phase()) {
            case ROLL -> rollText();
            case CHOOSE_MOVE -> moveText();
            case ANSWER_QUESTION -> "Answer the question (1-4 or A-D)";
            case CHOOSE_PUSH_TARGET -> "Pick a piece to push back (arrows, Enter)";
            case GAME_OVER -> "Game over";
        };
    }

    private String rollText() {
        if (game.nextRollIsBonus()) {
            return "Surprise: roll the UltraBoost dice (Space)";
        }
        String partner = partner();
        return partner != null ? "Roll for " + partner + " (Space)" : "Roll the dice (Space)";
    }

    private String moveText() {
        String partner = partner();
        if (partner != null) {
            return "Pick a glowing piece of " + partner;
        }
        return game.isBlitz() ? "Pick a glowing piece (1-2 or arrows)" : "Pick a glowing piece (1-4 or arrows)";
    }

    /** With teams a player with all pieces home plays for the partner; else null. */
    private String partner() {
        return game.isHelping(game.currentPlayer()) ? game.movedBy(game.currentPlayer()).name() : null;
    }

    /** Null if there is nothing to explain. */
    TipCard.Tip tip() {
        return switch (game.phase()) {
            case ROLL -> game.nextRollIsBonus() ? null : TipCard.Tip.ROLL;
            case CHOOSE_MOVE -> TipCard.Tip.MOVE;
            case ANSWER_QUESTION -> TipCard.Tip.QUESTION;
            case CHOOSE_PUSH_TARGET -> TipCard.Tip.PUSH;
            case GAME_OVER -> null;
        };
    }
}
