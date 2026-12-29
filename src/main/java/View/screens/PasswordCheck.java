package View.screens;

import Model.AdminAuth;
import Model.CommonPasswords;

import java.util.Arrays;

/**
 * What a new password has so far, for the ticks and the strength bar of the
 * new password screen. It only helps while typing: the rules themselves are
 * checked by {@link AdminAuth} when the password is saved (A-AUT-2).
 *
 * @param longEnough at least 8 characters
 * @param letter     has a letter
 * @param digit      has a digit
 * @param same       typed the same way twice
 * @param tooEasy    one of the passwords everybody tries first
 * @param strength   0 (nothing typed) to 4 (strong)
 */
record PasswordCheck(boolean longEnough, boolean letter, boolean digit, boolean same, boolean tooEasy, int strength) {

    static PasswordCheck of(char[] password, char[] repeat) {
        boolean letter = false;
        boolean digit = false;
        boolean lower = false;
        boolean upper = false;
        boolean other = false;
        for (char c : password) {
            letter |= Character.isLetter(c);
            digit |= Character.isDigit(c);
            lower |= Character.isLowerCase(c);
            upper |= Character.isUpperCase(c);
            other |= !Character.isLetterOrDigit(c);
        }
        boolean longEnough = password.length >= AdminAuth.MIN_PASSWORD;
        boolean same = password.length > 0 && Arrays.equals(password, repeat);
        boolean tooEasy = longEnough && CommonPasswords.contains(password);
        return new PasswordCheck(longEnough, letter, digit, same, tooEasy,
                tooEasy ? 1 : strength(password.length, count(lower, upper, digit, other)));
    }

    /** Longer passwords and more kinds of characters (small, capital, digit, sign) are stronger. */
    private static int strength(int length, int kinds) {
        if (length == 0) {
            return 0;
        }
        if (length < AdminAuth.MIN_PASSWORD) {
            return 1;
        }
        int points = 1 + (length >= 12 ? 1 : 0) + (kinds >= 2 ? 1 : 0) + (kinds >= 3 ? 1 : 0);
        return Math.min(4, points);
    }

    private static int count(boolean... flags) {
        int n = 0;
        for (boolean flag : flags) {
            n += flag ? 1 : 0;
        }
        return n;
    }

    /** How many of the four rules are met. */
    int met() {
        return count(longEnough, letter, digit, same);
    }

    boolean allMet() {
        return met() == 4 && !tooEasy;
    }

    /** The word next to the strength bar. */
    String strengthName() {
        if (strength == 1 && !longEnough) {
            return "Too short";
        }
        if (tooEasy) {
            return "Too easy";
        }
        return switch (strength) {
            case 0 -> "";
            case 1 -> "Weak";
            case 2 -> "Fair";
            case 3 -> "Good";
            default -> "Strong";
        };
    }
}
