package Model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThousandGamesTest {
    @Test
    void everyGameComesToItsEndAndHasAWinner() {
        ThousandGames games = new ThousandGames(ThousandGames.GAMES, 7);
        games.finish();
        assertTrue(games.isDone());
        assertEquals(ThousandGames.GAMES, games.finished());
        assertEquals(0, games.broken());
        assertEquals(0, games.stuck());
        assertEquals(ThousandGames.GAMES, Arrays.stream(PlayerColor.values()).mapToInt(games::wins).sum());
    }

    /** Four equal computer players: with a thousand games nobody can be far from a quarter. */
    @Test
    void noColorIsLucky() {
        ThousandGames games = new ThousandGames(ThousandGames.GAMES, 21);
        games.finish();
        for (PlayerColor color : PlayerColor.values()) {
            assertTrue(games.wins(color) > 180 && games.wins(color) < 320, color + ": " + games.wins(color));
        }
    }

    @Test
    void theSameSeedGivesTheSameGamesHoweverTheyArePlayed() {
        ThousandGames slow = new ThousandGames(60, 5);
        ThousandGames quick = new ThousandGames(60, 5);
        quick.finish();
        while (!slow.isDone()) {
            slow.step(17);
        }
        assertEquals(quick.winners(), slow.winners());
        ThousandGames others = new ThousandGames(60, 6000);
        others.finish();
        assertNotEquals(quick.winners(), others.winners());
    }

    @Test
    void aGameHasNoWinnerBeforeItIsOver() {
        ThousandGames games = new ThousandGames(3, 1);
        games.step(10);
        assertFalse(games.isDone());
        assertEquals(0, games.finished());
        assertNull(games.winner(0));
    }
}
