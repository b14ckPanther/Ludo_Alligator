package Model;

import java.util.Random;

/**
 * Medium level: the step die and a Boost die with faces 1–3, all faces
 * equally likely (P-DIC-3).
 *
 * <p>This is the second strategy next to {@link StandardDiceStrategy}. Game
 * only calls {@code dice.roll(random)}, so adding this class didn't change
 * any of the turn code – that is the point of the Strategy pattern.
 */
public final class BoostDiceStrategy implements DiceStrategy {

    @Override
    public DiceRoll roll(Random random) {
        Trace.here();
        int step = DiceStrategy.stepDie(random);
        int boost = random.nextInt(MultiplierDie.BOOST.faces()) + 1;
        return new DiceRoll(step, boost, MultiplierDie.BOOST);
    }

    @Override
    public MultiplierDie multiplier() {
        return MultiplierDie.BOOST;
    }
}
