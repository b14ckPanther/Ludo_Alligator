package Model;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * One question of the bank: level, topic, text and four answers, one of
 * them correct (SRS 3.1.1). A question can't be made with invalid fields,
 * so a game never draws a broken one (A-QM-4).
 */
public final class Question {
    public static final int ANSWERS = 4;
    private static final String LETTERS = "ABCD";

    private final int id;
    private final QuestionLevel level;
    private final String topic;
    private final String text;
    private final List<String> answers;
    private final int correct;

    /**
     * @param id      number of the question in the bank (0 for a new one, the bank gives it a number)
     * @param correct index of the right answer, 0-3
     * @throws QuestionException if a field is not valid
     */
    public Question(int id, QuestionLevel level, String topic, String text, List<String> answers, int correct) {
        if (level == null) {
            throw new QuestionException("Choose a level", QuestionException.Field.LEVEL);
        }
        if (topic == null || topic.isBlank()) {
            throw new QuestionException("The question needs a topic", QuestionException.Field.TOPIC);
        }
        if (text == null || text.isBlank()) {
            throw new QuestionException("The question text can't be empty", QuestionException.Field.TEXT);
        }
        if (answers == null || answers.size() != ANSWERS) {
            throw new QuestionException("A question needs exactly four answers", QuestionException.Field.ANSWER);
        }
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < ANSWERS; i++) {
            String a = answers.get(i);
            if (a == null || a.isBlank()) {
                throw new QuestionException("Answer " + letter(i) + " can't be empty", QuestionException.Field.ANSWER, i);
            }
            if (!seen.add(a.trim().toLowerCase(Locale.ROOT))) {
                throw new QuestionException("Answer " + letter(i) + " is the same as another answer",
                        QuestionException.Field.ANSWER, i);
            }
        }
        if (correct < 0 || correct >= ANSWERS) {
            throw new QuestionException("Mark which answer is correct", QuestionException.Field.CORRECT);
        }
        this.id = id;
        this.level = level;
        this.topic = topic.trim();
        this.text = text.trim();
        this.answers = answers.stream().map(String::trim).toList();
        this.correct = correct;
    }

    /** A, B, C or D for answer 0-3. */
    public static char letter(int index) {
        return LETTERS.charAt(index);
    }

    /** The same question with another id, used by the bank when it saves a new question. */
    public Question withId(int newId) {
        return new Question(newId, level, topic, text, answers, correct);
    }

    public int id() {
        return id;
    }

    public QuestionLevel level() {
        return level;
    }

    public String topic() {
        return topic;
    }

    public String text() {
        return text;
    }

    /** The four answers, A to D. */
    public List<String> answers() {
        return answers;
    }

    /** Index (0-3) of the right answer. */
    public int correctIndex() {
        return correct;
    }

    public String correctAnswer() {
        return answers.get(correct);
    }

    /** True if the chosen answer (0-3) is the right one. -1 means no answer in time, which counts as wrong. */
    public boolean isCorrect(int chosen) {
        return chosen == correct;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Question q && q.id == id && q.level == level && q.topic.equals(topic)
                && q.text.equals(text) && q.answers.equals(answers) && q.correct == correct;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, level, topic, text, answers, correct);
    }

    @Override
    public String toString() {
        return "#" + id + " " + level.displayName() + " (" + topic + "): " + text;
    }
}
