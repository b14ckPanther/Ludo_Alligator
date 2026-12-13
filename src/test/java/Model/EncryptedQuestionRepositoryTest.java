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

/** The encrypted question bank: starting questions, save and delete rules (DB-4, A-QM-6, A-QM-7). */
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
        while (repo.findAll().size() > EncryptedQuestionRepository.MIN_QUESTIONS) {
            repo.delete(repo.findAll().get(repo.findAll().size() - 1).id());
        }
        int id = repo.findAll().get(0).id();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> repo.delete(id));
        assertEquals(EncryptedQuestionRepository.deleteProblem(repo.findAll(), id), e.getMessage());
        assertEquals(30, repo.findAll().size());
    }

    @Test
    void deleteWorksAboveThirty() {
        Question extra = repo.save(newQuestion(QuestionLevel.EASY, "Extra?"));
        assertNull(EncryptedQuestionRepository.deleteProblem(repo.findAll(), extra.id()));
        repo.delete(extra.id());
        assertEquals(START, repo.findAll().size());
        assertTrue(repo.findAll().stream().noneMatch(q -> q.id() == extra.id()));
    }

    @Test
    void lastQuestionOfALevelCantBeDeleted() {
        // 31 easy, 1 medium, 1 hard
        List<Question> bank = new java.util.ArrayList<>();
        for (int i = 1; i <= 31; i++) {
            bank.add(newQuestion(QuestionLevel.EASY, "Easy " + i + "?").withId(i));
        }
        bank.add(newQuestion(QuestionLevel.MEDIUM, "Medium?").withId(32));
        bank.add(newQuestion(QuestionLevel.HARD, "Hard?").withId(33));
        assertTrue(EncryptedQuestionRepository.deleteProblem(bank, 32).contains("last medium"));
        assertNull(EncryptedQuestionRepository.deleteProblem(bank, 5));
    }

    @Test
    void countsQuestionsPerLevel() {
        var counts = EncryptedQuestionRepository.countByLevel(repo.findAll());
        assertEquals(14, counts.get(QuestionLevel.EASY));
        assertEquals(13, counts.get(QuestionLevel.MEDIUM));
        assertEquals(13, counts.get(QuestionLevel.HARD));
    }
}
