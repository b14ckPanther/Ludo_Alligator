package Model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where the questions are kept (Repository pattern, SDP 6.2). The game and
 * the wizard only use this interface, so they don't care that the bank is
 * an SQLite database (DB-4).
 */
public interface QuestionRepository {
    /** The bank never gets smaller than this (A-QM-6). */
    int MIN_QUESTIONS = 30;

    /** Every question of the bank, by id. */
    List<Question> findAll();

    /**
     * Adds a question (id 0) or replaces the one with the same id, and saves
     * the bank right away (A-QM-7). Returns the question as saved, with its id.
     */
    Question save(Question question);

    /**
     * Deletes a question. Refused if the bank would have fewer than the
     * minimum questions or a level would be left empty (A-QM-6).
     *
     * @throws IllegalStateException if the delete is refused
     */
    void delete(int id);

    /**
     * Why question {@code id} can't be deleted from {@code questions}, or null
     * if it can (A-QM-6): the bank keeps at least {@link #MIN_QUESTIONS}
     * questions and at least one question of every level. The admin screen
     * asks this first, so it can explain before asking to confirm.
     */
    static String deleteProblem(List<Question> questions, int id) {
        Question question = null;
        for (Question q : questions) {
            if (q.id() == id) {
                question = q;
            }
        }
        if (question == null) {
            return "There is no question #" + id + ".";
        }
        if (questions.size() <= MIN_QUESTIONS) {
            return "The bank needs at least " + MIN_QUESTIONS + " questions. Add a question before deleting one.";
        }
        if (countByLevel(questions).get(question.level()) <= 1) {
            return "This is the last " + question.level().displayName().toLowerCase()
                    + " question. A level can't be left empty.";
        }
        return null;
    }

    /** Number of questions of every level (A-QM-1). */
    static Map<QuestionLevel, Integer> countByLevel(List<Question> questions) {
        Map<QuestionLevel, Integer> counts = new EnumMap<>(QuestionLevel.class);
        for (QuestionLevel level : QuestionLevel.values()) {
            counts.put(level, 0);
        }
        for (Question q : questions) {
            counts.merge(q.level(), 1, Integer::sum);
        }
        return counts;
    }
}
