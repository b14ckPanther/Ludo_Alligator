package View.screens;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The new password screen says it while typing when a password is too easy to guess (A-AUT-2). */
class EasyPasswordTest {
    private static PasswordCheck check(String password) {
        return PasswordCheck.of(password.toCharArray(), password.toCharArray());
    }

    @Test
    void anEasyPasswordIsNeverFine() {
        PasswordCheck easy = check("Password123");
        assertEquals("Too easy", easy.strengthName());
        assertEquals(1, easy.strength());
        assertFalse(easy.allMet());
    }

    @Test
    void anotherWordAfterItMakesItFine() {
        assertTrue(check("Password123Crocodile").allMet());
        assertEquals("Too short", check("admin1").strengthName());
    }
}
