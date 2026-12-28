package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The alligator remembers the last hunt after the game was closed. */
class ScarStoreTest {
    @TempDir
    private Path folder;

    @Test
    void theHitsOfEveryPlayerAreCountedAndKept() {
        Player nour = new Player("Nour", PlayerColor.RED, false);
        Player aya = new Player("איה", PlayerColor.GREEN, false);
        Wounds wounds = new Wounds();
        wounds.wounded(nour, 3, 9);
        wounds.wounded(aya, 2, 7);
        wounds.wounded(aya, 2, 5);
        ScarStore store = new ScarStore(folder.resolve("data/scars.properties"));
        store.save(wounds.scars());
        assertEquals(List.of(new Scar("Nour", PlayerColor.RED, 3), new Scar("איה", PlayerColor.GREEN, 4)), store.load());
        assertEquals("איה", Wounds.deepest(store.load()).name());
    }

    @Test
    void theNextHuntTakesThePlaceOfTheOldOne() {
        ScarStore store = new ScarStore(folder.resolve("scars.properties"));
        store.save(List.of(new Scar("Nour", PlayerColor.RED, 3)));
        store.save(List.of(new Scar("Lama", PlayerColor.BLUE, 1)));
        assertEquals(List.of(new Scar("Lama", PlayerColor.BLUE, 1)), store.load());
    }

    @Test
    void withoutAFileOrWithADamagedOneThereAreNoScars() throws IOException {
        Path file = folder.resolve("scars.properties");
        assertTrue(new ScarStore(file).load().isEmpty());
        for (String bad : List.of("RED.hits=many\nRED.name=Nour", "RED.hits=0\nRED.name=Nour", "RED.hits=3", "RED.hits=\\u12")) {
            Files.writeString(file, bad);
            assertTrue(new ScarStore(file).load().isEmpty(), bad);
        }
    }
}
