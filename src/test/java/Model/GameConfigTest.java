package Model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The game setup rules, checked by the Builder (P-SET-2, P-SET-3). */
class GameConfigTest {

    private static SetupException refused(GameConfig.Builder builder) {
        return assertThrows(SetupException.class, builder::build);
    }

    @Test
    void validSetupKeepsTrimmedNames() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.MEDIUM)
                .seat("  Lama ", PlayerColor.RED).seat("Aya", PlayerColor.BLUE).build();
        assertEquals(Difficulty.MEDIUM, config.difficulty());
        assertEquals("Lama", config.seats().get(0).name());
        assertEquals(2, config.seats().size());
    }

    @Test
    void needsTwoToFourPlayers() {
        assertEquals(SetupException.Field.PLAYER_COUNT,
                refused(GameConfig.builder().difficulty(Difficulty.EASY).seat("A", PlayerColor.RED)).field());
        GameConfig.Builder five = GameConfig.builder().difficulty(Difficulty.EASY);
        for (int i = 0; i < 5; i++) {
            five.seat("P" + i, PlayerColor.values()[i % 4]);
        }
        assertEquals(SetupException.Field.PLAYER_COUNT, refused(five).field());
    }

    @Test
    void everyLevelCanBeChosen() {
        for (Difficulty level : Difficulty.values()) {
            GameConfig config = GameConfig.builder().difficulty(level)
                    .seat("A", PlayerColor.RED).seat("B", PlayerColor.GREEN).build();
            assertEquals(level, config.difficulty());
        }
    }

    @Test
    void namesTheSeatWithABadName() {
        SetupException empty = refused(GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("A", PlayerColor.RED).seat("   ", PlayerColor.GREEN));
        assertEquals(SetupException.Field.NAME, empty.field());
        assertEquals(1, empty.seat());
        SetupException same = refused(GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Nour", PlayerColor.RED).seat("nour", PlayerColor.GREEN));
        assertEquals(1, same.seat());
        assertEquals(SetupException.Field.NAME, refused(GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("A name that is far too long", PlayerColor.RED).seat("B", PlayerColor.GREEN)).field());
    }

    @Test
    void eachColorOnlyOnce() {
        SetupException e = refused(GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("A", PlayerColor.RED).seat("B", PlayerColor.RED));
        assertEquals(SetupException.Field.COLOR, e.field());
        assertEquals(1, e.seat());
    }

    @Test
    void allPlayersCanBeComputers() {
        GameConfig cpu = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("A", PlayerColor.RED, true).seat("B", PlayerColor.GREEN, true)
                .seat("C", PlayerColor.YELLOW, true).seat("D", PlayerColor.BLUE, true).build();
        assertTrue(cpu.seats().stream().allMatch(GameConfig.Seat::computer));
    }

    @Test
    void personsAndComputersCanBeMixed() {
        GameConfig ok = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("A", PlayerColor.RED, true).seat("B", PlayerColor.GREEN).build();
        assertTrue(ok.seats().get(0).computer());
        assertFalse(ok.seats().get(1).computer());
    }

    @Test
    void theLongestNameIsStillAllowed() {
        String longest = "x".repeat(GameConfig.MAX_NAME_LENGTH);
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat(longest, PlayerColor.RED).seat("Aya", PlayerColor.GREEN).build();
        assertEquals(longest, config.seats().get(0).name());
    }
}
