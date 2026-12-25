package Model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** "Who starts first": the highest roll starts, and only tied players roll again. */
class StartRollTest {
    private final Player nour = new Player("Nour", PlayerColor.RED);
    private final Player aya = new Player("Aya", PlayerColor.GREEN);
    private final Player lama = new Player("Lama", PlayerColor.BLUE);

    /** A die that gives these numbers one after the other. */
    private static Random dice(int... numbers) {
        return new Random() {
            private int at;

            @Override
            public int nextInt(int bound) {
                return numbers[at++] - 1;
            }
        };
    }

    private static void rollRound(StartRoll start, Random random) {
        while (!start.roundDone()) {
            start.roll(random);
        }
    }

    @Test
    void highestRollStarts() {
        StartRoll start = new StartRoll(List.of(nour, aya, lama));
        rollRound(start, dice(3, 6, 2));
        assertSame(aya, start.winner());
        assertEquals(6, start.rollOf(aya));
        assertEquals(2, start.rollOf(lama));
    }

    @Test
    void playersRollInTurnOrder() {
        StartRoll start = new StartRoll(List.of(nour, aya));
        Random random = dice(1, 2);
        assertSame(nour, start.current());
        assertNull(start.winner(), "nobody has won before everyone rolled");
        start.roll(random);
        assertSame(aya, start.current());
        start.roll(random);
        assertNull(start.current());
        assertThrows(IllegalStateException.class, () -> start.roll(random));
    }

    @Test
    void onlyTheTiedPlayersRollAgain() {
        StartRoll start = new StartRoll(List.of(nour, aya, lama));
        Random random = dice(6, 2, 6, 1, 4);
        rollRound(start, random);
        assertNull(start.winner());
        assertEquals(List.of(nour, lama), start.leaders());

        start.rollAgain();
        assertFalse(start.isIn(aya));
        assertEquals(2, start.rollOf(aya), "a player who is out keeps the number on screen");
        assertNull(start.rollOf(nour));
        rollRound(start, random);
        assertSame(lama, start.winner());
    }

    @Test
    void repeatsUntilSomeoneWins() {
        StartRoll start = new StartRoll(List.of(nour, aya));
        Random random = dice(5, 5, 1, 1, 6, 6, 2, 3);
        for (int round = 0; round < 3; round++) {
            rollRound(start, random);
            assertNull(start.winner());
            start.rollAgain();
        }
        rollRound(start, random);
        assertSame(aya, start.winner());
    }

    @Test
    void noNewRoundWithoutATie() {
        StartRoll start = new StartRoll(List.of(nour, aya));
        assertThrows(IllegalStateException.class, start::rollAgain, "the round is not over");
        rollRound(start, dice(4, 1));
        assertThrows(IllegalStateException.class, start::rollAgain, "there is a winner");
    }

    @Test
    void theWinnerPlaysFirstAndTheOthersFollowClockwise() {
        Game game = newGame();
        Player green = game.players().get(1);
        game.startWith(green);
        assertSame(green, game.currentPlayer());
        game.start();
        assertSame(green, game.currentPlayer());
        // no six, so there is no move and the turn passes to the next castle
        game.roll();
        assertSame(game.players().get(2), game.currentPlayer());
    }

    @Test
    void withoutARollTheFirstColorStillStarts() {
        Game game = newGame();
        game.start();
        assertEquals(PlayerColor.RED, game.currentPlayer().color());
    }

    @Test
    void theStarterCantChangeOnceTheGameRuns() {
        Game game = newGame();
        assertThrows(IllegalArgumentException.class, () -> game.startWith(nour), "not a player of this game");
        game.start();
        assertThrows(IllegalStateException.class, () -> game.startWith(game.players().get(1)));
    }

    @Test
    void everyPlayerHasAFairChance() {
        Random random = new Random(7);
        int[] wins = new int[3];
        List<Player> all = List.of(nour, aya, lama);
        for (int i = 0; i < 6000; i++) {
            StartRoll start = new StartRoll(all);
            rollRound(start, random);
            while (start.winner() == null) {
                start.rollAgain();
                rollRound(start, random);
            }
            wins[all.indexOf(start.winner())]++;
        }
        for (int w : wins) {
            assertTrue(w > 1800 && w < 2200, "about a third each, got " + w);
        }
    }

    private static Game newGame() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Nour", PlayerColor.RED).seat("Aya", PlayerColor.GREEN).seat("Lama", PlayerColor.BLUE).build();
        Random random = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0; // always a 1
            }
        };
        return new Game(config, BoardFactory.create(Difficulty.EASY, new Random(3)), random);
    }

    @Test
    void theRolledNumberIsGivenBackAndTheTiedStayIn() {
        List<Player> all = newGame().players();
        StartRoll start = new StartRoll(all);
        int[] faces = {4, 4, 1};
        for (int i = 0; i < faces.length; i++) {
            int face = faces[i];
            assertEquals(face, start.roll(new Random() {
                @Override
                public int nextInt(int bound) {
                    return face - 1;
                }
            }));
            assertEquals(face, start.rollOf(all.get(i)));
        }
        start.rollAgain();
        assertTrue(start.isIn(all.get(0)));
        assertTrue(start.isIn(all.get(1)));
        assertFalse(start.isIn(all.get(2)));
    }
}
