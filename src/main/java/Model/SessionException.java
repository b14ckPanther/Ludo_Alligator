package Model;

/**
 * Thrown when the question bank is used without a valid admin session
 * (A-AUT-5): the admin never signed in, signed out, or the session timed out.
 */
public final class SessionException extends RuntimeException {
    public SessionException() {
        super("Your admin session has ended. Please sign in again.");
    }
}
