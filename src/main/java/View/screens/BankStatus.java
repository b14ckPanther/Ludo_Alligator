package View.screens;

import Model.QuestionRepository;
import Model.QuestionLevel;

import java.util.Map;

/**
 * The numbers the admin area shows about the question bank: how many
 * questions every level has (A-QM-1), what share of the bank that is, and
 * how far the bank is from the smallest size it may have (A-QM-6: at least
 * 30 questions, and no level empty).
 *
 * @param counts  the questions of every level
 * @param minimum the fewest questions the bank may have
 */
record BankStatus(Map<QuestionLevel, Integer> counts, int minimum) {

    /** How a level stands against the rule that no level may be empty. */
    enum LevelState { EMPTY, LOW, FINE }

    /** The bank with the minimum of the question file. */
    static BankStatus of(Map<QuestionLevel, Integer> counts) {
        return new BankStatus(counts, QuestionRepository.MIN_QUESTIONS);
    }

    int count(QuestionLevel level) {
        return Math.max(0, counts.getOrDefault(level, 0));
    }

    int total() {
        int sum = 0;
        for (QuestionLevel level : QuestionLevel.values()) {
            sum += count(level);
        }
        return sum;
    }

    /** The level's part of the bank, 0 to 1. */
    double share(QuestionLevel level) {
        int total = total();
        return total == 0 ? 0 : count(level) / (double) total;
    }

    /**
     * The level's share of the bank in whole percent. The shares are rounded
     * so that they add up to 100: the percent that rounding down leaves over
     * go to the levels that lost the most, the easier level first.
     */
    int percent(QuestionLevel level) {
        int total = total();
        if (total == 0) {
            return 0;
        }
        QuestionLevel[] levels = QuestionLevel.values();
        int[] whole = new int[levels.length];
        double[] lost = new double[levels.length];
        int left = 100;
        for (int i = 0; i < levels.length; i++) {
            double exact = count(levels[i]) * 100.0 / total;
            whole[i] = (int) Math.floor(exact);
            lost[i] = exact - whole[i];
            left -= whole[i];
        }
        for (; left > 0; left--) {
            int most = 0;
            for (int i = 1; i < levels.length; i++) {
                if (lost[i] > lost[most] + 1e-9) {
                    most = i;
                }
            }
            whole[most]++;
            lost[most] = -1;
        }
        return whole[level.ordinal()];
    }

    LevelState state(QuestionLevel level) {
        int count = count(level);
        return count == 0 ? LevelState.EMPTY : count <= QuestionRepository.MIN_PER_LEVEL ? LevelState.LOW : LevelState.FINE;
    }

    /** The line under a level's bar. */
    String levelNote(QuestionLevel level) {
        return switch (state(level)) {
            case EMPTY -> "Empty. Add a question.";
            case LOW -> count(level) == QuestionRepository.MIN_PER_LEVEL ? "At the minimum of " + QuestionRepository.MIN_PER_LEVEL
                    : "Needs " + (QuestionRepository.MIN_PER_LEVEL - count(level)) + " more";
            case FINE -> percent(level) + "% of the bank";
        };
    }

    /** Questions the bank has more than it must have; below zero when it has too few. */
    int spare() {
        return total() - minimum;
    }

    /** How much of the bank's bar is filled, 0 to 1. The bar is as long as the bank or the minimum, whichever is more. */
    double filled() {
        return total() / (double) Math.max(1, Math.max(total(), minimum));
    }

    /** Where the minimum is on the bank's bar, 0 to 1. */
    double minimumMark() {
        return minimum / (double) Math.max(1, Math.max(total(), minimum));
    }

    /** What the bank's bar says in words. */
    String totalNote() {
        int spare = spare();
        if (spare > 0) {
            return spare + " above the minimum of " + minimum;
        }
        if (spare == 0) {
            return "At the minimum of " + minimum + ". Add one before you delete.";
        }
        return -spare + " short of the minimum of " + minimum;
    }
}
