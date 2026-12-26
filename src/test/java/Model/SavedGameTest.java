package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A game that was left in the middle goes on exactly as if it had never been left. */
class SavedGameTest {
    private static final PlayerColor[] COLORS = PlayerColor.values();
    @TempDir
    Path folder;

    private static QuestionDeck deck(Difficulty difficulty, Random random) {
        return difficulty == Difficulty.EASY ? null : new QuestionDeck(DefaultQuestions::all, random);
    }

    private static Game newGame(Difficulty difficulty, int players, Random random) {
        GameConfig.Builder setup = GameConfig.builder().difficulty(difficulty);
        for (int p = 0; p < players; p++) {
            setup.seat("Player " + (p + 1), COLORS[p], p == 1);
        }
        Game game = new Game(setup.build(), BoardFactory.create(difficulty, random), random);
        if (difficulty != Difficulty.EASY) {
            game.useQuestions(deck(difficulty, random));
        }
        return game;
    }

    /** One action of the player, chosen by this random. */
    private static void act(Game game, Random choice) {
        switch (game.phase()) {
            case ROLL -> game.roll();
            case CHOOSE_MOVE -> game.play(game.legalMoves().get(choice.nextInt(game.legalMoves().size())));
            case CHOOSE_PUSH_TARGET ->
                    game.pushBack(game.pushTargets().get(choice.nextInt(game.pushTargets().size())));
            case ANSWER_QUESTION -> game.answer(choice.nextInt(5) - 1);
            default -> throw new IllegalStateException("The game is over");
        }
    }

    /** The state without the clock, which runs on between two looks at it. */
    private static SavedGame still(Game game) {
        SavedGame s = game.snapshot();
        return new SavedGame(s.difficulty(), 0, s.seats(), s.specials(), s.current(), s.phase(), s.sixesInRow(),
                s.bonusRolls(), s.extraRoll(), s.lastRoll(), s.lastRollWasBonus(), s.question(), s.questionBy(),
                s.asked(), s.log());
    }

    private static Game reopen(Game game, Random random) throws Exception {
        SavedGame saved = SavedGameStore.read(SavedGameStore.write(game.snapshot()));
        Game again = Game.restore(saved, deck(saved.difficulty(), random), random);
        again.goOn();
        return again;
    }

    private static List<String> ranking(Game game) {
        return game.ranking().stream().map(Player::name).toList();
    }

    /** Saved and opened again each time the game waits: nothing is lost, whatever it waits for. */
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void everyMomentOfAGameCanBeSavedAndOpenedAgain(Difficulty difficulty) throws Exception {
        Set<TurnPhase> seen = EnumSet.noneOf(TurnPhase.class);
        for (int g = 0; g < 6; g++) {
            Random random = new Random(500 + g);
            Game game = newGame(difficulty, 2 + g % 3, random);
            game.start();
            while (game.phase() != TurnPhase.GAME_OVER) {
                seen.add(game.phase());
                Game again = reopen(game, new Random(1));
                assertEquals(still(game), still(again));
                assertEquals(game.legalMoves().stream().map(m -> m.piece().number() + ":" + m.to()).toList(),
                        again.legalMoves().stream().map(m -> m.piece().number() + ":" + m.to()).toList());
                assertEquals(game.pushTargets().size(), again.pushTargets().size());
                act(game, random);
            }
        }
        assertTrue(seen.containsAll(difficulty == Difficulty.EASY
                ? EnumSet.of(TurnPhase.ROLL, TurnPhase.CHOOSE_MOVE)
                : EnumSet.complementOf(EnumSet.of(TurnPhase.GAME_OVER))), "waited only for " + seen);
    }

