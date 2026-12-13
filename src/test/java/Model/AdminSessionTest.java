package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The admin session and the question bank proxy (Proxy pattern, A-AUT-4, A-AUT-5). */
class AdminSessionTest {
    private static final long MINUTE = 60_000;
    private long now;
    private AdminSession session;

    @TempDir
    Path dir;

    @BeforeEach
    void setUp() {
        now = 0;
        session = new AdminSession(() -> now, 10 * MINUTE);
    }

    @Test
    void noSessionBeforeSignIn() {
        assertFalse(session.isValid());
        assertEquals(0, session.millisLeft());
    }

    @Test
    void endsAfterTenMinutesWithoutActivity() {
        session.start();
        now = 9 * MINUTE;
        assertTrue(session.isValid());
        now = 10 * MINUTE;
        assertFalse(session.isValid());
    }

    @Test
    void activityStartsTheTenMinutesAgain() {
        session.start();
        now = 9 * MINUTE;
        session.touch();
        now = 18 * MINUTE;
        assertTrue(session.isValid());
        assertEquals(MINUTE, session.millisLeft());
    }

    @Test
    void timedOutSessionStaysEnded() {
        session.start();
        now = 11 * MINUTE;
        session.touch();
        assertFalse(session.isValid());
    }

    @Test
    void signOutEndsAtOnce() {
        session.start();
        session.end();
        assertFalse(session.isValid());
    }

    @Test
    void proxyRefusesEverythingWithoutASession() {
        QuestionRepository proxy = new SessionQuestionRepository(
                new EncryptedQuestionRepository(dir.resolve("q.dat")), session);
        assertThrows(SessionException.class, proxy::findAll);
        assertThrows(SessionException.class, () -> proxy.delete(1));
        Question q = new Question(0, QuestionLevel.EASY, "T", "Text?", List.of("a", "b", "c", "d"), 0);
        assertThrows(SessionException.class, () -> proxy.save(q));
    }

    @Test
    void proxyPassesCallsOnAndKeepsTheSessionOpen() {
        QuestionRepository proxy = new SessionQuestionRepository(
                new EncryptedQuestionRepository(dir.resolve("q.dat")), session);
        session.start();
        now = 9 * MINUTE;
        assertEquals(DefaultQuestions.all().size(), proxy.findAll().size());
        now = 18 * MINUTE; // still open: reading counted as activity
        assertEquals(DefaultQuestions.all().size(), proxy.findAll().size());
        now = 29 * MINUTE;
        assertThrows(SessionException.class, proxy::findAll);
    }
}
