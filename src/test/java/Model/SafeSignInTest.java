package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** The sign-in when somebody really tries to get in: a new start of the game, old files, easy passwords (A-AUT-2, A-AUT-3, SEC-2). */
class SafeSignInTest {
    private static final long NOON = 1_800_000_000_000L;
    @TempDir
    Path dir;
    private long now = NOON;
    private Path file;
    private AdminAccountStore store;

    @BeforeEach
    void setUp() {
        file = dir.resolve("admin.properties");
        store = new AdminAccountStore(file);
        store.save(AdminAccount.withPassword("admin", "Crocodile2026".toCharArray(), false));
    }

    /** The game is opened again: everything it knows comes from the file. */
    private AdminAuth start() {
        return new AdminAuth(new AdminAccountStore(file), () -> now, true);
    }

    private static AdminAuth.Result wrong(AdminAuth auth) {
        return auth.signIn("admin", "wrong".toCharArray());
    }

    private static AdminAuth.Result right(AdminAuth auth) {
        return auth.signIn("admin", "Crocodile2026".toCharArray());
    }

    @Test
    void aNewStartOfTheGameGivesNoNewTries() {
        for (int left = 4; left >= 1; left--) {
            assertEquals(left, wrong(start()).attemptsLeft());
        }
        assertEquals(AdminAuth.Status.LOCKED, wrong(start()).status());
    }

    @Test
    void theLockGoesOnAfterANewStartAndEndsInTime() {
        AdminAuth first = start();
        for (int i = 0; i < 5; i++) {
            wrong(first);
        }
        now = NOON + 12_000;
        AdminAuth.Result locked = right(start());
        assertEquals(AdminAuth.Status.LOCKED, locked.status());
        assertEquals(18, locked.secondsLeft());
        now = NOON + 30_000;
        assertEquals(AdminAuth.Status.SIGNED_IN, right(start()).status());
    }

    @Test
    void theRightPasswordClearsTheTries() {
        wrong(start());
        wrong(start());
        assertTrue(right(start()).ok());
        assertEquals(4, wrong(start()).attemptsLeft());
    }

    /** Somebody sets the clock of the computer back by a day while sign-in is locked. */
    @Test
    void aClockThatWasSetBackNeverLocksForLongerThanThirtySeconds() {
        AdminAuth first = start();
        for (int i = 0; i < 5; i++) {
            wrong(first);
        }
        now = NOON - 86_400_000;
        AdminAuth next = start();
        assertEquals(30, right(next).secondsLeft());
        now += 30_000;
        assertTrue(right(next).ok());
    }

    @Test
    void aFileOfAnEarlierVersionGetsTheStrongerHashAtSignIn() {
        byte[] salt = PasswordHasher.newSalt();
        byte[] hash = PasswordHasher.hash("Crocodile2026".toCharArray(), salt, 120_000);
        store.save(new AdminAccount("admin", salt, hash, 120_000, false));
        wrong(start());
        assertEquals(120_000, store.load().iterations(), "a wrong password changes nothing about the hash");
        assertTrue(right(start()).ok());
        assertEquals(PasswordHasher.ITERATIONS, store.load().iterations());
        assertTrue(right(start()).ok(), "the same password still opens it");
        assertFalse(store.load().mustChangePassword());
    }

    @Test
    void anOldDefaultPasswordStillHasToBeChanged() {
        byte[] salt = PasswordHasher.newSalt();
        store.save(new AdminAccount("admin", salt, PasswordHasher.hash("admin".toCharArray(), salt, 120_000), 120_000, true));
        for (int i = 0; i < 2; i++) {
            assertEquals(AdminAuth.Status.MUST_CHANGE_PASSWORD, start().signIn("admin", "admin".toCharArray()).status());
        }
    }

    @Test
    void passwordsEverybodyTriesFirstAreRefused() {
        AdminAuth auth = start();
        for (String easy : new String[] {"password1", "Password123!", "ADMIN123", "qwerty12", "1q2w3e4r", "abc12345", "A1234567"}) {
            assertNotNull(auth.changePassword(easy.toCharArray(), easy.toCharArray()), easy);
        }
        for (String fine : new String[] {"Alligator7", "admiral77x", "password1forLudo", "testudo2026"}) {
            assertNull(auth.changePassword(fine.toCharArray(), fine.toCharArray()), fine);
        }
    }

    @Test
    void triesThatCantBeRightMakeTheFileDamaged() throws IOException {
        Files.writeString(file, Files.readString(file) + "wrongTries=-900\n");
        assertEquals(AdminAuth.Status.UNREADABLE, right(start()).status());
    }

    @Test
    void onlyTheUserOfTheComputerCanReadTheFile() throws IOException {
        assumeTrue(file.getFileSystem().supportedFileAttributeViews().contains("posix"), "Windows has other rights");
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
        wrong(start());
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
    }

    /** The tries of this start still count when the file can't be written. */
    @Test
    void aFolderThatCantBeWrittenStillLocks() throws IOException {
        AdminAuth auth = start();
        wrong(auth);
        Files.createDirectories(dir.resolve("admin.properties.tmp").resolve("in the way"));
        for (int left = 3; left >= 1; left--) {
            assertEquals(left, wrong(auth).attemptsLeft());
        }
        assertEquals(AdminAuth.Status.LOCKED, wrong(auth).status());
    }
}