    /** With the same dice, the opened game and the one that was never left play the same way to the end. */
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void theOpenedGameEndsLikeTheOneThatWasNeverLeft(Difficulty difficulty) throws Exception {
        for (int g = 0; g < 30; g++) {
            Random dice = new Random(900 + g);
            Game game = newGame(difficulty, 2 + g % 3, dice);
            game.start();
            Random choice = new Random(g);
            for (int step = 0; step < 20 + g * 13 && game.phase() != TurnPhase.GAME_OVER; step++) {
                act(game, choice);
            }
            if (game.phase() == TurnPhase.GAME_OVER) {
                continue;
            }
            Random sameDice = new Random(g);
            Game again = reopen(game, sameDice);
            dice.setSeed(g);
            Random one = new Random(77);
            Random two = new Random(77);
            while (game.phase() != TurnPhase.GAME_OVER) {
                assertEquals(still(game), still(again));
                act(game, one);
                act(again, two);
            }
            assertEquals(TurnPhase.GAME_OVER, again.phase());
            assertEquals(ranking(game), ranking(again));
        }
    }

    /** Somebody is already home: the places go on from there, up to the last player. */
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void aGameWithAWinnerKeepsThePlaces(Difficulty difficulty) throws Exception {
        for (int g = 0; g < 5; g++) {
            Random dice = new Random(40 + g);
            Game game = newGame(difficulty, 4, dice);
            game.start();
            while (game.ranking().size() < 1 + g % 2) {
                act(game, dice);
            }
            Game again = reopen(game, new Random(g));
            assertEquals(ranking(game), ranking(again));
            dice.setSeed(g);
            Random one = new Random(5);
            Random two = new Random(5);
            while (game.phase() != TurnPhase.GAME_OVER) {
                act(game, one);
                act(again, two);
            }
            assertEquals(4, ranking(again).size());
            assertEquals(ranking(game), ranking(again));
        }
    }

    @Test
    void thePlayedTimeGoesOnFromWhereItWas() throws Exception {
        Game game = newGame(Difficulty.EASY, 2, new Random(1));
        game.start();
        SavedGame s = game.snapshot();
        SavedGame later = new SavedGame(s.difficulty(), 754_000, s.seats(), s.specials(), s.current(), s.phase(),
                s.sixesInRow(), s.bonusRolls(), s.extraRoll(), s.lastRoll(), s.lastRollWasBonus(), s.question(),
                s.questionBy(), s.asked(), s.log());
        Game again = Game.restore(later, null, new Random(1));
        assertEquals(754_000, again.clock().elapsedMillis(), "it stands still until the game goes on");
        again.goOn();
        Thread.sleep(15);
        assertTrue(again.isStarted());
        assertTrue(again.clock().elapsedMillis() > 754_000);
    }

    @Test
    void theScreensHearWhatTheGameWaitsFor() {
        Game game = newGame(Difficulty.EASY, 2, new Random(3));
        game.start();
        while (game.phase() != TurnPhase.CHOOSE_MOVE) {
            game.roll();
        }
        Game again = Game.restore(game.snapshot(), null, new Random(3));
        List<String> heard = new ArrayList<>();
        again.addListener(new GameListener() {
            @Override
            public void turnStarted(Player player) {
                heard.add("turn");
            }

            @Override
            public void rolled(Player player, DiceRoll roll) {
                heard.add("roll");
            }

            @Override
            public void phaseChanged(TurnPhase phase) {
                heard.add(phase.name());
            }
        });
        again.goOn();
        again.goOn();
        assertEquals(List.of("turn", "roll", "CHOOSE_MOVE"), heard, "once, in this order");
    }

    /** The open question is asked again, and the last lines are back in the log. */
    @Test
    void theQuestionAndTheLogComeBack() {
        Random random = new Random(6);
        Game game = newGame(Difficulty.HARD, 4, random);
        List<String> all = new ArrayList<>();
        List<String> heard = new ArrayList<>();
        game.addListener(new GameListener() {
            @Override
            public void log(String line) {
                all.add(line);
            }
        });
        game.start();
        while (game.phase() != TurnPhase.ANSWER_QUESTION) {
            act(game, random);
        }
        assertTrue(all.size() > Game.RECENT_LINES);
        List<String> last = all.subList(all.size() - Game.RECENT_LINES, all.size());
        assertEquals(last, game.recentLog());
        Game again = Game.restore(game.snapshot(), deck(Difficulty.HARD, random), random);
        again.addListener(new GameListener() {
            @Override
            public void log(String line) {
                heard.add(line);
            }

            @Override
            public void questionAsked(Player player, Piece piece, Question question) {
                heard.add(player.name() + piece.number() + question.id());
            }
        });
        again.goOn();
        List<String> expected = new ArrayList<>(last);
        expected.add(game.currentPlayer().name() + game.snapshot().questionBy() + game.currentQuestion().id());
        assertEquals(expected, heard);
    }

