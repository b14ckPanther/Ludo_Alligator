package Model;

import java.util.function.LongSupplier;

/**
 * The admin's session (A-AUT-4). It starts at sign-in and ends on sign-out
 * or after 10 minutes without activity. Every action in the admin area
 * calls {@link #touch()}, which starts the 10 minutes again.
 */
public final class AdminSession {
    public static final long TIMEOUT_MILLIS = 10 * 60 * 1000L;

    private final LongSupplier clock;
    private final long timeout;
    private boolean open;
    private long lastActivity;

    public AdminSession() {
        this(System::currentTimeMillis, TIMEOUT_MILLIS);
    }

    /** The clock and the timeout can be replaced in tests, so they don't wait 10 minutes. */
    AdminSession(LongSupplier clock, long timeout) {
        this.clock = clock;
        this.timeout = timeout;
    }

    /** Starts a new session after a successful sign-in. */
    public void start() {
        open = true;
        lastActivity = clock.getAsLong();
    }

    /** Sign-out: the session ends now. */
    public void end() {
        open = false;
    }

    /** True if the admin signed in and was active in the last 10 minutes. */
    public boolean isValid() {
        if (open && clock.getAsLong() - lastActivity >= timeout) {
            open = false; // timed out: it stays ended, touch() can't open it again
        }
        return open;
    }

    /** The admin did something: the 10 minutes start again. Does nothing without a valid session. */
    public void touch() {
        if (isValid()) {
            lastActivity = clock.getAsLong();
        }
    }

    /** Milliseconds until the session times out, 0 if it isn't valid. */
    public long millisLeft() {
        return isValid() ? Math.max(0, timeout - (clock.getAsLong() - lastActivity)) : 0;
    }
}
