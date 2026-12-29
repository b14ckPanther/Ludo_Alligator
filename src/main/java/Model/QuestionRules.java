package Model;

import java.util.List;
import java.util.Locale;

/**
 * What a question needs to be saved in the bank (A-QM-4, A-QM-6), more than a {@link Question} needs to exist.
 * They are not checked when the bank is read, so a bank of an earlier version always opens.
 */
public final class QuestionRules {
    public static final int MAX_TOPIC = 40;
    public static final int MAX_TEXT = 160;
    public static final int MAX_ANSWER = 80;
    static final int MIN_TEXT = 5;

    private QuestionRules() { }

    /** @throws QuestionException with the first problem, if the question can't be saved in this bank */
    static void check(List<Question> bank, Question q) {
        if (q.topic().length() > MAX_TOPIC) {
            throw new QuestionException("The topic can have at most " + MAX_TOPIC + " characters", QuestionException.Field.TOPIC);
        }
        if (q.topic().chars().noneMatch(Character::isLetter)) {
            throw new QuestionException("The topic needs letters", QuestionException.Field.TOPIC);
        }
        if (q.text().length() > MAX_TEXT) {
            throw new QuestionException("The question can have at most " + MAX_TEXT + " characters", QuestionException.Field.TEXT);
        }
        if (q.text().length() < MIN_TEXT || q.text().chars().noneMatch(Character::isLetter)) {
            throw new QuestionException("Write a whole question", QuestionException.Field.TEXT);
        }
        checkAnswers(q);
        checkBank(bank, q);
    }

    private static void checkAnswers(Question q) {
        for (int i = 0; i < Question.ANSWERS; i++) {
            String answer = q.answers().get(i);
            if (answer.length() > MAX_ANSWER) {
                throw new QuestionException("Answer " + Question.letter(i) + " can have at most " + MAX_ANSWER + " characters",
                        QuestionException.Field.ANSWER, i);
            }
            if (answer.chars().noneMatch(Character::isLetterOrDigit)) {
                throw new QuestionException("Answer " + Question.letter(i) + " needs letters or numbers",
                        QuestionException.Field.ANSWER, i);
            }
        }
    }

    /** The same question isn't there twice, and moving one to another level leaves enough in its old level. */
    private static void checkBank(List<Question> bank, Question q) {
        Question before = null;
        for (Question other : bank) {
            if (other.id() == q.id()) {
                before = other;
            } else if (same(other.text()).equals(same(q.text()))) {
                throw new QuestionException("Question #" + other.id() + " already asks this", QuestionException.Field.TEXT);
            }
        }
        if (before == null && bank.size() >= QuestionRepository.MAX_QUESTIONS) {
            throw new QuestionException("The bank is full: " + QuestionRepository.MAX_QUESTIONS + " questions",
                    QuestionException.Field.TEXT);
        }
        if (before != null && before.level() != q.level()
                && QuestionRepository.countByLevel(bank).get(before.level()) <= QuestionRepository.MIN_PER_LEVEL) {
            throw new QuestionException(QuestionRepository.tooFew(before.level()), QuestionException.Field.LEVEL);
        }
    }

    private static String same(String text) {
        return text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