    @Test
    void onlyARunningGameIsSaved() {
        Game game = newGame(Difficulty.EASY, 2, new Random(4));
        assertFalse(game.isStarted());
        assertThrows(IllegalStateException.class, game::snapshot);
        game.start();
        Random choice = new Random(4);
        while (game.phase() != TurnPhase.GAME_OVER) {
            act(game, choice);
        }
        assertThrows(IllegalStateException.class, game::snapshot);
    }

    @Test
    void theStoreKeepsTheLastSaveAndForgetsItWhenTold() throws Exception {
        SavedGameStore store = new SavedGameStore(folder.resolve("data").resolve("saved-game.db"));
        assertTrue(store.load().isEmpty());
        Game game = newGame(Difficulty.HARD, 4, new Random(5));
        game.start();
        store.save(game.snapshot());
        game.roll();
        SavedGame second = game.snapshot();
        store.save(second);
        assertEquals(second, store.load().orElseThrow());
        store.delete();
        store.delete();
        assertTrue(store.load().isEmpty());
    }

    @Test
    void aDamagedFileIsLikeNoSavedGame() throws Exception {
        Path file = folder.resolve("saved-game.db");
        Files.writeString(file, "this is not a database, only some text that is long enough to look like one");
        assertTrue(new SavedGameStore(file).load().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> SavedGameStore.read("difficulty=EASY"));
    }

    /** The file holds no question text and no right answer (SEC-3). */
    @Test
    void anOpenQuestionIsKeptOnlyByItsNumber() throws Exception {
        Random random = new Random(6);
        Game game = newGame(Difficulty.HARD, 4, random);
        game.start();
        while (game.phase() != TurnPhase.ANSWER_QUESTION) {
            act(game, random);
        }
        String text = SavedGameStore.write(game.snapshot());
        assertFalse(text.contains(game.currentQuestion().text()));
        assertFalse(text.contains(game.currentQuestion().correctAnswer()));
        assertEquals(game.currentQuestion(), reopen(game, new Random(1)).currentQuestion());
    }

    /** If the admin deleted the open question meanwhile, another one of the same level is asked. */
    @Test
    void aDeletedQuestionIsReplacedByOneOfTheSameLevel() {
        Random random = new Random(6);
        Game game = newGame(Difficulty.HARD, 4, random);
        game.start();
        while (game.phase() != TurnPhase.ANSWER_QUESTION) {
            act(game, random);
        }
        Question gone = game.currentQuestion();
        QuestionDeck rest = new QuestionDeck(() -> DefaultQuestions.all().stream()
                .filter(q -> q.id() != gone.id()).toList(), random);
        Question other = Game.restore(game.snapshot(), rest, random).currentQuestion();
        assertNotEquals(gone.id(), other.id());
        assertEquals(gone.level(), other.level());
    }

