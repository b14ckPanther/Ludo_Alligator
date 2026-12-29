package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** What the bank refuses to save (A-QM-4, A-QM-6). */
class QuestionRulesTest {
    @TempDir
    Path dir;
    private SqliteQuestionRepository repo;

    @BeforeEach
    void open() {
        repo = new SqliteQuestionRepository(dir.resolve("questions.db"));
    }

    private static Question question(int id, QuestionLevel level, String topic, String text, String answer) {
        return new Question(id, level, topic, text, List.of("One", "Two", answer, "Four"), 0);
    }

    private QuestionException refused(Question q) {
        int before = repo.findAll().size();
        QuestionException e = assertThrows(QuestionException.class, () -> repo.save(q));
        assertEquals(before, repo.findAll().size());
        return e;
    }

    private static Question easy(String topic, String text, String answer) {
        return question(0, QuestionLevel.EASY, topic, text, answer);
    }

    @Test
    void everyStartingQuestionKeepsTheRules() {
        for (Question q : repo.findAll()) {
            assertDoesNotThrow(() -> repo.save(q), q.toString());
        }
    }

    @Test
    void textsHaveALongestLength() {
        repo.save(easy("t".repeat(40), "q".repeat(160), "a".repeat(80)));
        assertEquals(QuestionException.Field.TOPIC, refused(easy("t".repeat(41), "A question?", "Three")).field());
        assertEquals(QuestionException.Field.TEXT, refused(easy("UML", "r".repeat(161), "Three")).field());
        QuestionException answer = refused(easy("UML", "A question?", "a".repeat(81)));
        assertEquals("Answer C can have at most 80 characters", answer.getMessage());
        assertEquals(2, answer.answer());
    }

    @Test
    void signsAreNotAQuestion() {
        assertEquals("The topic needs letters", refused(easy(";;''", "A question?", "Three")).getMessage());
        assertEquals("Write a whole question", refused(easy("UML", "????????", "Three")).getMessage());
        assertEquals("Write a whole question", refused(easy("UML", "Why?", "Three")).getMessage());
        assertEquals("Answer C needs letters or numbers", refused(easy("UML", "A question?", ";;;")).getMessage());
        repo.save(easy("Testing", "How many are there?", "3"));
        repo.save(easy("Testing", "What?", "3"));
    }

    @Test
    void theSameQuestionIsNotSavedTwice() {
        Question first = repo.save(easy("UML", "Is this new?", "Three"));
        assertEquals("Question #" + first.id() + " already asks this", refused(easy("UML", " is  THIS new? ", "Three")).getMessage());
        repo.save(question(first.id(), QuestionLevel.EASY, "UML", "Is this new?", "Another"));
    }

    @Test
    void movingAQuestionCantEmptyItsLevel() {
        List<Question> hard = repo.findAll().stream().filter(q -> q.level() == QuestionLevel.HARD).toList();
        int moved = 0;
        QuestionException stopped = null;
        for (Question q : hard) {
            try {
                repo.save(new Question(q.id(), QuestionLevel.EASY, q.topic(), q.text(), q.answers(), q.correctIndex()));
                moved++;
            } catch (QuestionException e) {
                stopped = e;
            }
        }
        assertEquals(hard.size() - 10, moved);
        assertEquals(QuestionException.Field.LEVEL, stopped.field());
        assertEquals("Hard needs at least 10 questions. Add one to it first.", stopped.getMessage());
        // the text of a question can still be changed at the minimum
        Question left = repo.findAll().stream().filter(q -> q.level() == QuestionLevel.HARD).findFirst().orElseThrow();
        repo.save(question(left.id(), QuestionLevel.HARD, "UML", "Changed at the minimum?", "Three"));
        assertEquals(10, QuestionRepository.countByLevel(repo.findAll()).get(QuestionLevel.HARD));
    }

    @Test
    void aFullBankTakesNoMore() {
        List<Question> bank = new ArrayList<>();
        for (int i = 1; i <= QuestionRepository.MAX_QUESTIONS; i++) {
            bank.add(question(i, QuestionLevel.EASY, "UML", "Number " + i + "?", "Three"));
        }
        Question extra = easy("UML", "One more?", "Three");
        assertEquals("The bank is full: 1000 questions",
                assertThrows(QuestionException.class, () -> QuestionRules.check(bank, extra)).getMessage());
        assertDoesNotThrow(() -> QuestionRules.check(bank, question(5, QuestionLevel.EASY, "UML", "Changed five?", "Three")));
    }

    @Test
    void twoRepositoriesSaveAtTheSameTime() throws Exception {
        repo.createIfMissing();
        SqliteQuestionRepository other = new SqliteQuestionRepository(dir.resolve("questions.db"));
        List<Thread> both = new ArrayList<>();
        for (SqliteQuestionRepository one : List.of(repo, other)) {
            String who = one == repo ? "first" : "second";
            Thread t = new Thread(() -> {
                for (int i = 0; i < 10; i++) {
                    one.save(easy("UML", "From the " + who + " number " + i + "?", "Three"));
                }
            });
            both.add(t);
            t.start();
        }
        for (Thread t : both) {
            t.join();
        }
        assertEquals(60, repo.findAll().size());
    }
}
