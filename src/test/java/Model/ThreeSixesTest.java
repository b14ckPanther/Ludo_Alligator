package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** The three-sixes rule (P-DIC-6) with a die that shows what the test asks for. */
class ThreeSixesTest {

    /** A Random whose dice show the given faces in order. */
    private static final class LoadedDie extends Random {
        private final Deque<Integer> faces = new ArrayDeque<>();

        LoadedDie(int... faces) {
            for (int f : faces) {
                this.faces.add(f);
            }
        }

        @Override
        public int nextInt(int bound) {
            return faces.isEmpty() ? 0 : faces.poll() - 1;
        }
    }

    private Game game(int... faces) {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Aya", PlayerColor.RED).seat("Nour", PlayerColor.GREEN).build();
        Game game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new LoadedDie(faces));
        game.start();
        return game;
    }

    /** Rolls and, if a move must be chosen, plays the first one. */
    private static void rollAndMove(Game game) {
        game.roll();
        if (game.phase() == TurnPhase.CHOOSE_MOVE) {
            game.play(game.legalMoves().get(0));
        }
    }

    @Test
    void twoSixesGiveAThirdRoll() {
        Game game = game(6, 6);
        Player aya = game.currentPlayer();
        rollAndMove(game);
        rollAndMove(game);
        assertSame(aya, game.currentPlayer());
        assertEquals(2, game.sixesInRow());
        assertEquals(TurnPhase.ROLL, game.phase());
    }

    @Test
    void thirdSixIsCancelledAndTheTurnPasses() {
        Game game = game(6, 6, 6);
        Player aya = game.currentPlayer();
        rollAndMove(game);
        rollAndMove(game);
        int[] before = aya.pieces().stream().mapToInt(Piece::position).toArray();
        game.roll();
        assertEquals("Nour", game.currentPlayer().name());
        assertEquals(TurnPhase.ROLL, game.phase());
        int[] after = aya.pieces().stream().mapToInt(Piece::position).toArray();
        assertEquals(java.util.Arrays.toString(before), java.util.Arrays.toString(after), "nothing moved on the third six");
    }

    @Test
    void anotherNumberResetsTheCount() {
        Game game = game(6, 6, 2, 6);
        rollAndMove(game);
        rollAndMove(game);
        rollAndMove(game);       // the 2 ends Aya's turn
        assertEquals("Nour", game.currentPlayer().name());
        assertEquals(0, game.sixesInRow());
        rollAndMove(game);       // Nour's first six counts from 1
        assertEquals(1, game.sixesInRow());
    }
}