    /** Someone changed the file: the game says no instead of going on with a broken board. */
    @Test
    void valuesThatDontFitTogetherAreRefused() throws Exception {
        Game game = newGame(Difficulty.MEDIUM, 2, new Random(8));
        game.start();
        String good = SavedGameStore.write(game.snapshot());
        String firstSpecial = good.lines().filter(l -> l.startsWith("specials=")).findFirst().orElseThrow();
        for (String[] change : new String[][]{
            {"player.0.pieces=-1 -1 -1 -1", "player.0.pieces=-1 -1 -1 999"},
            {"player.0.pieces=-1 -1 -1 -1", "player.0.pieces=-1 -1 -1"},
            {"player.0=RED false 0 false", "player.0=RED false 1 false"},
            {"player.0=RED false 0 false", "player.0=RED false -1 false"},
            {"current=0", "current=2"}, {"current=0", "current=-1"}, {"bonus=0", "bonus=-1"}, {"sixes=0", "sixes=3"}, {"played=", "played=-"},
            {"phase=ROLL", "phase=CHOOSE_MOVE"}, {"phase=ROLL", "phase=ANSWER_QUESTION"},
            {"phase=ROLL", "phase=CHOOSE_PUSH_TARGET"}, {"phase=ROLL", "phase=GAME_OVER"},
            {firstSpecial, firstSpecial.substring(0, firstSpecial.lastIndexOf(','))},
            {firstSpecial, firstSpecial.replaceFirst("=\\d+ \\d+", "=8 8")}}) {
            String bad = good.replace(change[0], change[1]);
            assertNotEquals(good, bad, change[0] + " is not in the file");
            if (change[0].equals("played=")) {
                bad = good.replaceFirst("played=\\d+", "played=-5");
            }
            assertRefused(bad, change[1]);
        }
    }

    private static void assertRefused(String text, String why) {
        assertThrows(IllegalArgumentException.class, () -> Game.restore(SavedGameStore.read(text),
                deck(Difficulty.MEDIUM, new Random(1)), new Random(1)), why);
    }

    /** All pieces of a player are home only together with a place, and the places are 1, 2, 3. */
    @Test
    void placesThatDontFollowEachOtherAreRefused() throws Exception {
        Game game = newGame(Difficulty.MEDIUM, 3, new Random(8));
        game.start();
        String home = " " + game.board().finishIndex();
        String done = home.repeat(4).trim();
        String good = SavedGameStore.write(game.snapshot()).replace("current=0", "current=2");
        String oneHome = good.replace("player.0.pieces=-1 -1 -1 -1", "player.0.pieces=" + done);
        assertRefused(oneHome, "home without a place");
        assertRefused(oneHome.replace("player.0=RED false 0", "player.0=RED false 2"), "second without a first");
        String first = oneHome.replace("player.0=RED false 0", "player.0=RED false 1");
        assertEquals(1, Game.restore(SavedGameStore.read(first), deck(Difficulty.MEDIUM, new Random(1)),
                new Random(1)).ranking().size());
        assertRefused(first.replace("current=2", "current=0"), "a finished player has no turn");
        assertRefused(first.replaceFirst("player.1=(\\w+) true 0", "player.1=$1 true 2")
                .replace("player.1.pieces=-1 -1 -1 -1", "player.1.pieces=" + done), "only one is still playing");
    }

    /** The game waits for an answer, but the piece isn't on a question square or the bank has no question. */
    @Test
    void aQuestionWithoutItsSquareIsRefused() throws Exception {
        Game game = newGame(Difficulty.MEDIUM, 2, new Random(8));
        game.start();
        String asking = SavedGameStore.write(game.snapshot()).replace("phase=ROLL", "phase=ANSWER_QUESTION")
                .replace("question=0", "question=1");
        assertRefused(asking.replace("questionBy=-1", "questionBy=0"), "the piece is in the castle");
        assertRefused(asking.replace("questionBy=-1", "questionBy=4"), "there is no such piece");
        assertRefused(asking.replace("questionBy=-1", "questionBy=0")
                .replace("player.0.pieces=-1", "player.0.pieces=0"), "the piece is on its start square");
        Random random = new Random(6);
        Game open = newGame(Difficulty.HARD, 4, random);
        open.start();
        while (open.phase() != TurnPhase.ANSWER_QUESTION) {
            act(open, random);
        }
        QuestionDeck empty = new QuestionDeck(List::of, random);
        assertThrows(IllegalArgumentException.class, () -> Game.restore(open.snapshot(), empty, random));
    }

    /** A roll that allows no move can't be waiting for one. */
    @Test
    void choosingWithoutAMoveIsRefused() throws Exception {
        Game game = newGame(Difficulty.EASY, 2, new Random(8));
        game.start();
        String text = SavedGameStore.write(game.snapshot()).replace("phase=ROLL", "phase=CHOOSE_MOVE") + "roll=3 0 NONE\n";
        assertRefused(text, "nobody can leave the castle with a three");
    }
}
