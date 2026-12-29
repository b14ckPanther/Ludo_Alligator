package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Small rules that are easy to break without noticing: the last duel, teams, the clever computer and the board. */
class SmallRulesTest {
    private static final Question HARD = new Question(7, QuestionLevel.HARD, "Testing", "Which one?",
            List.of("a", "b", "c", "d"), 2);
    private static final int WRONG = 0;
    private static final int RIGHT = 2;

    private final Deque<Integer> dice = new ArrayDeque<>();
    private final Random random = new Random(3) {
        @Override
        public int nextInt(int bound) {
            return dice.isEmpty() ? 0 : dice.poll();
        }
    };

    private static QuestionDeck deck() {
        return new QuestionDeck(() -> List.of(HARD), new Random(1));
    }

    private static Game game(GameConfig.Builder setup, int players, Random random) {
        for (int i = 0; i < players; i++) {
            setup.seat("P" + (char) ('a' + i), PlayerColor.values()[i]);
        }
        return new Game(setup.difficulty(Difficulty.EASY).build(), BoardFactory.create(Difficulty.EASY, new Random(1)), random);
    }

    /** All three players have one piece left. The first one has just moved, so the duel is on. */
    private Game duelOfThree() {
        Game game = game(GameConfig.builder().blitz(true), 3, random);
        game.allowDuel(deck());
        for (Player player : game.players()) {
            player.pieces().get(0).moveTo(game.board().finishIndex());
            player.pieces().get(1).moveTo(5);
        }
        dice.add(0);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        return game;
    }

    @Test
    void onlyTwoPlayTheLastDuel() {
        Game game = duelOfThree();
        assertEquals(game.players().subList(0, 2), game.duel().players());
        assertThrows(IllegalArgumentException.class, () -> game.answerDuel(game.players().get(2), RIGHT));
    }

    @Test
    void afterAWrongAnswerTheScreenHearsThatTheDuelGoesOn() {
        Game game = duelOfThree();
        List<TurnPhase> heard = new ArrayList<>();
        game.addListener(new GameListener() {
            @Override
            public void phaseChanged(TurnPhase phase) {
                heard.add(phase);
            }
        });
        game.answerDuel(game.players().get(0), WRONG);
        assertEquals(List.of(TurnPhase.ANSWER_QUESTION), heard);
        assertEquals(Set.of(PlayerColor.values()[0]), game.snapshot().duel().out());
        game.answerDuel(game.players().get(1), RIGHT);
        assertEquals(Set.of(), game.snapshot().duel().out(), "nothing is left of the duel");
    }

    @Test
    void aSavedDuelWaitsForAnAnswer() throws Exception {
        String text = SavedGameStore.write(duelOfThree().snapshot());
        assertTrue(text.contains("phase=ANSWER_QUESTION"));
        assertTrue(Game.restore(SavedGameStore.read(text), deck(), random).duel().isOn());
        String bad = text.replace("phase=ANSWER_QUESTION", "phase=ROLL");
        assertThrows(IllegalArgumentException.class, () -> Game.restore(SavedGameStore.read(bad), deck(), random));
    }

    @Test
    void theLogSaysWhoPlaysForThePartner() {
        Game game = game(GameConfig.builder().teams(true), 4, random);
        Player first = game.players().get(0);
        first.pieces().forEach(p -> p.moveTo(game.board().finishIndex()));
        first.pieces().get(0).moveTo(game.board().finishIndex() - 1);
        dice.add(0);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        String line = "Pa brought all four pieces home and now plays for " + game.partnerOf(first).name();
        assertTrue(game.recentLog().contains(line), line + " is not in " + game.recentLog());
    }

    @Test
    void theReasonNamesThePlayer() {
        Game game = game(GameConfig.builder(), 2, random);
        assertEquals("Pb needs a six to leave the castle",
                game.rules().noMoveReason(game.players().get(1), new DiceRoll(3)));
    }

    @Test
    void theCleverOneCountsTheNextCapture() {
        Game game = game(GameConfig.builder(), 2, random);
        List<Square> red = game.board().route(PlayerColor.RED);
        List<Square> green = game.board().route(PlayerColor.GREEN);
        int prey = IntStream.range(22, 40).filter(i -> !red.get(i).isProtected() && red.get(i - 4).type() == SquareType.NORMAL
                && green.indexOf(red.get(i)) > 0).findFirst().orElseThrow();
        Piece mine = game.players().get(0).pieces().get(0);
        mine.moveTo(prey - 5);
        Move move = new Move(mine, prey - 5, prey - 4);
        MoveStrategy clever = BotStyle.CLEVER.strategy();
        double alone = clever.score(game, move);
        game.players().get(1).pieces().get(0).moveTo(green.indexOf(red.get(prey)));
        double threat = new BoardSight(game, move).threatAfter();
        assertTrue(threat > 0);
        assertEquals(alone + 15 * threat, clever.score(game, move), 1e-9);
    }

    @Test
    void luckOnlyDecidesBetweenEquals() {
        Game game = game(GameConfig.builder(), 2, random);
        Piece mine = game.players().get(0).pieces().get(0);
        mine.moveTo(3);
        Move move = new Move(mine, 3, 5);
        double points = game.players().get(0).style().strategy().score(game, move);
        for (long seed = 0; seed < 50; seed++) {
            double luck = new ComputerPlayer(new Random(seed)).score(game, move) - points;
            assertTrue(luck >= 0 && luck <= 0.5, "too much luck: " + luck);
        }
    }

    @Test
    void theBoardTurnsClockwise() {
        assertArrayEquals(new int[]{0, 6}, BoardFactory.rotate(new int[]{0, 6}, 15, 0));
        assertArrayEquals(new int[]{6, 14}, BoardFactory.rotate(new int[]{0, 6}, 15, 1));
        assertArrayEquals(new int[]{14, 8}, BoardFactory.rotate(new int[]{0, 6}, 15, 2));
        assertArrayEquals(new int[]{8, 0}, BoardFactory.rotate(new int[]{0, 6}, 15, 3));
        assertFalse(BoardFactory.create(Difficulty.EASY, new Random(1)).track().isEmpty());
    }
}
