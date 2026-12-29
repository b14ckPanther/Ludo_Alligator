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
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @Test
    void durationAlwaysHasTwoDigitHours() {
        assertEquals("00:00:00", CsvHistoryRepository.formatDuration(0));
        assertEquals("01:02:05", CsvHistoryRepository.formatDuration(3725));
        assertEquals("27:46:39", CsvHistoryRepository.formatDuration(99_999));
    }

    @Test
    void durationIsReadBack() {
        assertEquals(3725, CsvHistoryRepository.parseDuration("01:02:05"));
    }

    @Test
    void durationWithoutThreePartsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> CsvHistoryRepository.parseDuration("02:05"));
    }

    @Test
    void nameWithACommaOrAQuoteIsQuoted() {
        assertEquals("Noy", CsvHistoryRepository.quote("Noy"));
        assertEquals("\"Mor, Jr\"", CsvHistoryRepository.quote("Mor, Jr"));
        assertEquals("\"say \"\"hi\"\"\"", CsvHistoryRepository.quote("say \"hi\""));
    }

    @Test
    void quotedFieldsAreSplitRight() {
        assertEquals(List.of("1", "Mor, Jr", "say \"hi\"", ""),
                CsvHistoryRepository.parseLine("1,\"Mor, Jr\",\"say \"\"hi\"\"\","));
    }

    @Test
    void timestampWithASpaceAfterTheSemicolonIsRead() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, CsvHistoryRepository.HEADER + "\r\n1,easy,19/10/2026; 12:01:00,Mor,Noy,,,01:05:04\r\n");
        assertEquals(LocalDateTime.of(2026, 10, 19, 12, 1, 0), new CsvHistoryRepository(file).findAll().get(0).endedAt());
    }

    @Test
    void damagedRowIsSkippedAndTheOthersAreRead() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, CsvHistoryRepository.HEADER + "\r\n"
                + "1,easy,19/10/2026;12:01:00,Mor,Noy,,,01:05:04\r\n"
                + "2,impossible,not a date\r\n"
                + "\r\n"
                + "3,hard,20/10/2026;09:00:00,Aya,Lama,,,00:40:00\r\n");
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        assertEquals(2, repo.findAll().size());
        assertEquals(4, repo.save(record()).id(), "numbers go on after the highest one");
    }

    /** Excel can save the file in another encoding: only the name looks wrong, no game is lost (REL-2). */
    @Test
    void aFileSavedInAnotherEncodingKeepsAllItsGames(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) throws Exception {
        java.nio.file.Path csv = folder.resolve("history.csv");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        out.write((CsvHistoryRepository.HEADER + "\r\n1,easy,24/12/2026;12:00:00,Nour,").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        out.write(new byte[]{(byte) 0xE0, (byte) 0xE9, (byte) 0xE4}); // a Hebrew name in windows-1255
        out.write(",,,00:10:00\r\n2,easy,24/12/2026;13:00:00,Lama,Aya,,,00:12:00\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.nio.file.Files.write(csv, out.toByteArray());
        assertEquals(2, new CsvHistoryRepository(csv).findAll().size());
    }

    @Test
    void twoOpenGamesAddToTheSameHistory(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) {
        java.nio.file.Path csv = folder.resolve("history.csv");
        CsvHistoryRepository one = new CsvHistoryRepository(csv);
        CsvHistoryRepository two = new CsvHistoryRepository(csv);
        assertEquals(1, one.save(record()).id());
        assertEquals(2, two.save(record()).id());
        assertEquals(3, one.save(record()).id());
        assertEquals(3, two.findAll().size());
    }
}
