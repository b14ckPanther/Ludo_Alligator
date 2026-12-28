package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The last duel: when it comes, who can answer, and that no turn gets lost. */
class LastDuelTest {
    private static final Question HARD = new Question(7, QuestionLevel.HARD, "Testing", "Which one?",
            List.of("a", "b", "c", "d"), 2);
    private static final Question EASY = new Question(8, QuestionLevel.EASY, "Testing", "Which one?",
            List.of("a", "b", "c", "d"), 2);

    private final Deque<Integer> dice = new ArrayDeque<>();
    private final Random random = new Random(3) {
        @Override
        public int nextInt(int bound) {
            return dice.isEmpty() ? 0 : dice.poll();
        }
    };
    private final List<String> events = new ArrayList<>();
    private final GameListener ear = new GameListener() {
        @Override
        public void turnStarted(Player player) {
            events.add("turn " + player.name());
        }

        @Override
        public void duelStarted(Player left, Player right, Question q) {
            events.add("duel " + left.name() + " " + right.name() + " " + q.id());
        }

        @Override
        public void duelAnswered(Player player, Question q, int chosen, boolean correct) {
            events.add(player.name() + " says " + chosen + " " + correct);
        }

        @Override
        public void duelEnded(Player winner, Question q) {
            events.add("winner " + (winner == null ? "nobody" : winner.name()) + " " + q.id());
        }
    };

