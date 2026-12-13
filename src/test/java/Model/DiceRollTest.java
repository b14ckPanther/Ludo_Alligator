package Model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules of one roll (P-DIC-3, P-DIC-4, P-DIC-5). */
class DiceRollTest {

    @Test
    void easyRollMovesTheStep() {
        DiceRoll roll = new DiceRoll(4);
        assertFalse(roll.hasMultiplier());
        assertEquals(4, roll.moveSteps());
    }

    @Test
    void boostMovesStepTimesFaceMinusOne() {
        assertEquals(0, new DiceRoll(5, 1, MultiplierDie.BOOST).moveSteps());
        assertEquals(5, new DiceRoll(5, 2, MultiplierDie.BOOST).moveSteps());
        assertEquals(10, new DiceRoll(5, 3, MultiplierDie.BOOST).moveSteps());
    }

    @Test
    void sixCountsWhateverTheBoostShows() {
        assertTrue(new DiceRoll(6, 1, MultiplierDie.BOOST).isSix());
        assertFalse(new DiceRoll(5, 3, MultiplierDie.BOOST).isSix());
    }

    @Test
    void stepDieOnlyShowsOneToSix() {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(0));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(7));
    }

    @Test
    void boostDieOnlyShowsOneToThree() {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, 0, MultiplierDie.BOOST));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, 4, MultiplierDie.BOOST));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, 2, MultiplierDie.NONE));
    }

    @Test
    void textShowsTheSum() {
        assertEquals("4 x (Boost 3 - 1) = 8", new DiceRoll(4, 3, MultiplierDie.BOOST).toString());
        assertEquals("4", new DiceRoll(4).toString());
    }

    @Test
    void ultraBoostMultipliesUpToFive() {
        assertEquals(0, new DiceRoll(4, 1, MultiplierDie.ULTRA_BOOST).moveSteps());
        assertEquals(12, new DiceRoll(3, 5, MultiplierDie.ULTRA_BOOST).moveSteps());
        assertEquals(30, new DiceRoll(6, 6, MultiplierDie.ULTRA_BOOST).moveSteps());
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(3, 7, MultiplierDie.ULTRA_BOOST));
    }
}
