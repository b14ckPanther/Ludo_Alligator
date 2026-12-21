package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the game keeps its files (SRS 2.1.8, DC-3). */
class DataFilesTest {
    @TempDir
    Path dir;

    @Test
    void writableFolderIsMadeAndUsed() {
        Path data = dir.resolve("data");
        assertTrue(DataFiles.isWritable(data));
        assertTrue(Files.isDirectory(data));
        assertEquals(0, data.toFile().list().length, "the write check leaves no file behind");
    }

    @Test
    void folderInsideAFileIsNotWritable() throws Exception {
        Path file = Files.createFile(dir.resolve("not-a-folder"));
        assertFalse(DataFiles.isWritable(file.resolve("data")));
    }

    @Test
    void fallbackIsInTheHomeFolder() {
        Path home = Path.of(System.getProperty("user.home"));
        assertTrue(DataFiles.homeFolder().startsWith(home));
        assertEquals("data", DataFiles.homeFolder().getFileName().toString());
    }

    @Test
    void filesAreInTheDataFolder() {
        assertEquals(DataFiles.folder(), DataFiles.questionsFile().getParent());
        assertEquals(DataFiles.folder(), DataFiles.questionsDatabase().getParent());
        assertEquals(DataFiles.folder(), DataFiles.historyFile().getParent());
        assertEquals(DataFiles.folder(), DataFiles.adminFile().getParent());
    }
}
