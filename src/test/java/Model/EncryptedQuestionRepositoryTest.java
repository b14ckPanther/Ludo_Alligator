package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The encrypted question file of earlier versions: starting questions, save and delete rules (A-QM-6, A-QM-7). */
class EncryptedQuestionRepositoryTest {
    @TempDir
    Path dir;
    private EncryptedQuestionRepository repo;

    @BeforeEach
    void setUp() {
        repo = new EncryptedQuestionRepository(dir.resolve("questions.dat"));
    }

    /** How many questions a new bank starts with. */
    private static final int START = DefaultQuestions.all().size();

    private static Question newQuestion(QuestionLevel level, String text) {
        return new Question(0, level, "Testing", text, List.of("One", "Two", "Three", "Four"), 1);
    }

    @Test
    void missingFileStartsWithTheStartingQuestions() {
        assertEquals(START, repo.findAll().size());
        assertTrue(Files.exists(dir.resolve("questions.dat")));
    }

    @Test
    void fileCantBeReadAsPlainText() throws Exception {
        repo.createIfMissing();
        String raw = new String(Files.readAllBytes(dir.resolve("questions.dat")), StandardCharsets.ISO_8859_1);
        String someText = repo.findAll().get(0).text();
        assertFalse(raw.contains(someText));
    }

    @Test
    void newQuestionGetsTheNextIdAndIsSavedAtOnce() {
        Question saved = repo.save(newQuestion(QuestionLevel.HARD, "A new question?"));
        assertEquals(START + 1, saved.id());
        // a second repository on the same file sees it: it was written right away
        List<Question> again = new EncryptedQuestionRepository(dir.resolve("questions.dat")).findAll();
        assertEquals(START + 1, again.size());
        assertEquals(saved, again.get(START));
    }

    @Test
    void editKeepsTheIdAndReplacesTheQuestion() {
        Question first = repo.findAll().get(0);
        Question edited = new Question(first.id(), QuestionLevel.HARD, "Changed", "Changed text?",
                List.of("w", "x", "y", "z"), 3);
        repo.save(edited);
        assertEquals(START, repo.findAll().size());
        assertEquals(edited, repo.findAll().get(0));
    }

    @Test
    void textWithTabsAndNewLinesSurvives() {
        Question saved = repo.save(new Question(0, QuestionLevel.EASY, "Odd\ttopic", "Line one\nline two\\?",
                List.of("a\tb", "c", "d", "e"), 0));
        assertEquals(saved, repo.findAll().get(START));
    }

    @Test
    void editingAnUnknownIdIsRefused() {
        Question ghost = newQuestion(QuestionLevel.EASY, "Ghost?").withId(99);
        assertThrows(IllegalArgumentException.class, () -> repo.save(ghost));
    }

    @Test
    void deleteRefusedAtThirtyQuestions() {
        // delete down to the minimum first
        while (repo.findAll().size() > QuestionRepository.MIN_QUESTIONS) {
            List<Question> now = repo.findAll();
            repo.delete(now.stream().filter(q -> QuestionRepository.countByLevel(now).get(q.level()) > 10).findFirst().orElseThrow().id());
        }
        int id = repo.findAll().get(0).id();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> repo.delete(id));
        assertEquals(QuestionRepository.deleteProblem(repo.findAll(), id), e.getMessage());
        assertEquals(30, repo.findAll().size());
    }

    @Test
    void deleteWorksAboveThirty() {
        Question extra = repo.save(newQuestion(QuestionLevel.EASY, "Extra?"));
        assertNull(QuestionRepository.deleteProblem(repo.findAll(), extra.id()));
        repo.delete(extra.id());
        assertEquals(START, repo.findAll().size());
        assertTrue(repo.findAll().stream().noneMatch(q -> q.id() == extra.id()));
    }

    @Test
    void everyLevelKeepsTenQuestions() {
        for (int i = 1; i <= 10; i++) {
            repo.save(newQuestion(QuestionLevel.EASY, "Easy " + i + "?"));
        }
        for (QuestionLevel level : QuestionLevel.values()) {
            List<Question> of = repo.findAll().stream().filter(q -> q.level() == level).toList();
            for (Question q : of.subList(10, of.size())) {
                repo.delete(q.id());
            }
            int next = of.get(0).id();
            assertThrows(IllegalStateException.class, () -> repo.delete(next), level.toString());
        }
        assertEquals(30, repo.findAll().size());
    }

    @Test
    void theReasonNamesTheLevel() {
        repo.delete(repo.findAll().stream().filter(q -> q.level() == QuestionLevel.HARD).findFirst().orElseThrow().id());
        repo.delete(repo.findAll().stream().filter(q -> q.level() == QuestionLevel.HARD).findFirst().orElseThrow().id());
        repo.delete(repo.findAll().stream().filter(q -> q.level() == QuestionLevel.HARD).findFirst().orElseThrow().id());
        int hard = repo.findAll().stream().filter(q -> q.level() == QuestionLevel.HARD).findFirst().orElseThrow().id();
        assertEquals("Hard needs at least 10 questions. Add one to it first.", QuestionRepository.deleteProblem(repo.findAll(), hard));
    }

    @Test
    void countsQuestionsPerLevel() {
        var counts = QuestionRepository.countByLevel(repo.findAll());
        assertEquals(14, counts.get(QuestionLevel.EASY));
        assertEquals(13, counts.get(QuestionLevel.MEDIUM));
        assertEquals(13, counts.get(QuestionLevel.HARD));
    }
}
