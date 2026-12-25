package Model;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dice of each level (Strategy pattern, P-DIC-3). */
class DiceStrategyTest {
    private static final int ROLLS = 3000;

    @Test
    void eachLevelGetsItsOwnDice() {
        assertInstanceOf(StandardDiceStrategy.class, Difficulty.EASY.diceStrategy());
        assertInstanceOf(BoostDiceStrategy.class, Difficulty.MEDIUM.diceStrategy());
        assertInstanceOf(UltraBoostDiceStrategy.class, Difficulty.HARD.diceStrategy());
    }

    @Test
    void standardDiceRollOnlyTheStepDie() {
        DiceStrategy dice = new StandardDiceStrategy();
        Random random = new Random(7);
        Set<Integer> steps = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            DiceRoll roll = dice.roll(random);
            assertEquals(MultiplierDie.NONE, roll.kind());
            steps.add(roll.step());
        }
        assertEquals(Set.of(1, 2, 3, 4, 5, 6), steps);
        assertEquals(MultiplierDie.NONE, dice.multiplier());
    }

    @Test
    void boostDiceShowEveryFaceAboutEquallyOften() {
        DiceStrategy dice = new BoostDiceStrategy();
        Random random = new Random(7);
        int[] boost = new int[4];
        Set<Integer> steps = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            DiceRoll roll = dice.roll(random);
            assertEquals(MultiplierDie.BOOST, roll.kind());
            boost[roll.multiplier()]++;
            steps.add(roll.step());
        }
        assertEquals(Set.of(1, 2, 3, 4, 5, 6), steps);
        assertEquals(0, boost[0]);
        for (int face = 1; face <= 3; face++) {
            // about 1000 each; far outside this would mean a loaded die
            assertTrue(boost[face] > 850 && boost[face] < 1150, "face " + face + " came " + boost[face] + " times");
        }
    }

    @Test
    void ultraBoostDiceShowEveryFaceAboutEquallyOften() {
        DiceStrategy dice = new UltraBoostDiceStrategy();
        Random random = new Random(11);
        int[] ultra = new int[7];
        for (int i = 0; i < 6000; i++) {
            DiceRoll roll = dice.roll(random);
            assertEquals(MultiplierDie.ULTRA_BOOST, roll.kind());
            ultra[roll.multiplier()]++;
        }
        assertEquals(0, ultra[0]);
        for (int face = 1; face <= 6; face++) {
            assertTrue(ultra[face] > 850 && ultra[face] < 1150, "face " + face + " came " + ultra[face] + " times");
        }
        assertEquals(MultiplierDie.ULTRA_BOOST, dice.multiplier());
    }

    @Test
    void sameSeedGivesSameRolls() {
        DiceStrategy dice = new BoostDiceStrategy();
        Random a = new Random(42);
        Random b = new Random(42);
        for (int i = 0; i < 50; i++) {
            assertEquals(dice.roll(a), dice.roll(b));
        }
    }

    @Test
    void everyLevelNamesItsSecondDie() {
        assertEquals(MultiplierDie.NONE, new StandardDiceStrategy().multiplier());
        assertEquals(MultiplierDie.BOOST, new BoostDiceStrategy().multiplier());
        assertEquals(MultiplierDie.ULTRA_BOOST, new UltraBoostDiceStrategy().multiplier());
    }
}
