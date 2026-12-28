package Model;

import java.util.Random;

/**
 * Hard level: the step die and an UltraBoost die with faces 1–6, all faces
 * equally likely (P-DIC-3). The move is step × (N − 1) like on Medium
 * (P-DIC-4), only the multiplier goes up to 5.
 *
 * <p>The third strategy. Like Boost, it plugs in without any change to
 * the turn code in {@link Game}.
 */
public final class UltraBoostDiceStrategy implements DiceStrategy {

    @Override
    public DiceRoll roll(Random random) {
        Trace.here();
        int step = DiceStrategy.stepDie(random);
        int ultra = random.nextInt(MultiplierDie.ULTRA_BOOST.faces()) + 1;
        return new DiceRoll(step, ultra, MultiplierDie.ULTRA_BOOST);
    }

    @Override
    public MultiplierDie multiplier() {
        return MultiplierDie.ULTRA_BOOST;
    }
}
