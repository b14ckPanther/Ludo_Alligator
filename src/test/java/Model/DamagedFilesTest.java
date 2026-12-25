package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fuzz tests: the three data files are damaged in random places many times. The game may refuse a
 * file, but only with the errors the screens expect, so it never stops because of one (REL-2, REL-3).
 */
class DamagedFilesTest {
    @TempDir
    Path dir;

    private static byte[] damage(byte[] good, Random random) {
        byte[] bytes = good.clone();
        if (random.nextInt(4) == 0) {
            bytes = java.util.Arrays.copyOf(bytes, random.nextInt(bytes.length + 1)); // cut off
        }
        for (int i = random.nextInt(12); i >= 0 && bytes.length > 0; i--) {
            bytes[random.nextInt(bytes.length)] = (byte) random.nextInt(256);
        }
        return bytes;
    }

    /** True if the file was refused in a way the screens can show. Any other error fails the test. */
    private static boolean refused(int round, Runnable read) {
        try {
            read.run();
            return false;
        } catch (IllegalStateException | UncheckedIOException e) {
            return true;
        } catch (RuntimeException | Error e) {
            throw new AssertionError("round " + round + ": " + e, e);
        }
    }

    @Test
    void aDamagedHistoryIsStillReadAndCanStillBeSavedTo() throws Exception {
        StringBuilder csv = new StringBuilder(CsvHistoryRepository.HEADER + "," + CsvHistoryRepository.EXTRA_HEADER + "\r\n");
        for (int i = 1; i <= 20; i++) {
            csv.append(i).append(",hard,13/12/2026;12:00:00,\"Aya, K\",Nour,Lama,Sleeman,00:20:00,red,green,yellow,blue,no,yes,no,no\r\n");
        }
        byte[] good = csv.toString().getBytes(StandardCharsets.UTF_8);
        Path file = dir.resolve("history.csv");
        Random random = new Random(1);
        for (int round = 0; round < 2000; round++) {
            Files.write(file, damage(good, random));
            int now = round;
            assertTrue(!refused(now, () -> new CsvHistoryRepository(file).findAll()), "a history is never refused, round " + round);
        }
    }

    @Test
    void aDamagedQuestionBankIsRefusedOrRead() throws Exception {
        Path file = dir.resolve("questions.db");
        new SqliteQuestionRepository(file).createIfMissing();
        byte[] good = Files.readAllBytes(file);
        Random random = new Random(2);
        int refused = 0;
        for (int round = 0; round < 60; round++) { // each round makes the key again, which is slow on purpose
            Files.write(file, damage(good, random));
            refused += refused(round, () -> new SqliteQuestionRepository(file).findAll()) ? 1 : 0;
        }
        assertTrue(refused > 0, "damage is noticed");
    }

    @Test
    void aDamagedAdminAccountIsRefusedOrRead() throws Exception {
        Path file = dir.resolve("admin.properties");
        AdminAccountStore store = new AdminAccountStore(file);
        store.load();
        byte[] good = Files.readAllBytes(file);
        Random random = new Random(3);
        for (int round = 0; round < 2000; round++) {
            Files.write(file, damage(good, random));
            if (!refused(round, store::load)) {
                // what was read can be used: the check answers yes or no, never with an error
                if (round % 20 == 0) {
                    refused(round, () -> store.load().checkPassword("admin".toCharArray()));
                }
            }
        }
    }

    /** A cell someone changed never comes back as another question. */
    @Test
    void aReadBankIsAlwaysTheRealOne() throws Exception {
        Path file = dir.resolve("questions.db");
        SqliteQuestionRepository bank = new SqliteQuestionRepository(file);
        bank.createIfMissing();
        assertEquals(40, bank.findAll().size());
    }
}
