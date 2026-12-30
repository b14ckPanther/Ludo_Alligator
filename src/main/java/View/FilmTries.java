package View;

/**
 * How often a film that would not start is tried again, and how long to wait before each try.
 *
 * <p>On Windows JavaFX sometimes says ERROR_MEDIA_INVALID about a film that is fine (JDK-8179616,
 * still open). A new player after a short wait plays it in most cases.
 */
final class FilmTries {
    private static final int[] WAITS_MS = {300, 700, 1200, 2000};

    private int used;

    /** Milliseconds to wait before the next try, or -1 when there are no tries left. */
    int nextWait() {
        return used < WAITS_MS.length ? WAITS_MS[used++] : -1;
    }

    /** How many times the film was tried again. */
    int used() {
        return used;
    }
}
