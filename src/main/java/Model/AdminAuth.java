package Model;

import java.io.UncheckedIOException;
import java.util.function.LongSupplier;

/**
 * Admin sign-in and password change (A-AUT-1 to A-AUT-3).
 *
 * <p>After 5 wrong tries in a row, sign-in is locked for 30 seconds. The
 * message never says if the username or the password was wrong.
 */
public final class AdminAuth {
    public static final int MAX_ATTEMPTS = 5;
    public static final long LOCK_MILLIS = 30_000;
    public static final int MIN_PASSWORD = 8;

    /** What happened on a sign-in try. */
    public enum Status { SIGNED_IN, MUST_CHANGE_PASSWORD, WRONG, LOCKED, UNREADABLE }

    /**
     * @param attemptsLeft tries left before the lock (for WRONG)
     * @param secondsLeft  seconds until sign-in opens again (for LOCKED)
     */
    public record Result(Status status, int attemptsLeft, int secondsLeft) {
        public boolean ok() {
            return status == Status.SIGNED_IN || status == Status.MUST_CHANGE_PASSWORD;
        }

        /** The text for the sign-in screen (SRS 3.1.1). */
        public String message() {
            return switch (status) {
                case SIGNED_IN, MUST_CHANGE_PASSWORD -> "";
                case WRONG -> "Wrong username or password. " + attemptsLeft
                        + (attemptsLeft == 1 ? " try left." : " tries left.");
                case UNREADABLE -> "The admin account file can't be read, so nobody can sign in.";
                case LOCKED -> "Too many wrong tries. Try again in " + secondsLeft + " seconds.";
            };
        }
    }

    private final AdminAccountStore store;
    private final LongSupplier clock;
    private int failures;
    private long lockedUntil;

    public AdminAuth(AdminAccountStore store) {
        this(store, System::currentTimeMillis);
    }

    /** The clock can be replaced in tests, so they don't wait 30 seconds. */
    AdminAuth(AdminAccountStore store, LongSupplier clock) {
        this.store = store;
        this.clock = clock;
    }

    public Result signIn(String username, char[] password) {
        long now = clock.getAsLong();
        if (now < lockedUntil) {
            return new Result(Status.LOCKED, 0, (int) Math.ceil((lockedUntil - now) / 1000.0));
        }
        AdminAccount account;
        try {
            account = store.load();
        } catch (IllegalStateException | UncheckedIOException e) {
            return new Result(Status.UNREADABLE, MAX_ATTEMPTS - failures, 0);
        }
        // the password is checked even if the username is wrong, so both take the same time
        boolean passwordOk = account.checkPassword(password == null ? new char[0] : password);
        boolean userOk = username != null && username.trim().equalsIgnoreCase(account.username());
        if (userOk && passwordOk) {
            failures = 0;
            return new Result(account.mustChangePassword() ? Status.MUST_CHANGE_PASSWORD : Status.SIGNED_IN, 0, 0);
        }
        failures++;
        if (failures >= MAX_ATTEMPTS) {
            failures = 0;
            lockedUntil = now + LOCK_MILLIS;
            return new Result(Status.LOCKED, 0, (int) (LOCK_MILLIS / 1000));
        }
        return new Result(Status.WRONG, MAX_ATTEMPTS - failures, 0);
    }

    /**
     * Sets a new password (A-AUT-2). Returns null if it was saved, or the
     * reason it was refused.
     */
    public String changePassword(char[] newPassword, char[] repeat) {
        String problem = checkNewPassword(newPassword, repeat);
        if (problem != null) {
            return problem;
        }
        AdminAccount account = store.load();
        if (account.checkPassword(newPassword)) {
            return "The new password must be different from the current one";
        }
        store.save(AdminAccount.withPassword(account.username(), newPassword, false));
        return null;
    }

    /** At least 8 characters with a letter and a digit, typed the same twice. */
    static String checkNewPassword(char[] password, char[] repeat) {
        if (password == null || password.length < MIN_PASSWORD) {
            return "The password needs at least " + MIN_PASSWORD + " characters";
        }
        boolean letter = false;
        boolean digit = false;
        for (char c : password) {
            letter |= Character.isLetter(c);
            digit |= Character.isDigit(c);
        }
        if (!letter || !digit) {
            return "The password needs at least one letter and one digit";
        }
        if (!java.util.Arrays.equals(password, repeat)) {
            return "The two passwords are not the same";
        }
        return null;
    }
}
