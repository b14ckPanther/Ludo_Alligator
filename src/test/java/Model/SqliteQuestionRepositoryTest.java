package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The question bank in SQLite: starting questions, moving the old file in, save and delete, encryption (DB-4, SEC-1). */
class SqliteQuestionRepositoryTest {
    @TempDir
    Path dir;
    private Path db;
    private SqliteQuestionRepository repo;

    /** How many questions a new bank starts with. */
    private static final int START = DefaultQuestions.all().size();

    @BeforeEach
    void setUp() {
        db = dir.resolve("questions.db");
        repo = new SqliteQuestionRepository(db, dir.resolve("questions.dat"));
    }

    private static Question newQuestion(QuestionLevel level, String text) {
        return new Question(0, level, "Testing", text, List.of("One", "Two", "Three", "Four"), 1);
    }

    private Connection sql() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath());
    }

    @Test
    void missingDatabaseStartsWithTheStartingQuestions() {
        List<Question> all = repo.findAll();
        assertEquals(DefaultQuestions.all(), all);
        assertTrue(Files.exists(db));
        assertFalse(Files.exists(dir.resolve("questions.db.new")));
    }

    @Test
    void itIsARealSqliteTableThatSqlCanCount() throws Exception {
        repo.createIfMissing();
        try (Connection c = sql(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT level, COUNT(*) FROM questions GROUP BY level ORDER BY level")) {
            var counts = QuestionRepository.countByLevel(DefaultQuestions.all());
            int rows = 0;
            while (r.next()) {
                assertEquals(counts.get(QuestionLevel.valueOf(r.getString(1))), r.getInt(2));
                rows++;
            }
            assertEquals(3, rows);
        }
    }

    @Test
    void theDatabaseRefusesAnUnknownLevel() throws Exception {
        repo.createIfMissing();
        try (Connection c = sql(); Statement s = c.createStatement()) {
            assertThrows(SQLException.class, () -> s.executeUpdate(
                    "UPDATE questions SET level = 'IMPOSSIBLE' WHERE id = 1"));
        }
    }

    @Test
    void questionsAndAnswersCantBeReadInTheFile() throws Exception {
        repo.createIfMissing();
        String raw = new String(Files.readAllBytes(db), StandardCharsets.ISO_8859_1);
        Question first = repo.findAll().get(0);
        assertFalse(raw.contains(first.text()));
        assertFalse(raw.contains(first.answers().get(first.correctIndex())));
    }

    @Test
    void aCellChangedOutsideTheGameIsRefused() throws Exception {
        repo.createIfMissing();
        try (Connection c = sql(); Statement s = c.createStatement()) {
            // copy question 2's right answer over question 1's: the cell is tied to its row, so it is refused
            s.executeUpdate("UPDATE questions SET correct = (SELECT correct FROM questions WHERE id = 2) WHERE id = 1");
        }
        IllegalStateException e = assertThrows(IllegalStateException.class, repo::findAll);
        assertTrue(e.getMessage().contains("changed outside the game"));
    }

    @Test
    void theOldEncryptedFileIsMovedInOnTheFirstStart() {
        EncryptedQuestionRepository old = new EncryptedQuestionRepository(dir.resolve("questions.dat"));
        Question added = old.save(newQuestion(QuestionLevel.HARD, "Added by the admin last week?"));
        List<Question> before = old.findAll();
        assertEquals(before, repo.findAll());
        assertTrue(repo.findAll().contains(added));
    }

    @Test
    void newQuestionGetsTheNextIdAndIsSavedAtOnce() {
        Question saved = repo.save(newQuestion(QuestionLevel.HARD, "A new question?"));
        assertEquals(START + 1, saved.id());
        // a second repository on the same database sees it: it was written right away
        List<Question> again = new SqliteQuestionRepository(db).findAll();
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
    void textWithQuotesTabsAndNewLinesSurvives() {
        Question saved = repo.save(new Question(0, QuestionLevel.EASY, "It's\ttopic", "Line one\nline 'two'; DROP TABLE questions;--?",
                List.of("a\tb", "\"c\"", "d", "ע"), 0));
        assertEquals(saved, repo.findAll().get(START));
    }

    @Test
    void editingAnUnknownIdIsRefused() {
        Question ghost = newQuestion(QuestionLevel.EASY, "Ghost?").withId(99);
        assertThrows(IllegalArgumentException.class, () -> repo.save(ghost));
    }

    @Test
    void deleteRefusedAtThirtyQuestions() {
        while (repo.findAll().size() > QuestionRepository.MIN_QUESTIONS) {
            List<Question> now = repo.findAll();
            repo.delete(now.stream().filter(q -> QuestionRepository.countByLevel(now).get(q.level()) > 10).findFirst().orElseThrow().id());
        }
        int id = repo.findAll().get(0).id();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> repo.delete(id));
        assertEquals(QuestionRepository.deleteProblem(repo.findAll(), id), e.getMessage());
        assertEquals(QuestionRepository.MIN_QUESTIONS, repo.findAll().size());
    }

    @Test
    void deleteWorksAboveThirty() {
        Question extra = repo.save(newQuestion(QuestionLevel.EASY, "Extra?"));
        repo.delete(extra.id());
        assertEquals(START, repo.findAll().size());
        assertTrue(repo.findAll().stream().noneMatch(q -> q.id() == extra.id()));
    }
}
