package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The history file: course columns (DB-1) and the extra color and computer columns (DB-2). */
class CsvHistoryRepositoryTest {
    private static final LocalDateTime END = LocalDateTime.of(2026, 12, 13, 15, 4, 5);

    @TempDir
    Path dir;

    private static GameRecord record() {
        return new GameRecord(0, END, Difficulty.HARD, 3725, List.of("Sleeman", "Bot A", "Lama"),
                List.of(PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.RED), List.of(false, true, false));
    }

    @Test
    void headerIsTheCourseHeaderThenTheExtraColumns() throws Exception {
        Path file = dir.resolve("history.csv");
        new CsvHistoryRepository(file).save(record());
        String first = Files.readString(file, StandardCharsets.UTF_8).split("\r\n")[0];
        assertTrue(first.startsWith(CsvHistoryRepository.HEADER + ","));
        assertEquals(16, first.split(",").length);
    }

    @Test
    void rowHasTheTemplateColumnsFirst() throws Exception {
        Path file = dir.resolve("history.csv");
        new CsvHistoryRepository(file).save(record());
        String row = Files.readString(file, StandardCharsets.UTF_8).split("\r\n")[1];
        assertEquals("1,hard,13/12/2026;15:04:05,Sleeman,Bot A,Lama,,01:02:05,blue,green,red,,no,yes,no,", row);
    }

    @Test
    void colorsAndComputersAreReadBack() {
        Path file = dir.resolve("history.csv");
        new CsvHistoryRepository(file).save(record());
        GameRecord back = new CsvHistoryRepository(file).findAll().get(0);
        assertEquals(List.of(PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.RED), back.colors());
        assertEquals(List.of(false, true, false), back.computers());
        assertTrue(back.hasColors());
    }

    @Test
    void oldRowsWithoutTheExtraColumnsAreStillRead() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, CsvHistoryRepository.HEADER + "\r\n1,easy,19/10/2026;12:01:00,Mor,Noy,,,01:05:04\r\n");
        GameRecord old = new CsvHistoryRepository(file).findAll().get(0);
        assertEquals(List.of("Mor", "Noy"), old.places());
        assertFalse(old.hasColors());
        assertNull(old.colors().get(0));
        assertEquals(List.of(false, false), old.computers());
    }

    @Test
    void newRowsGoUnderAnOldHeaderWithoutChangingIt() throws Exception {
        Path file = dir.resolve("history.csv");
        String old = CsvHistoryRepository.HEADER + "\r\n1,easy,19/10/2026;12:01:00,Mor,Noy,,,01:05:04\r\n";
        Files.writeString(file, old);
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        assertEquals(2, repo.save(record()).id());
        assertTrue(Files.readString(file).startsWith(old), "old rows are never changed (DB-3)");
        assertEquals(2, new CsvHistoryRepository(file).findAll().size());
    }

    @Test
    void unknownColorIsLeftOutButTheRowCounts() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, CsvHistoryRepository.HEADER + "\r\n"
                + "1,medium,19/10/2026;12:01:00,Mor,Noy,,,01:05:04,purple,red,,,no,yes,,\r\n");
        GameRecord r = new CsvHistoryRepository(file).findAll().get(0);
        assertNull(r.colors().get(0));
        assertEquals(PlayerColor.RED, r.colors().get(1));
        assertEquals(List.of(false, true), r.computers());
    }
}
