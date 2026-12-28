package Model;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the X-ray is told is what really runs, and nobody is told anything without it. */
class TraceTest {
    private final List<Trace.Step> steps = new ArrayList<>();
    private final Trace.Watcher watcher = new Trace.Watcher() {
        @Override
        public void begins() {
        }

        @Override
        public void ran(Trace.Step step) {
            steps.add(step);
        }
    };

    @AfterEach
    void nobodyWatches() {
        Trace.watch(null);
    }

    private static Game game(long seed) {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Aya", PlayerColor.RED, true).seat("Nour", PlayerColor.GREEN, true).build();
        return new Game(config, BoardFactory.create(Difficulty.EASY, new Random(seed)), new Random(seed));
    }

    private Trace.Step step(String type) {
        return steps.stream().filter(s -> s.call().type().equals(type)).findFirst().orElseThrow();
    }

    @Test
    void aRollGoesThroughTheDiceAndTheRules() {
        Game game = game(1);
        game.start();
        Trace.watch(watcher);
        game.roll();
        Trace.Step dice = step("StandardDiceStrategy");
        assertEquals("roll", dice.call().method());
        assertTrue(dice.strategy());
        assertEquals(new Trace.Call(Trace.Part.MODEL, "Game", "roll"), dice.callers().get(0));
        assertEquals("findLegalMoves", step("MoveRules").call().method());
        assertFalse(step("MoveRules").strategy());
    }

    @Test
    void withoutAWatcherNothingIsToldAndTheGameIsTheSame() {
        String plain = play(3);
        Trace.watch(watcher);
        String watched = play(3);
        assertEquals(plain, watched);
        assertFalse(steps.isEmpty());
        steps.clear();
        Trace.watch(null);
        play(3);
        assertTrue(steps.isEmpty());
    }

    private static String play(long seed) {
        Game game = game(seed);
        ComputerPlayer computer = new ComputerPlayer(new Random(seed));
        StringBuilder way = new StringBuilder();
        game.start();
        for (int i = 0; i < 200 && game.phase() != TurnPhase.GAME_OVER; i++) {
            if (game.phase() == TurnPhase.ROLL) {
                game.roll();
            } else {
                Move move = computer.chooseMove(game, game.legalMoves());
                way.append(move.piece()).append(move.to()).append(' ');
                game.play(move);
            }
        }
        return way.toString();
    }

    @Test
    void aGameOnAnotherThreadIsNotMixedIn() throws InterruptedException {
        Trace.watch(watcher);
        Thread other = new Thread(() -> play(4));
        other.start();
        other.join();
        assertTrue(steps.isEmpty());
    }

    @Test
    void aLambdaHasTheNameOfItsMethod() {
        assertEquals("rolled", Trace.method("lambda$rolled$12"));
        assertEquals("roll", Trace.method("roll"));
    }

    private void assertRan(String type, String method) {
        assertEquals(method, step(type).call().method());
    }

    @Test
    void everyDiceAndEveryCharacterIsSeen() {
        Trace.watch(watcher);
        for (Difficulty difficulty : Difficulty.values()) {
            difficulty.diceStrategy().roll(new Random(1));
        }
        assertRan("StandardDiceStrategy", "roll");
        assertRan("BoostDiceStrategy", "roll");
        assertRan("UltraBoostDiceStrategy", "roll");
        Game game = game(1);
        game.start();
        Piece piece = game.currentPlayer().pieces().get(0);
        for (BotStyle style : BotStyle.values()) {
            style.strategy().score(game, new Move(piece, 2, 5));
        }
        for (String type : List.of("NormalStrategy", "AttackerStrategy", "CarefulStrategy", "RunnerStrategy", "CleverStrategy")) {
            assertRan(type, "score");
            assertTrue(step(type).strategy(), type);
        }
    }

    @Test
    void theChoiceTheStepTheQuestionAndTheSurpriseAreSeen() {
        Trace.watch(watcher);
        play(3);
        assertRan("ComputerPlayer", "chooseMove");
        assertRan("Piece", "moveTo");
        new QuestionDeck(List::of, new Random(1)).draw(QuestionLevel.EASY);
        assertRan("QuestionDeck", "draw");
        Surprise.draw(new Random(1));
        assertRan("Surprise", "draw");
    }
}
