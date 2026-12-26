package Controller;

import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import Model.TurnPhase;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When the time runs out the computer does one roll or choice for the player, never more. */
class TurnTimeUpTest {
    private static Game game(boolean computer, long seed) {
        Random random = new Random(seed);
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.HARD).seat("Aya", PlayerColor.RED, computer)
                .seat("Nour", PlayerColor.GREEN, computer).build(),
                BoardFactory.create(Difficulty.HARD, random), random);
        game.useQuestions(new QuestionDeck(TurnTimeUpTest::questions, random));
        return game;
    }

    private static GameController controller(Game game) {
        return new GameController(game, new ComputerPlayer(new Random(1)), () -> { }, g -> { });
    }

    private static List<Question> questions() {
        return Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1, level, "Testing",
                "Which one?", List.of("a", "b", "c", "d"), 0)).toList();
    }

    /** Nobody touches the game: it still gets to its end, and every kind of choice was made. */
    @Test
    void aGameWhereTheTimeAlwaysRunsOutStillEnds() {
        Set<TurnPhase> helped = EnumSet.noneOf(TurnPhase.class);
        for (int seed = 0; seed < 8; seed++) {
            Game game = game(false, seed);
            GameController controller = controller(game);
            game.start();
            for (int step = 0; step < 100_000 && game.phase() != TurnPhase.GAME_OVER; step++) {
                if (game.phase() == TurnPhase.ANSWER_QUESTION) {
                    int question = game.currentQuestion().id();
                    controller.timeUp();
                    assertEquals(question, game.currentQuestion().id(), "a question has its own 45 seconds");
                    game.answer(-1);
                } else {
                    helped.add(game.phase());
                    controller.timeUp();
                }
            }
            assertEquals(TurnPhase.GAME_OVER, game.phase());
        }
        assertTrue(helped.containsAll(EnumSet.of(TurnPhase.ROLL, TurnPhase.CHOOSE_MOVE,
                TurnPhase.CHOOSE_PUSH_TARGET)), "only " + helped);
    }

    @Test
    void nothingHappensInAPauseOrOnAComputersTurn() {
        Game paused = game(false, 1);
        paused.start();
        paused.pause();
        controller(paused).timeUp();
        assertEquals(null, paused.lastRoll());
        assertTrue(paused.recentLog().isEmpty());
        Game computers = game(true, 1);
        computers.start();
        controller(computers).timeUp();
        assertTrue(computers.recentLog().isEmpty());
        assertEquals(TurnPhase.ROLL, computers.phase());
    }
}
