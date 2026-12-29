package View.game;

import Model.Question;
import Model.QuestionLevel;

/**
 * What an answer is worth in the hunt.
 *
 * @param played a person or a computer plays the alligator, so a wrong answer gives it a choice
 */
record HuntStakes(boolean played) implements QuestionDialog.Wording {

    /** "1 hit" or "3 hits". */
    static String hits(int hits) {
        return hits + (hits == 1 ? " hit" : " hits");
    }

    @Override
    public String stake(Question q) {
        return hits(q.level().steps()) + (q.level() == QuestionLevel.HARD ? ", and an eaten piece comes back" : "");
    }

    @Override
    public String whenRight(Question q) {
        return "You wound it: " + hits(q.level().steps()) + ".";
    }

    @Override
    public String whenWrong(Question q) {
        return played ? "The alligator gets one more choice." : "It bites somebody on the red side.";
    }
}
