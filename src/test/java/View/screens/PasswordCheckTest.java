package View.screens;

import Model.AdminAccountStore;
import Model.AdminAuth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ticks and the strength bar of the new password screen (A-AUT-2). */
class PasswordCheckTest {
    @TempDir
    Path dir;

    private static PasswordCheck check(String password, String repeat) {
        return PasswordCheck.of(password.toCharArray(), repeat.toCharArray());
    }

    @Test
    void nothingTypedMeetsNoRule() {
        PasswordCheck check = check("", "");
        assertEquals(0, check.met());
        assertEquals(0, check.strength());
        assertEquals("", check.strengthName());
        assertFalse(check.same(), "two empty fields are not a password typed twice");
    }

    @Test
    void shortPasswordIsTooShortEvenWithALetterAndADigit() {
        PasswordCheck check = check("abc1", "");
        assertFalse(check.longEnough());
        assertTrue(check.letter());
        assertTrue(check.digit());
        assertEquals("Too short", check.strengthName());
    }

    @Test
    void eachRuleIsTickedOnItsOwn() {
        PasswordCheck lettersOnly = check("alligator", "");
        assertTrue(lettersOnly.longEnough());
        assertTrue(lettersOnly.letter());
        assertFalse(lettersOnly.digit());
        assertFalse(lettersOnly.same());
        assertEquals(2, lettersOnly.met());

        PasswordCheck digitsOnly = check("12345678", "12345678");
        assertFalse(digitsOnly.letter());
        assertTrue(digitsOnly.digit());
        assertTrue(digitsOnly.same());
        assertFalse(digitsOnly.allMet());
    }

    @Test
    void sameOnlyWhenBothFieldsAreEqual() {
        assertTrue(check("alligator7", "alligator7").same());
        assertFalse(check("alligator7", "alligator8").same());
        assertFalse(check("alligator7", "Alligator7").same(), "capital letters count");
        assertFalse(check("alligator7", "").same());
    }

    @Test
    void longerAndMoreMixedPasswordsAreStronger() {
        assertEquals("Weak", check("alligator", "").strengthName());
        assertEquals("Fair", check("alligator7", "").strengthName());
        assertEquals("Good", check("Alligator7", "").strengthName());
        assertEquals("Strong", check("Alligator2026!", "").strengthName());
        assertEquals(4, check("A-very-long-Password-2026", "").strength(), "never more than four bars");
    }

    /** The ticks must never say "all met" for a password the model refuses, or the other way round. */
    @Test
    void allTicksMeanTheSameAsTheRulesOfTheModel() {
        AdminAuth auth = new AdminAuth(new AdminAccountStore(dir.resolve("admin.properties")));
        String[][] tries = {
            {"short1", "short1"}, {"alligator", "alligator"}, {"12345678", "12345678"},
            {"alligator7", "alligator8"}, {"alligator7", "alligator7"}, {"Crocodile2026", "Crocodile2026"}};
        for (String[] t : tries) {
            boolean ticks = check(t[0], t[1]).allMet();
            boolean saved = auth.changePassword(t[0].toCharArray(), t[1].toCharArray()) == null;
            assertEquals(saved, ticks, "password " + t[0] + " / " + t[1]);
        }
    }
}
