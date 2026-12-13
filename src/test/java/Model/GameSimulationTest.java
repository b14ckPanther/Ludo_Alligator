package Model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * REL-1: 100 automated games per level must all end with a full ranking, and
 * an action that isn't valid now (like rolling twice) is refused without
 * changing the game. On Medium and Hard the questions are answered at random, with
 * some timeouts, so the question moves are played too.
 */
class GameSimulationTest {
    private static final int GAMES = 100;
    private static final PlayerColor[] COLORS = PlayerColor.values();

    private static Game newGame(Difficulty difficulty, int players, Random random) {
        GameConfig.Builder setup = GameConfig.builder().difficulty(difficulty);
        for (int p = 0; p < players; p++) {
            setup.seat("Player " + (p + 1), COLORS[p]);
        }
        Game game = new Game(setup.build(), BoardFactory.create(difficulty, random), random);
        if (difficulty != Difficulty.EASY) {
            game.useQuestions(new QuestionDeck(DefaultQuestions::all, random));
        }
        return game;
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void hundredGamesAllEndWithAFullRanking(Difficulty difficulty) {
        int questions = 0;
        int surprises = 0;
        for (int g = 0; g < GAMES; g++) {
            Random random = new Random(1000 + g);
            int players = 2 + g % 3;
            Game game = newGame(difficulty, players, random);
            game.start();
            for (int step = 0; step < 200_000 && game.phase() != TurnPhase.GAME_OVER; step++) {
                switch (game.phase()) {
                    case ROLL -> game.roll();
                    case CHOOSE_MOVE -> game.play(game.legalMoves().get(random.nextInt(game.legalMoves().size())));
                    case CHOOSE_PUSH_TARGET -> {
                        surprises++;
                        game.pushBack(game.pushTargets().get(random.nextInt(game.pushTargets().size())));
                    }
                    case ANSWER_QUESTION -> {
                        questions++;
                        game.answer(random.nextInt(5) - 1); // -1 is a timeout
                    }
                    default -> { }
                }
            }
            assertEquals(TurnPhase.GAME_OVER, game.phase(), difficulty + " game " + g + " didn't end");
            List<Player> ranking = game.ranking();
            assertEquals(players, ranking.size());
            assertEquals(players, new HashSet<>(ranking).size(), "every player ranked once");
        }
        if (difficulty != Difficulty.EASY) {
            assertTrue(questions > GAMES, "questions were asked in the " + difficulty + " games: " + questions);
            assertTrue(surprises > 0, "a push-back surprise was played in the " + difficulty + " games");
        } else {
            assertEquals(0, questions, "Easy has no question squares");
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void actionsInTheWrongPhaseChangeNothing(Difficulty difficulty) {
        Random random = new Random(5);
        Game game = newGame(difficulty, 2, random);
        game.start();
        game.roll();
        if (game.phase() == TurnPhase.CHOOSE_MOVE) {
            Player player = game.currentPlayer();
            DiceRoll roll = game.lastRoll();
            Set<Move> moves = new HashSet<>(game.legalMoves());
            assertThrows(IllegalStateException.class, game::roll);
            assertThrows(IllegalStateException.class, () -> game.answer(0));
            assertSame(player, game.currentPlayer());
            assertSame(roll, game.lastRoll());
            assertEquals(moves, new HashSet<>(game.legalMoves()));
            assertEquals(TurnPhase.CHOOSE_MOVE, game.phase());
        }
    }

    /** REL-1 with computer players: 100 games per level where ComputerPlayer makes every choice. */
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void hundredComputerGamesAllEnd(Difficulty difficulty) {
        for (int g = 0; g < GAMES; g++) {
            Random random = new Random(5000 + g);
            ComputerPlayer computer = new ComputerPlayer(random);
            Game game = newGame(difficulty, 2 + g % 3, random);
            game.start();
            for (int step = 0; step < 200_000 && game.phase() != TurnPhase.GAME_OVER; step++) {
                switch (game.phase()) {
                    case ROLL -> game.roll();
                    case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
                    case ANSWER_QUESTION -> game.answer(computer.answer(game.currentQuestion()));
                    case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
                    default -> { }
                }
            }
            assertEquals(TurnPhase.GAME_OVER, game.phase(), difficulty + " computer game " + g + " didn't end");
            assertEquals(game.players().size(), game.ranking().size());
        }
    }
}
