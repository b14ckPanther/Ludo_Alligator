package View;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A film that would not start is tried again a few times, and then the game goes on. */
class FilmTriesTest {
    @Test
    void everyWaitIsLongerThanTheOneBefore() {
        FilmTries tries = new FilmTries();
        int before = 0;
        for (int i = 0; i < 4; i++) {
            int wait = tries.nextWait();
            assertTrue(wait > before, "try " + i + " waits " + wait);
            before = wait;
        }
        assertEquals(4, tries.used());
    }

    @Test
    void afterTheLastTryTheGameGoesOn() {
        FilmTries tries = new FilmTries();
        int all = 0;
        for (int wait; (wait = tries.nextWait()) >= 0;) {
            all += wait;
        }
        assertTrue(all <= 5000, "nobody waits longer than 5 seconds: " + all);
        assertEquals(-1, tries.nextWait());
        assertEquals(4, tries.used());
    }
}