    /** An Easy Blitz game with Red, Green and Yellow; the die gives {@code faces}. */
    private Game game(QuestionDeck deck, int... faces) {
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).blitz(true).seat("R", PlayerColor.RED)
                .seat("G", PlayerColor.GREEN).seat("Y", PlayerColor.YELLOW).build(),
                BoardFactory.create(Difficulty.EASY, new Random(1)), random);
        if (deck != null) {
            game.allowDuel(deck);
        }
        game.addListener(ear);
        roll(faces);
        return game;
    }

    private void roll(int... faces) {
        for (int face : faces) {
            dice.add(face - 1);
        }
    }

    private static QuestionDeck deck(Question... bank) {
        return new QuestionDeck(() -> List.of(bank), new Random(1));
    }

    private static void put(Game game, int player, int... places) {
        for (int i = 0; i < places.length; i++) {
            game.players().get(player).pieces().get(i).moveTo(places[i] == HOME ? game.board().finishIndex() : places[i]);
        }
    }

    private static final int HOME = 99;

    /** Red has one piece home, Green too, and Red has just moved: the duel is on and Green is next. */
    private Game duel() {
        Game game = game(deck(HARD, EASY), 1);
        put(game, 0, HOME, 5);
        put(game, 1, HOME, 8);
        put(game, 2, 3, -1);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        return game;
    }

    private Player red(Game game) {
        return game.players().get(0);
    }

    private Player green(Game game) {
        return game.players().get(1);
    }

    @Test
    void itComesBetweenTwoTurnsWhenASecondPlayerHasOnePieceLeft() {
        Game game = duel();
        assertWaitsForTheDuel(game);
        assertEquals(List.of("turn R", "duel R G 7"), events);
        assertEquals(List.of(red(game), green(game)), game.duel().players());
        assertSame(HARD, game.duel().question());
        assertFalse(game.duel().canAnswer(game.players().get(2)));
        assertFalse(game.duel().isOver());
        assertThrows(IllegalStateException.class, game::roll);
        assertEquals("Last duel: R against G", game.recentLog().get(game.recentLog().size() - 1));
    }

    private static void assertWaitsForTheDuel(Game game) {
        assertEquals(TurnPhase.ANSWER_QUESTION, game.phase());
        assertTrue(game.inDuel());
        assertNull(game.currentQuestion());
        assertThrows(IllegalStateException.class, () -> game.answer(2));
    }

    @Test
    void onePlayerAloneHasNoDuel() {
        Game game = game(deck(HARD), 1);
        put(game, 0, HOME, 5);
        put(game, 1, 4, 8);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(TurnPhase.ROLL, game.phase());
        assertEquals(List.of("turn R", "turn G"), events);
        assertFalse(game.duel().isOver(), "it can still come");
    }

    @Test
    void aNormalGameNeverHasOne() {
        Game game = game(null, 1);
        put(game, 0, HOME, 5);
        put(game, 1, HOME, 8);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        assertNull(game.duel());
        assertNull(game.snapshot().duel());
        assertEquals(List.of("turn R", "turn G"), events);
        assertThrows(IllegalStateException.class, () -> game.answerDuel(red(game), 2));
        assertThrows(IllegalStateException.class, game::duelTimeUp);
    }

    @Test
    void theWinnerRollsOnceAndThenThePlayerWhoWasNextHasTheTurn() {
        Game game = duel();
        events.clear();
        game.answerDuel(red(game), 2);
        assertEquals(List.of("R says 2 true", "winner R 7", "turn R"), events);
        assertEquals(TurnPhase.ROLL, game.phase());
        assertSame(red(game), game.currentPlayer());
        assertTrue(game.recentLog().contains("R wins the last duel and gets an extra roll"));
        assertTrue(game.duel().isOver());
        assertTrue(game.duel().players().isEmpty());
        assertNull(game.duel().question());
        roll(2, 1, 1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(green(game), game.currentPlayer());
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(game.players().get(2), game.currentPlayer(), "and it goes on as always");
    }

    @Test
    void whoWinsAndWasNextAnywayHasTheRollAndTheTurn() {
        Game game = duel();
        game.answerDuel(green(game), 2);
        roll(1, 1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(green(game), game.currentPlayer(), "the own turn is still to come");
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(game.players().get(2), game.currentPlayer());
    }

    @Test
    void theWinnerCanEndTheGameForHimselfWithTheExtraRoll() {
        Game game = duel();
        put(game, 1, HOME, game.board().finishIndex() - 1);
        game.answerDuel(green(game), 2);
        roll(1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(1, green(game).rank());
        assertSame(game.players().get(2), game.currentPlayer(), "a player who is done has no turn");
    }

    @Test
    void afterAWrongAnswerOnlyTheOtherOneCanAnswer() {
        Game game = duel();
        game.answerDuel(red(game), 0);
        assertWaitsForTheDuel(game);
        assertFalse(game.duel().canAnswer(red(game)));
        assertTrue(game.duel().canAnswer(green(game)));
        assertThrows(IllegalArgumentException.class, () -> game.answerDuel(red(game), 2));
        assertThrows(IllegalArgumentException.class, () -> game.answerDuel(game.players().get(2), 2));
        game.answerDuel(green(game), 2);
        assertSame(green(game), game.currentPlayer());
        assertTrue(events.contains("winner G 7"));
    }

    @Test
    void whenBothAreWrongTheTurnGoesOnAsIfNothingHappened() {
        Game game = duel();
        events.clear();
        game.answerDuel(green(game), 1);
        game.answerDuel(red(game), 3);
        assertEquals(List.of("G says 1 false", "R says 3 false", "winner nobody 7", "turn G"), events);
        assertEquals(TurnPhase.ROLL, game.phase());
        assertTrue(game.duel().isOver());
        assertTrue(game.recentLog().contains("Nobody was right in the last duel"));
        roll(1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(game.players().get(2), game.currentPlayer());
    }

    @Test
    void whenTheTimeIsUpNobodyRollsAgainAndItDoesNotComeBack() {
        Game game = duel();
        game.duelTimeUp();
        assertSame(green(game), game.currentPlayer());
        for (int i = 0; i < 6; i++) {
            roll(1);
            game.roll();
            game.play(game.legalMoves().get(0));
        }
        assertEquals(1, events.stream().filter(e -> e.startsWith("duel")).count());
    }

    @Test
    void nobodyAnswersWhileTheGameIsPaused() {
        Game game = duel();
        game.pause();
        assertThrows(IllegalStateException.class, () -> game.answerDuel(red(game), 2));
        assertThrows(IllegalStateException.class, game::duelTimeUp);
        game.resume();
        game.answerDuel(red(game), 2);
        assertTrue(game.duel().isOver());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void withoutAHardQuestionTheGameJustGoesOn(boolean broken) {
        QuestionDeck deck = broken ? new QuestionDeck(() -> {
            throw new IllegalStateException("no bank");
        }, new Random(1)) : deck(EASY);
        Game game = game(deck, 1);
        put(game, 0, HOME, 5);
        put(game, 1, HOME, 8);
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(List.of("turn R", "turn G"), events);
        assertTrue(game.duel().isOver());
    }

    @Test
    void theTurnLostToASurpriseIsNotLostTwice() {
        Game game = game(deck(HARD), 1);
        put(game, 0, HOME, 5);
        put(game, 1, HOME, 8);
        green(game).loseNextTurn();
        game.start();
        game.roll();
        game.play(game.legalMoves().get(0));
        game.answerDuel(green(game), 2);
        roll(1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertSame(game.players().get(2), game.currentPlayer(), "Yellow was next, because Green lost the turn");
        assertFalse(green(game).skipsTurn());
    }

    // ------------------------------------------------------------------ saving

    private Game again(Game game) throws Exception {
        SavedGame saved = SavedGameStore.read(SavedGameStore.write(game.snapshot()));
        assertEquals(game.snapshot().duel(), saved.duel());
        Game again = Game.restore(saved, deck(HARD, EASY), random);
        events.clear();
        again.addListener(ear);
        again.goOn();
        return again;
    }

    @Test
    void aGameSavedInTheDuelGoesOnInTheDuel() throws Exception {
        Game game = duel();
        game.answerDuel(red(game), 0);
        assertEquals(new SavedGame.Duel(true, false, Set.of(PlayerColor.RED), -1), game.snapshot().duel());
        assertEquals(7, game.snapshot().question());
        Game again = again(game);
        assertEquals(List.of("turn G", "duel R G 7"), events);
        assertWaitsForTheDuel(again);
        assertFalse(again.duel().canAnswer(red(again)), "no second try");
        again.answerDuel(green(again), 2);
        assertSame(green(again), again.currentPlayer());
    }

    @Test
    void aGameSavedBeforeTheExtraRollKnowsWhoIsNext() throws Exception {
        Game game = duel();
        game.answerDuel(red(game), 2);
        assertEquals(new SavedGame.Duel(false, true, Set.of(), 1), game.snapshot().duel());
        assertEquals(0, game.snapshot().question());
        Game again = again(game);
        assertSame(red(again), again.currentPlayer());
        roll(1);
        again.roll();
        again.play(again.legalMoves().get(0));
        assertSame(green(again), again.currentPlayer());
        assertEquals(-1, again.snapshot().duel().goesOn());
        assertTrue(again.duel().isOver());
    }

    @Test
    void aDuelThatDoesNotFitTheGameIsRefused() {
        SavedGame s = duel().snapshot();
        for (SavedGame.Duel wrong : new SavedGame.Duel[]{null, new SavedGame.Duel(true, true, Set.of(), -1), new SavedGame.Duel(false, false, Set.of(), -1),
            new SavedGame.Duel(true, false, Set.of(), 3), new SavedGame.Duel(true, false, Set.of(), -2),
            new SavedGame.Duel(true, false, Set.of(PlayerColor.RED, PlayerColor.GREEN), -1)}) {
            assertThrows(IllegalArgumentException.class, () -> Game.restore(with(s, s.seats(), wrong), deck(HARD), random),
                    "" + wrong);
        }
        assertThrows(IllegalArgumentException.class, () -> Game.restore(s, null, random));
        assertThrows(IllegalArgumentException.class, () -> Game.restore(s, deck(EASY), random));
        List<SavedGame.Seat> seats = new ArrayList<>(s.seats());
        SavedGame.Seat red = seats.get(0);
        seats.set(0, new SavedGame.Seat(red.name(), red.color(), false, 0, false, List.of(3, 5)));
        assertThrows(IllegalArgumentException.class, () -> Game.restore(with(s, seats, s.duel()), deck(HARD), random));
        assertWaitsForTheDuel(Game.restore(s, deck(HARD), random));
    }

    private static SavedGame with(SavedGame s, List<SavedGame.Seat> seats, SavedGame.Duel duel) {
        return new SavedGame(s.difficulty(), s.playedMillis(), seats, s.specials(), s.current(), s.phase(), s.sixesInRow(),
                s.bonusRolls(), s.extraRoll(), s.lastRoll(), s.lastRollWasBonus(), s.question(), s.questionBy(), s.asked(),
                s.log(), s.powers(), duel);
    }

    // ------------------------------------------------------------------ whole games

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void wholeGamesHaveItOnceAndComeToTheirEnd(Difficulty level) {
        List<Question> bank = new ArrayList<>();
        for (QuestionLevel l : QuestionLevel.values()) {
            for (int i = 0; i < 15; i++) {
                bank.add(new Question(bank.size() + 1, l, "Testing", "Q" + bank.size() + "?", List.of("a", "b", "c", "d"), 0));
            }
        }
        int duels = 0;
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            GameConfig.Builder config = GameConfig.builder().difficulty(level).blitz(seed % 2 == 0).powers(seed % 3 != 0);
            for (PlayerColor color : PlayerColor.values()) {
                config.seat(color.displayName(), color, true);
            }
            Game game = new Game(config.build(), BoardFactory.create(level, r), r);
            QuestionDeck deck = new QuestionDeck(() -> bank, r);
            if (level != Difficulty.EASY) {
                game.useQuestions(deck);
            }
            game.allowDuel(deck);
            events.clear();
            game.addListener(ear);
            game.start();
            ComputerPlayer computer = new ComputerPlayer(new Random(seed));
            for (int i = 0; i < 100_000 && game.phase() != TurnPhase.GAME_OVER; i++) {
                switch (game.phase()) {
                    case ROLL -> game.roll();
                    case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
                    case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
                    default -> {
                        if (!game.inDuel()) {
                            game.answer(0);
                            continue;
                        }
                        Player one = game.duel().players().stream().filter(game.duel()::canAnswer).findFirst().orElseThrow();
                        game.answerDuel(one, computer.answer(game.duel().question(), one.style()));
                    }
                }
            }
            assertEquals(TurnPhase.GAME_OVER, game.phase());
            long here = events.stream().filter(e -> e.startsWith("duel")).count();
            assertTrue(here <= 1, "more than one duel");
            duels += (int) here;
        }
        assertTrue(duels >= 30, duels + " of 40 games had a duel");
    }

    @Test
    void aComputerLeavesAPersonTimeToRead() {
        ComputerPlayer computer = new ComputerPlayer(new Random(5));
        for (int i = 0; i < 300; i++) {
            int person = computer.duelMillis(true);
            assertTrue(person >= 7000 && person < 13_000, "" + person);
            int alone = computer.duelMillis(false);
            assertTrue(alone >= 2000 && alone < 4000, "" + alone);
        }
    }
}
