package Model;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The 40 starting questions: enough of them, every level, no repeats, the course topics. */
class DefaultQuestionsTest {
    private final List<Question> all = DefaultQuestions.all();

    @Test
    void theBankStartsWithFortyQuestions() {
        assertEquals(40, all.size());
    }

    @Test
    void everyLevelHasAtLeastThirteen() {
        Map<QuestionLevel, Integer> count = EncryptedQuestionRepository.countByLevel(all);
        for (QuestionLevel level : QuestionLevel.values()) {
            assertTrue(count.getOrDefault(level, 0) >= 13, level + " has only " + count.get(level));
        }
    }

    @Test
    void noQuestionIsAskedTwice() {
        Set<String> seen = new HashSet<>();
        for (Question q : all) {
            assertTrue(seen.add(q.text().toLowerCase()), "asked twice: " + q.text());
        }
    }

    @Test
    void idsGoFromOneToForty() {
        for (int i = 0; i < all.size(); i++) {
            assertEquals(i + 1, all.get(i).id());
        }
    }

    @Test
    void everyQuestionHasFourDifferentAnswers() {
        for (Question q : all) {
            assertEquals(Question.ANSWERS, new HashSet<>(q.answers()).size(), q.text());
        }
    }

    @Test
    void theRightAnswerIsNotAlwaysOnTheSameLetter() {
        Set<Integer> letters = new HashSet<>();
        for (Question q : all) {
            letters.add(q.correctIndex());
        }
        assertEquals(Question.ANSWERS, letters.size());
    }

    /** The topics the course asks the questions to come from. */
    @Test
    void theCourseTopicsAreAllThere() {
        Set<String> topics = new HashSet<>();
        for (Question q : all) {
            topics.add(q.topic());
        }
        for (String topic : List.of("Process models", "Requirements", "Reviews", "Architecture", "Testing",
                "Maintenance")) {
            assertTrue(topics.contains(topic), "no question about " + topic);
        }
    }
}
