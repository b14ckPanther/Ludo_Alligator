package Model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What makes a question valid (SRS 3.1.1, A-QM-4). */
class QuestionTest {
    private static final List<String> ANSWERS = List.of("Model", "View", "Controller", "Router");

    private static QuestionException invalid(QuestionLevel level, String topic, String text, List<String> answers,
                                             int correct) {
        return assertThrows(QuestionException.class, () -> new Question(0, level, topic, text, answers, correct));
    }

    @Test
    void validQuestionIsTrimmed() {
        Question q = new Question(3, QuestionLevel.EASY, " MVC ", " Which part holds the data? ",
                List.of(" Model", "View ", "Controller", "Router"), 0);
        assertEquals("MVC", q.topic());
        assertEquals("Which part holds the data?", q.text());
        assertEquals("Model", q.correctAnswer());
        assertTrue(q.isCorrect(0));
        assertFalse(q.isCorrect(1));
        assertFalse(q.isCorrect(-1)); // no answer in time counts as wrong
    }

    @Test
    void namesTheMissingLevel() {
        assertEquals(QuestionException.Field.LEVEL, invalid(null, "MVC", "Text?", ANSWERS, 0).field());
    }

    @Test
    void namesAnEmptyTopicOrText() {
        assertEquals(QuestionException.Field.TOPIC, invalid(QuestionLevel.EASY, "  ", "Text?", ANSWERS, 0).field());
        assertEquals(QuestionException.Field.TEXT, invalid(QuestionLevel.EASY, "MVC", "", ANSWERS, 0).field());
    }

    @Test
    void namesTheEmptyAnswer() {
        QuestionException e = invalid(QuestionLevel.EASY, "MVC", "Text?", Arrays.asList("a", "b", " ", "d"), 0);
        assertEquals(QuestionException.Field.ANSWER, e.field());
        assertEquals(2, e.answer());
        assertEquals("Answer C can't be empty", e.getMessage());
    }

    @Test
    void namesTheRepeatedAnswerIgnoringCase() {
        QuestionException e = invalid(QuestionLevel.EASY, "MVC", "Text?", List.of("Model", "View", "model ", "x"), 0);
        assertEquals(2, e.answer());
    }

    @Test
    void needsExactlyFourAnswers() {
        assertEquals(QuestionException.Field.ANSWER,
                invalid(QuestionLevel.EASY, "MVC", "Text?", List.of("a", "b", "c"), 0).field());
    }

    @Test
    void rightAnswerMustBeOneOfTheFour() {
        assertEquals(QuestionException.Field.CORRECT, invalid(QuestionLevel.EASY, "MVC", "Text?", ANSWERS, 4).field());
        assertEquals(QuestionException.Field.CORRECT, invalid(QuestionLevel.EASY, "MVC", "Text?", ANSWERS, -1).field());
    }

    @Test
    void startingBankHasFortyQuestionsOnEveryLevel() {
        List<Question> all = DefaultQuestions.all();
        assertEquals(40, all.size());
        for (QuestionLevel level : QuestionLevel.values()) {
            long count = all.stream().filter(q -> q.level() == level).count();
            assertTrue(count >= 13, level.displayName() + " has " + count);
        }
    }

    @Test
    void startingQuestionsAreAllDifferent() {
        List<Question> all = DefaultQuestions.all();
        assertEquals(all.size(), all.stream().map(Question::text).distinct().count());
        assertEquals(all.size(), all.stream().map(Question::id).distinct().count());
    }
}
