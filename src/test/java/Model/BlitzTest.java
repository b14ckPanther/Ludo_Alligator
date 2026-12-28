package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The short game: two pieces each, everything else by the same rules. */
class BlitzTest {
    private static final List<Question> BANK = bank();

    private static List<Question> bank() {
        List<Question> all = new ArrayList<>();
        for (QuestionLevel level : QuestionLevel.values()) {
            for (int i = 0; i < 20; i++) {
                all.add(new Question(all.size() + 1, level, "Testing", "Question " + all.size() + "?",
                        List.of("a", "b", "c", "d"), 0));
            }
        }
        return all;
    }

    private static Game game(Difficulty level, long seed, boolean blitz, boolean powers) {
        Random random = new Random(seed);
        GameConfig.Builder config = GameConfig.builder().difficulty(level).blitz(blitz).powers(powers);
        for (PlayerColor color : PlayerColor.values()) {
            config.seat(color.displayName(), color, true);
        }
        Game game = new Game(config.build(), BoardFactory.create(level, random), random);
        if (level != Difficulty.EASY) {
            game.useQuestions(new QuestionDeck(() -> BANK, random));
        }
        return game;
    }

    /** Plays until the game is over or this many rolls were made. */
    private static int play(Game game, long seed, int most) {
        ComputerPlayer computer = new ComputerPlayer(new Random(seed));
        int rolls = 0;
        while (game.phase() != TurnPhase.GAME_OVER && rolls < most) {
            switch (game.phase()) {
                case ROLL -> {
                    game.roll();
                    rolls++;
                }
                case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
                case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
                default -> game.answer(0);
            }
        }
        return rolls;
    }

    @Test
    void aGameIsNormalUnlessItIsAskedFor() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).seat("A", PlayerColor.RED)
                .seat("B", PlayerColor.BLUE).build();
        assertFalse(config.blitz());
        Game game = game(Difficulty.EASY, 1, false, false);
        assertEquals(4, game.piecesEach());
        assertFalse(game.isBlitz());
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void everyLevelIsPlayedToTheEndWithTwoPieces(Difficulty level) {
        long shorter = 0;
        for (int seed = 0; seed < 30; seed++) {
            Game blitz = game(level, seed, true, seed % 2 == 0);
            List<String> log = new ArrayList<>();
            blitz.addListener(new GameListener() {
                @Override
                public void log(String line) {
                    log.add(line);
                }
            });
            blitz.start();
            int rolls = play(blitz, seed, 100_000);
            assertEquals(TurnPhase.GAME_OVER, blitz.phase());
            Player first = blitz.ranking().get(0);
            assertEquals(2, first.pieces().size());
            assertEquals(2, blitz.finishedCount(first));
            assertTrue(log.stream().anyMatch(l -> l.contains("reached the finish (2/2)")));
            assertTrue(log.contains(first.name() + " brought both pieces home and is #1"));
            Game normal = game(level, seed, false, false);
            normal.start();
            shorter += rolls < play(normal, seed, 100_000) ? 1 : 0;
        }
        assertTrue(shorter >= 28, shorter + " of 30 are shorter");
    }

    @Test
    void aSavedBlitzGameGoesOnAsBlitz() {
        Game game = game(Difficulty.HARD, 4, true, true);
        game.start();
        play(game, 4, 60);
        SavedGame saved = game.snapshot();
        assertTrue(saved.isBlitz());
        Game again = Game.restore(saved, new QuestionDeck(() -> BANK, new Random(4)), new Random(4));
        assertTrue(again.isBlitz());
        again.goOn();
        assertEquals(saved.seats(), again.snapshot().seats());
        play(again, 9, 100_000);
        assertEquals(TurnPhase.GAME_OVER, again.phase());
        Game normal = game(Difficulty.HARD, 4, false, false);
        normal.start();
        assertFalse(normal.snapshot().isBlitz());
    }

    @Test
    void aSavedGameCantMixTwoAndFourPieces() {
        Game game = game(Difficulty.EASY, 2, true, false);
        game.start();
        SavedGame s = game.snapshot();
        List<SavedGame.Seat> seats = new ArrayList<>(s.seats());
        SavedGame.Seat last = seats.remove(3);
        seats.add(new SavedGame.Seat(last.name(), last.color(), last.computer(), last.rank(), last.skipsTurn(),
                List.of(-1, -1, -1, -1)));
        SavedGame mixed = new SavedGame(s.difficulty(), s.playedMillis(), seats, s.specials(), s.current(), s.phase(),
                s.sixesInRow(), s.bonusRolls(), s.extraRoll(), s.lastRoll(), s.lastRollWasBonus(), s.question(),
                s.questionBy(), s.asked(), s.log());
        assertThrows(IllegalArgumentException.class, () -> Game.restore(mixed, null, new Random(1)));
    }
}
