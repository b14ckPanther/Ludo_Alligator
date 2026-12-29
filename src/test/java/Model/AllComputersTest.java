package Model;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A game where every player is the computer plays to the end on every difficulty (US-19). */
class AllComputersTest {

    private static Game playAlone(Difficulty difficulty, int players, long seed) {
        GameConfig.Builder setup = GameConfig.builder().difficulty(difficulty);
        for (int i = 0; i < players; i++) {
            setup.seat("Player " + (i + 1), PlayerColor.values()[i], true);
        }
        Random random = new Random(seed);
        Game game = new Game(setup.build(), BoardFactory.create(difficulty, random), random);
        ComputerPlayer brain = new ComputerPlayer(random);
        game.start();
        for (int i = 0; i < 100_000 && game.phase() != TurnPhase.GAME_OVER; i++) {
            switch (game.phase()) {
                case ROLL -> game.roll();
                case CHOOSE_MOVE -> game.play(brain.chooseMove(game, game.legalMoves()));
                case ANSWER_QUESTION -> game.answer(brain.answer(game.currentQuestion()));
                case CHOOSE_PUSH_TARGET -> game.pushBack(brain.choosePushTarget(game.pushTargets()));
                default -> throw new AssertionError("stuck in " + game.phase());
            }
        }
        return game;
    }

    @Test
    void fourComputersFinishAnEasyGame() {
        assertFinished(playAlone(Difficulty.EASY, 4, 1), 4);
    }

    @Test
    void fourComputersFinishAMediumGame() {
        assertFinished(playAlone(Difficulty.MEDIUM, 4, 2), 4);
    }

    @Test
    void fourComputersFinishAHardGame() {
        assertFinished(playAlone(Difficulty.HARD, 4, 3), 4);
    }

    @Test
    void twoComputersFinishAGame() {
        assertFinished(playAlone(Difficulty.EASY, 2, 4), 2);
    }

    @Test
    void manyComputerGamesAllEnd() {
        for (long seed = 10; seed < 30; seed++) {
            assertEquals(TurnPhase.GAME_OVER, playAlone(Difficulty.MEDIUM, 4, seed).phase(), "seed " + seed);
        }
    }

    private static void assertFinished(Game game, int players) {
        assertEquals(TurnPhase.GAME_OVER, game.phase());
        List<Player> ranking = game.ranking();
        assertEquals(players, ranking.size());
        assertEquals(players, new HashSet<>(ranking).size(), "every player has one place");
        assertTrue(ranking.stream().allMatch(Player::isComputer));
    }
}
