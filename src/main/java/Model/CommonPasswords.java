package Model;

import java.util.Arrays;

/**
 * Passwords everybody tries first. They have 8 characters, a letter and a digit, and are still no protection:
 * a well-known word with only digits or signs after it, or a well-known row of keys.
 */
public final class CommonPasswords {
    private static final String[] WORDS = {"password", "passw0rd", "p@ssword", "p@ssw0rd", "pass", "admin", "administrator",
        "root", "user", "guest", "login", "test", "qwerty", "qwertz", "qwertyuiop", "asdf", "asdfgh", "asdfghjkl", "zxcvbnm",
        "abc", "abcd", "abcdef", "abcdefgh", "letmein", "welcome", "iloveyou", "monkey", "dragon", "football", "sunshine",
        "princess", "secret", "changeme", "default"};
    private static final String[] ROWS = {"1q2w3e4r", "1q2w3e4r5t", "q1w2e3r4", "q1w2e3r4t5", "1qaz2wsx", "a1b2c3d4", "a1234567",
        "a12345678", "a123456789", "1234567a", "12345678a", "123456789a", "1234qwer", "123qweasd", "qwer1234", "1234abcd"};

    private CommonPasswords() { }

    /** Capital letters make no difference. The text itself is not copied, so nothing of it stays in memory. */
    public static boolean contains(char[] password) {
        return Arrays.stream(WORDS).anyMatch(word -> startsWith(password, word) && noLetterFrom(password, word.length()))
                || Arrays.stream(ROWS).anyMatch(row -> password.length == row.length() && startsWith(password, row));
    }

    private static boolean startsWith(char[] password, String start) {
        if (password.length < start.length()) {
            return false;
        }
        for (int i = 0; i < start.length(); i++) {
            if (Character.toLowerCase(password[i]) != start.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static boolean noLetterFrom(char[] password, int from) {
        for (int i = from; i < password.length; i++) {
            if (Character.isLetter(password[i])) {
                return false;
            }
        }
        return true;
    }
}
