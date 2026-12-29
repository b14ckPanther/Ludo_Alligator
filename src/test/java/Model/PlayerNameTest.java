package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a player may be called (P-SET-3). */
class PlayerNameTest {

    @ParameterizedTest
    @ValueSource(strings = {"Aya", "A", "Nour Alden", "Jean-Luc", "O'Brien", "Jos\u00E9", "Goldschmidt", "Hirschsprung", "Lynn",
        "Schwartz", "\u05DC\u05DE\u05D0", "\u0646\u0648\u0631 \u0627\u0644\u062F\u064A\u0646", "\u05E6'\u05E8\u05DC\u05D9",
        "Player 1", "Player 4", "\u05E9\u05D7\u05E7\u05DF 2", "\u0644\u0627\u0639\u0628 3"})
    void namesOfPeopleAreFine(String name) {
        assertNull(PlayerName.problem(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "Aya2", "Player 5", "Player 12", ";;''''", "''", "-", "Aya-", "'Aya", "A--B", "a;b", "Aya!", "<b>Aya</b>",
        "=1+1", "Aya,Lama", "\uD83D\uDC0A", "Aya\u202E", "\uD835\uDD6C\uD835\uDD6D"})
    void anythingButLettersIsRefused(String name) {
        assertEquals(PlayerName.LETTERS_ONLY, PlayerName.problem(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"mslhnd", "mslhndjhnmh", "kgsgmslmkgsdkm", "aaaaaa", "Aya xxxx", "sdfgh"})
    void keysPressedAtRandomAreRefused(String name) {
        assertEquals(PlayerName.NO_NAME, PlayerName.problem(name));
    }

    @Test
    void theGameKeepsOneSpaceBetweenWords() {
        assertEquals("Nour Alden", PlayerName.clean("  Nour \t\u00A0 Alden "));
        assertEquals("O'Brien", PlayerName.clean("O\u2019Brien"));
        assertEquals("Jos\u00E9", PlayerName.clean("Jose\u0301"));
        assertEquals("", PlayerName.clean(null));
    }

    @Test
    void theSameNameWrittenInAnotherWayIsStillTheSame() {
        SetupException e = assertThrows(SetupException.class, () -> GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Nour  Alden", PlayerColor.RED).seat("nour alden", PlayerColor.GREEN).build());
        assertEquals("Two players can't have the same name", e.getMessage());
        assertEquals(1, e.seat());
    }

    @Test
    void whatCanBeTyped() {
        assertTrue(PlayerName.takes("", 'a', ""));
        assertFalse(PlayerName.takes("", ' ', ""));
        assertTrue(PlayerName.takes("Nour", ' ', ""));
        assertFalse(PlayerName.takes("Nour ", ' ', ""));
        assertFalse(PlayerName.takes("Nour", '1', ""));
        assertTrue(PlayerName.takes("Player ", '1', ""));
        assertFalse(PlayerName.takes("Player ", '1', "x"));
        assertFalse(PlayerName.takes("Player ", '5', ""));
        assertFalse(PlayerName.takes("Aya", ';', ""));
        assertTrue(PlayerName.takes("e", '\u0301', ""));
        assertTrue(PlayerName.takes("e\u0301", '\u0323', ""));
        assertFalse(PlayerName.takes("e ", '\u0301', ""));
        assertFalse(PlayerName.takes("", '\u0301', ""));
    }

    @Test
    void aSavedGameWithAnOlderNameStillOpens() {
        GameConfig config = GameConfig.builder().saved().difficulty(Difficulty.EASY)
                .seat("Aya99", PlayerColor.RED).seat("9".repeat(16), PlayerColor.GREEN).build();
        assertEquals("Aya99", config.seats().get(0).name());
        assertThrows(SetupException.class, () -> GameConfig.builder().saved().difficulty(Difficulty.EASY)
                .seat("a".repeat(17), PlayerColor.RED).seat("B", PlayerColor.GREEN).build());
    }

    @Test
    void theAlligatorNeedsANameToo() {
        java.util.List<GameConfig.Seat> team = java.util.List.of(new GameConfig.Seat("Aya", PlayerColor.RED));
        Alligator.check("Sleeman", team);
        assertEquals("The alligator needs a name", assertThrows(SetupException.class, () -> Alligator.check("  ", team)).getMessage());
        assertEquals(PlayerName.LETTERS_ONLY, assertThrows(SetupException.class, () -> Alligator.check("77", team)).getMessage());
        SetupException same = assertThrows(SetupException.class, () -> Alligator.check(" aya", team));
        assertEquals("Two players can't have the same name", same.getMessage());
        assertEquals(-1, same.seat());
    }
}
