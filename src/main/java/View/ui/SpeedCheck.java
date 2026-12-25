package View.ui;

/**
 * Finds out from the times of the frames whether this computer can keep up. The first moment does
 * not count, because everything is still getting warm, and one bad second is not enough: the
 * computer may only have been busy with something else.
 */
final class SpeedCheck {
    enum Result { MEASURING, SMOOTH, SLOW }

    static final long WARM_UP_NANOS = 1_000_000_000L;
    static final long ROUND_NANOS = 1_000_000_000L;
    /** The clock runs at 60; with fewer frames than this in a second the movement is not smooth. */
    static final int ENOUGH = 45;
    /** This many slow rounds, one after the other, mean the computer is too slow. */
    static final int SLOW_ROUNDS = 2;
    /** After a stop this long (the computer slept, the window was away) it starts over. */
    static final long BREAK_NANOS = 1_500_000_000L;

    private Result result = Result.MEASURING;
    private long last = -1;
    private long roundStart;
    private int frames;
    private int slowRounds;

    boolean isDone() {
        return result != Result.MEASURING;
    }

    /** One frame at the time {@code now}. */
    Result frame(long now) {
        if (result != Result.MEASURING) {
            return result;
        }
        if (last < 0 || now - last > BREAK_NANOS) {
            roundStart = now + WARM_UP_NANOS;
            frames = 0;
            slowRounds = 0;
        }
        last = now;
        if (now < roundStart) {
            return result;
        }
        frames++;
        long passed = now - roundStart;
        if (passed >= ROUND_NANOS) {
            boolean slow = frames * 1e9 / passed < ENOUGH;
            slowRounds = slow ? slowRounds + 1 : 0;
            if (!slow) {
                result = Result.SMOOTH;
            } else if (slowRounds == SLOW_ROUNDS) {
                result = Result.SLOW;
            }
            roundStart = now;
            frames = 0;
        }
        return result;
    }
}
