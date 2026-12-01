package Model;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Search and filter for the question list in the admin area (A-QM-2).
 * A question matches if the words typed appear in its text or its topic,
 * ignoring case, and it has the chosen level.
 */
public final class QuestionSearch {
    private QuestionSearch() { }

    /**
     * @param level empty for all levels
     * @param text  what the admin typed; blank shows everything
     * @return the matching questions, in the order of the bank
     */
    public static List<Question> filter(List<Question> questions, Optional<QuestionLevel> level, String text) {
        String[] words = text == null ? new String[0] : text.trim().toLowerCase(Locale.ROOT).split("\\s+");
        return questions.stream()
                .filter(q -> level.isEmpty() || q.level() == level.get())
                .filter(q -> matches(q, words))
                .toList();
    }

    /** Every typed word must appear in the text or the topic. */
    private static boolean matches(Question q, String[] words) {
        String haystack = (q.text() + " " + q.topic()).toLowerCase(Locale.ROOT);
        for (String w : words) {
            if (!w.isEmpty() && !haystack.contains(w)) {
                return false;
            }
        }
        return true;
    }
}
