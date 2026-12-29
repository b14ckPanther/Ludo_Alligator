package Model;

/**
 * The one administrator account (A-AUT-1, DB-5): username, password salt and
 * hash, and whether the password must be changed before the wizard opens.
 */
public record AdminAccount(String username, byte[] salt, byte[] hash, int iterations, boolean mustChangePassword) {
    public static final String DEFAULT_USERNAME = "admin";
    /** Known to everyone, so it has to be changed at the first sign-in (A-AUT-2). */
    public static final String DEFAULT_PASSWORD = "admin";

    /** The account made on first launch. */
    public static AdminAccount createDefault() {
        return withPassword(DEFAULT_USERNAME, DEFAULT_PASSWORD.toCharArray(), true);
    }

    /** A new salt and hash for this password. */
    public static AdminAccount withPassword(String username, char[] password, boolean mustChange) {
        byte[] salt = PasswordHasher.newSalt();
        return new AdminAccount(username, salt, PasswordHasher.hash(password, salt, PasswordHasher.ITERATIONS),
                PasswordHasher.ITERATIONS, mustChange);
    }

    /** True if the hash was made by an earlier version of the game, with fewer rounds. */
    boolean isOutdated() {
        return iterations < PasswordHasher.ITERATIONS;
    }

    public boolean checkPassword(char[] password) {
        return PasswordHasher.matches(password, salt, iterations, hash);
    }
}
