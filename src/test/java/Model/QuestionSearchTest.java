package Model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Search and level filter of the question bank screen (A-QM-2). */
class QuestionSearchTest {
    private final List<Question> bank = List.of(
            new Question(1, QuestionLevel.EASY, "Scrum", "Who owns the product backlog?", List.of("a", "b", "c", "d"), 0),
            new Question(2, QuestionLevel.MEDIUM, "UML", "What does a hollow triangle show?", List.of("a", "b", "c", "d"), 0),
            new Question(3, QuestionLevel.HARD, "Scrum", "How long is a sprint at most?", List.of("a", "b", "c", "d"), 0));

    private List<Integer> ids(Optional<QuestionLevel> level, String text) {
        return QuestionSearch.filter(bank, level, text).stream().map(Question::id).toList();
    }

    @Test
    void blankSearchShowsEverythingInOrder() {
        assertEquals(List.of(1, 2, 3), ids(Optional.empty(), ""));
        assertEquals(List.of(1, 2, 3), ids(Optional.empty(), "   "));
        assertEquals(List.of(1, 2, 3), ids(Optional.empty(), null));
    }

    @Test
    void findsTextOrTopicIgnoringCase() {
        assertEquals(List.of(1, 3), ids(Optional.empty(), "SCRUM"));
        assertEquals(List.of(2), ids(Optional.empty(), "triangle"));
    }

    @Test
    void everyWordMustMatch() {
        assertEquals(List.of(3), ids(Optional.empty(), "scrum   sprint"));
    }

    @Test
    void levelAndTextTogether() {
        assertEquals(List.of(3), ids(Optional.of(QuestionLevel.HARD), "scrum"));
        assertEquals(List.of(2), ids(Optional.of(QuestionLevel.MEDIUM), ""));
        assertTrue(ids(Optional.of(QuestionLevel.EASY), "triangle").isEmpty());
    }
}
