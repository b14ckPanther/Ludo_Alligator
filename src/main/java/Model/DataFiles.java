package Model;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Finds the folder where the game keeps its files: a "data" folder next to
 * the jar (SRS 2.1.8). The path is worked out from where the jar is, so it
 * works the same on Windows and macOS (risk R4).
 *
 * <p>When running from the IDE (classes in target/classes or build/classes)
 * the folder is made in the project folder instead.
 *
 * <p>If the folder next to the jar can't be written (for example a jar
 * double-clicked inside a read-only or protected folder), the game uses
 * "Ludo_Alligator/data" in the user's home folder, so it still starts and
 * saves (DC-3).
 */
public final class DataFiles {
    private static Path folder;

    private DataFiles() { }

    /** The data folder; worked out once, then the same for the whole run. */
    public static synchronized Path folder() {
        if (folder == null) {
            Path nextToJar = nextToJar();
            folder = isWritable(nextToJar) ? nextToJar : homeFolder();
        }
        return folder;
    }

    /** "Ludo_Alligator/data" in the user's home folder, used when the jar's folder is read-only. */
    static Path homeFolder() {
        return Path.of(System.getProperty("user.home"), "Ludo_Alligator", "data");
    }

    /** True if the folder exists or can be made, and a file can be written in it. */
    static boolean isWritable(Path dir) {
        try {
            Files.createDirectories(dir);
            Path probe = Files.createTempFile(dir, ".write", ".tmp");
            Files.delete(probe);
            return true;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    private static Path nextToJar() {
        try {
            Path code = Path.of(DataFiles.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path base = Files.isDirectory(code) ? projectFolder(code) : code.getParent();
            if (base != null) {
                return base.resolve("data");
            }
        } catch (URISyntaxException | SecurityException e) {
            // fall back to the folder the game was started from
        }
        return Path.of("data");
    }

    public static Path historyFile() {
        return folder().resolve("history.csv");
    }

    /** The question bank: an SQLite database (DB-4). */
    public static Path questionsDatabase() {
        return folder().resolve("questions.db");
    }

    /** The game that was left in the middle, if there is one. */
    public static Path savedGameFile() {
        return folder().resolve("saved-game.db");
    }

    /** What the alligator remembers of the last hunt. */
    public static Path scarsFile() {
        return folder().resolve("hunt-scars.properties");
    }

    /** The encrypted question bank of earlier versions, moved into the database on the first start. */
    public static Path questionsFile() {
        return folder().resolve("questions.dat");
    }

    /** The admin account: username and password hash (DB-5). */
    public static Path adminFile() {
        return folder().resolve("admin.properties");
    }

    /** Goes up from the classes folder until it finds the folder with "src" in it. */
    private static Path projectFolder(Path classes) {
        for (Path p = classes; p != null; p = p.getParent()) {
            if (Files.isDirectory(p.resolve("src"))) {
                return p;
            }
        }
        return classes;
    }
}
