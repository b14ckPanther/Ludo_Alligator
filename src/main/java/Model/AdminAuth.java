package Model;

import java.io.UncheckedIOException;
import java.util.function.LongSupplier;

/**
 * Admin sign-in and password change (A-AUT-1 to A-AUT-3).
 *
 * <p>After 5 wrong tries in a row, sign-in is locked for 30 seconds, also
 * when the game is closed and opened again in between. The message never says if the username or the password was wrong.
 */
public final class AdminAuth {
    public static final int MAX_ATTEMPTS = 5;
    public static final long LOCK_MILLIS = 30_000;
    public static final int MIN_PASSWORD = 8;
    public static final int MAX_PASSWORD = 64;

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
    /** The wrong tries are kept in the account file, so a new start of the game doesn't clear them. */
    private final boolean keepsTries;
    /** Null until the first sign-in. */
    private SignInTries tries;

    public AdminAuth(AdminAccountStore store) {
        this(store, System::currentTimeMillis, true);
    }

    /** The clock can be replaced in tests, so they don't wait 30 seconds. */
    AdminAuth(AdminAccountStore store, LongSupplier clock) {
        this(store, clock, false);
    }

    AdminAuth(AdminAccountStore store, LongSupplier clock, boolean keepsTries) {
        this.store = store;
        this.clock = clock;
        this.keepsTries = keepsTries;
    }

    public Result signIn(String username, char[] password) {
        long now = clock.getAsLong();
        AdminAccount account;
        try {
            account = store.load();
            if (tries == null) {
                tries = keepsTries ? store.loadTries() : SignInTries.NONE;
            }
        } catch (IllegalStateException | UncheckedIOException e) {
            return new Result(Status.UNREADABLE, tries == null ? MAX_ATTEMPTS : tries.left(), 0);
        }
        tries = tries.notLongerThanALock(now);
        if (tries.isLocked(now)) {
            return new Result(Status.LOCKED, 0, (int) Math.ceil((tries.lockedUntil() - now) / 1000.0));
        }
        // the password is checked even if the username is wrong, so both take the same time
        char[] typed = password == null ? new char[0] : password;
        boolean passwordOk = account.checkPassword(typed);
        boolean userOk = username != null && username.trim().equalsIgnoreCase(account.username());
        if (userOk && passwordOk) {
            signedIn(account, typed);
            return new Result(account.mustChangePassword() ? Status.MUST_CHANGE_PASSWORD : Status.SIGNED_IN, 0, 0);
        }
        tries = tries.oneMore(now);
        if (keepsTries) {
            keep(account);
        }
        return tries.isLocked(now) ? new Result(Status.LOCKED, 0, (int) (LOCK_MILLIS / 1000))
                : new Result(Status.WRONG, tries.left(), 0);
    }

    /** Forgets the wrong tries. A hash of an earlier version is made again, because only now the password is known. */
    private void signedIn(AdminAccount account, char[] password) {
        boolean clear = keepsTries && !tries.equals(SignInTries.NONE);
        tries = SignInTries.NONE;
        if (account.isOutdated()) {
            keep(AdminAccount.withPassword(account.username(), password, account.mustChangePassword()));
        } else if (clear) {
            keep(account);
        }
    }

    private void keep(AdminAccount account) {
        try {
            store.save(account, tries);
        } catch (UncheckedIOException e) {
            // a folder that can't be written: the tries still count until the game is closed
            System.err.println("The admin account wasn't saved (" + e.getMessage() + ")");
        }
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

    /** At least 8 characters with a letter and a digit, not one that everybody tries first, typed the same twice. */
    static String checkNewPassword(char[] password, char[] repeat) {
        if (password == null || password.length < MIN_PASSWORD) {
            return "The password needs at least " + MIN_PASSWORD + " characters";
        }
        if (password.length > MAX_PASSWORD) {
            return "The password can have at most " + MAX_PASSWORD + " characters";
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
        if (CommonPasswords.contains(password)) {
            return "Too easy to guess. Choose another one";
        }
        if (!java.util.Arrays.equals(password, repeat)) {
            return "The two passwords are not the same";
        }
        return null;
    }
}
