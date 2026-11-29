package Model;

/**
 * The result of one roll: the step die and, on Medium and Hard, the
 * multiplier die (P-DIC-3).
 *
 * @param step       the step die, 1 to 6
 * @param multiplier face of the Boost / UltraBoost die, or 0 when it isn't rolled
 * @param kind       which multiplier die was rolled ({@link MultiplierDie#NONE} on Easy)
 */
public record DiceRoll(int step, int multiplier, MultiplierDie kind) {

    public DiceRoll {
        if (step < 1 || step > 6) {
            throw new IllegalArgumentException("The step die shows 1 to 6, got " + step);
        }
        if (kind == MultiplierDie.NONE ? multiplier != 0 : multiplier < 1 || multiplier > kind.faces()) {
            throw new IllegalArgumentException("A " + kind + " die can't show " + multiplier);
        }
    }

    /** A roll with only the step die (Easy). */
    public DiceRoll(int step) {
        this(step, 0, MultiplierDie.NONE);
    }

    public boolean hasMultiplier() {
        return kind != MultiplierDie.NONE;
    }

    /**
     * A six on the step die lets a piece leave the castle and gives another
     * roll, whatever the multiplier shows (P-DIC-5, P-MOV-1).
     */
    public boolean isSix() {
        return step == 6;
    }

    /**
     * Squares a piece on the shared track moves (P-DIC-4): with a multiplier
     * face N it is step × (N − 1), so face 1 gives 0; otherwise just the step.
     */
    public int moveSteps() {
        return hasMultiplier() ? step * (multiplier - 1) : step;
    }

    @Override
    public String toString() {
        return hasMultiplier() ? step + " x (" + kind.label() + " " + multiplier + " - 1) = " + moveSteps()
                : String.valueOf(step);
    }
}
