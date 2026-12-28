package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A game goes into the colors of a picture and comes out the same. */
class HiddenGameTest {
    private static int[] picture(int size) {
        return new Random(4).ints(size, 0, 0x1000000).toArray();
    }

    private static Game played(Difficulty difficulty, int turns) {
        Random random = new Random(7);
        Game game = new Game(GameConfig.builder().difficulty(difficulty).seat("Aya", PlayerColor.RED)
                .seat("نور", PlayerColor.BLUE).seat("למא", PlayerColor.GREEN, true, BotStyle.CLEVER).build(),
                BoardFactory.create(difficulty, random), random);
        if (difficulty != Difficulty.EASY) {
            game.useQuestions(new QuestionDeck(DefaultQuestions::all, random));
        }
        game.start();
        for (int i = 0; i < turns; i++) {
            switch (game.phase()) {
                case ROLL -> game.roll();
                case CHOOSE_MOVE -> game.play(game.legalMoves().get(0));
                case CHOOSE_PUSH_TARGET -> game.pushBack(game.pushTargets().get(0));
                case ANSWER_QUESTION -> game.answer(1);
                default -> { }
            }
        }
        return game;
    }

    /** The log stays at home. An Easy game has no list of asked questions, and comes back with empty ones. */
    private static SavedGame withoutLog(SavedGame s, Map<QuestionLevel, Set<Integer>> asked) {
        return new SavedGame(s.difficulty(), s.playedMillis(), s.seats(), s.specials(), s.current(), s.phase(),
                s.sixesInRow(), s.bonusRolls(), s.extraRoll(), s.lastRoll(), s.lastRollWasBonus(), s.question(),
                s.questionBy(), asked, List.of(), s.powers(), s.duel(), s.teams());
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void theGameComesOutAsItWentIn(Difficulty difficulty) {
        for (int turns = 0; turns < 120; turns += 7) {
            SavedGame saved = played(difficulty, turns).snapshot();
            int[] pixels = picture(40_000);
            HiddenGame.hide(saved, pixels);
            SavedGame found = HiddenGame.find(pixels).orElseThrow();
            assertEquals(withoutLog(saved, found.asked()), found);
            saved.asked().forEach((level, ids) -> assertEquals(ids, found.asked().get(level)));
        }
    }

    @Test
    void noColorChangesByMoreThanOneStep() {
        int[] before = picture(40_000);
        int[] after = before.clone();
        HiddenGame.hide(played(Difficulty.HARD, 60).snapshot(), after);
        for (int i = 0; i < before.length; i++) {
            for (int place = 0; place < 24; place += 8) {
                assertTrue(Math.abs((before[i] >> place & 255) - (after[i] >> place & 255)) <= 1);
            }
            assertEquals(before[i] >>> 24, after[i] >>> 24);
        }
    }

    @Test
    void anOrdinaryPictureHasNoGame() {
        assertTrue(HiddenGame.find(picture(40_000)).isEmpty());
        assertTrue(HiddenGame.find(new int[40_000]).isEmpty());
        assertTrue(HiddenGame.find(new int[0]).isEmpty());
        assertTrue(HiddenGame.find(new int[31]).isEmpty());
        assertTrue(HiddenGame.find(new int[32]).isEmpty());
    }

    @Test
    void oneWrongBitIsNoticed() {
        int[] pixels = picture(40_000);
        HiddenGame.hide(played(Difficulty.MEDIUM, 30).snapshot(), pixels);
        assertTrue(HiddenGame.find(pixels).isPresent());
        for (int at : new int[] {0, 5, 12, 25, 40, 300, 900}) {
            int[] damaged = pixels.clone();
            damaged[at] ^= 1;
            assertTrue(HiddenGame.find(damaged).isEmpty(), "pixel " + at);
        }
    }

    @Test
    void aPictureThatWasCutOffHasNoGame() {
        int[] pixels = picture(40_000);
        HiddenGame.hide(played(Difficulty.MEDIUM, 30).snapshot(), pixels);
        assertTrue(HiddenGame.find(java.util.Arrays.copyOf(pixels, 200)).isEmpty());
    }

    @Test
    void aSmallPictureIsRefusedAndStaysAsItWas() {
        int[] small = picture(100);
        int[] before = small.clone();
        SavedGame game = played(Difficulty.EASY, 10).snapshot();
        assertThrows(IllegalArgumentException.class, () -> HiddenGame.hide(game, small));
        assertArrayEquals(before, small);
    }

    @Test
    void theGameGoesOnFromThePicture() {
        Game game = played(Difficulty.EASY, 40);
        int[] pixels = picture(40_000);
        HiddenGame.hide(game.snapshot(), pixels);
        Game again = Game.restore(HiddenGame.find(pixels).orElseThrow(), null, new Random(3));
        again.goOn();
        assertEquals(game.currentPlayer().name(), again.currentPlayer().name());
        assertEquals(game.phase(), again.phase());
        assertFalse(again.isPaused());
        assertTrue(again.recentLog().isEmpty());
    }
}
