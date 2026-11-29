package Model;

/**
 * Thrown when a question is not valid (SRS 3.1.1, A-QM-4).
 * It says which field is wrong so the wizard can mark it and keep the input.
 */
public class QuestionException extends RuntimeException {

    /** The question field that has the problem. */
    public enum Field { LEVEL, TOPIC, TEXT, ANSWER, CORRECT }

    private final Field field;
    private final int answer;

    public QuestionException(String message, Field field, int answer) {
        super(message);
        this.field = field;
        this.answer = answer;
    }

    public QuestionException(String message, Field field) {
        this(message, field, -1);
    }

    public Field field() {
        return field;
    }

    /** Index (0-3) of the answer with the problem, or -1 if it is not about one answer. */
    public int answer() {
        return answer;
    }
}
