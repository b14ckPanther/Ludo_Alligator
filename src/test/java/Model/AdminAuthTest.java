package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Admin sign-in and the password rules (A-AUT-1 to A-AUT-3, SEC-2, DB-5). */
class AdminAuthTest {
    @TempDir
    Path dir;
    private long now;
    private AdminAuth auth;

    @BeforeEach
    void setUp() {
        now = 0;
        auth = new AdminAuth(new AdminAccountStore(dir.resolve("admin.properties")), () -> now);
    }

    @Test
    void defaultPasswordMustBeChangedFirst() {
        AdminAuth.Result r = auth.signIn("admin", "admin".toCharArray());
        assertEquals(AdminAuth.Status.MUST_CHANGE_PASSWORD, r.status());
        assertNull(auth.changePassword("Alligator7".toCharArray(), "Alligator7".toCharArray()));
        assertEquals(AdminAuth.Status.SIGNED_IN, auth.signIn("admin", "Alligator7".toCharArray()).status());
        assertEquals(AdminAuth.Status.WRONG, auth.signIn("admin", "admin".toCharArray()).status());
    }

    @Test
    void newPasswordRules() {
        assertNotNull(auth.changePassword("short1".toCharArray(), "short1".toCharArray()));
        assertNotNull(auth.changePassword("onlyletters".toCharArray(), "onlyletters".toCharArray()));
        assertNotNull(auth.changePassword("12345678".toCharArray(), "12345678".toCharArray()));
        assertNotNull(auth.changePassword("Alligator7".toCharArray(), "Alligator8".toCharArray()));
        assertEquals("The password can have at most 64 characters",
                AdminAuth.checkNewPassword(("a1" + "x".repeat(63)).toCharArray(), ("a1" + "x".repeat(63)).toCharArray()));
    }

    @Test
    void messageNeverSaysWhichFieldWasWrong() {
        String wrongUser = auth.signIn("nobody", "admin".toCharArray()).message();
        AdminAuth other = new AdminAuth(new AdminAccountStore(dir.resolve("admin.properties")), () -> now);
        String wrongPassword = other.signIn("admin", "nope".toCharArray()).message();
        assertEquals(wrongUser, wrongPassword);
        assertTrue(wrongUser.startsWith("Wrong username or password"));
    }

    @Test
    void lockedForThirtySecondsAfterFiveWrongTries() {
        for (int i = 1; i <= 4; i++) {
            assertEquals(5 - i, auth.signIn("admin", "wrong".toCharArray()).attemptsLeft());
        }
        assertEquals(AdminAuth.Status.LOCKED, auth.signIn("admin", "wrong".toCharArray()).status());
        // even the right password is refused while locked
        now = 29_000;
        assertEquals(AdminAuth.Status.LOCKED, auth.signIn("admin", "admin".toCharArray()).status());
        now = 30_000;
        assertTrue(auth.signIn("admin", "admin".toCharArray()).ok());
    }

    @Test
    void onlyASaltedHashIsStored() throws Exception {
        auth.signIn("admin", "admin".toCharArray());
        auth.changePassword("Alligator7".toCharArray(), "Alligator7".toCharArray());
        String file = Files.readString(dir.resolve("admin.properties"));
        assertFalse(file.contains("Alligator7"));
        assertTrue(PasswordHasher.ITERATIONS >= 100_000);
        AdminAccount a = AdminAccount.withPassword("admin", "same".toCharArray(), false);
        AdminAccount b = AdminAccount.withPassword("admin", "same".toCharArray(), false);
        assertFalse(java.util.Arrays.equals(a.hash(), b.hash()), "a new salt every time");
    }

    /** A damaged account file gives a message on the sign-in screen, not an error window. */
    @Test
    void aDamagedAccountFileIsReported(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) throws Exception {
        java.nio.file.Path file = folder.resolve("admin.properties");
        java.nio.file.Files.writeString(file, "username=admin\nsalt=AAAA\nhash=AAAA\niterations=-5\n");
        AdminAuth.Result result = new AdminAuth(new AdminAccountStore(file)).signIn("admin", "admin".toCharArray());
        assertEquals(AdminAuth.Status.UNREADABLE, result.status());
        assertFalse(result.ok());
        assertTrue(result.message().contains("can't be read"));
    }
}
