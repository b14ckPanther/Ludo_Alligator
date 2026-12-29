package View.game;

import java.util.ArrayList;
import java.util.List;

/**
 * The way of a die that is thrown over the board by hand, worked out before it flies. Places are in squares of the
 * board, and so is the height. It lands where the hand pointed, bounces, hits the edge of the board and stops on it.
 * The number is not made here: it comes from the game, like in every other roll.
 */
final class DieThrow {
    /** One moment: the place, the height, and how far the die has turned (in whole turns). */
    record Moment(double x, double y, double height, double turned) { }

    /** Something to be heard: when, and how hard it was (0 to 1). */
    record Knock(double seconds, double force) { }

    private static final double STEP = 1 / 240.0;
    private static final double GRAVITY = 42;
    /** What is left of the speed after a bounce, after the edge, and after a second on the board. */
    private static final double BOUNCE = 0.42;
    private static final double EDGE = 0.6;
    private static final double SLIDE = 0.12;
    /** What the first landing leaves of the speed over the board. */
    private static final double LANDING = 0.55;
    private static final double SHORTEST = 0.28;
    private static final double LONGEST = 0.6;
    static final double MOST_SECONDS = 2.2;
    /** The fastest throw, in squares a second. */
    static final double FASTEST = 45;

    private final List<Moment> way = new ArrayList<>();
    private final List<Knock> knocks = new ArrayList<>();

    /**
     * @param x     where the hand let go, in squares; it can be next to the board
     * @param y     the same, down the board
     * @param vx    how fast the hand moved, in squares a second
     * @param vy    the same, down the board
     * @param size  squares on one side of the board
     * @param margin how near to the edge the middle of the die can come
     */
    DieThrow(double x, double y, double vx, double vy, int size, double margin) {
        Flight die = new Flight(x, y, margin, size - margin);
        die.start(vx, vy);
        way.add(new Moment(x, y, die.height, 0));
        while (die.time < MOST_SECONDS) {
            die.move();
            way.add(new Moment(die.x, die.y, die.height, die.turned));
            if (die.lies()) {
                break;
            }
        }
        Moment last = way.get(way.size() - 1);
        way.set(way.size() - 1, new Moment(last.x(), last.y(), 0, last.turned()));
    }

    /** The die while it flies: where it is and how fast it goes, one small step after the other. */
    private final class Flight {
        private final double low;
        private final double high;
        private double x;
        private double y;
        private double height = 1.2;
        private double sx;
        private double sy;
        private double up;
        private double force;
        private double pace;
        private double turned;
        private double time;
        private boolean landed;

        Flight(double x, double y, double low, double high) {
            this.x = x;
            this.y = y;
            this.low = low;
            this.high = high;
        }

        void start(double vx, double vy) {
            double speed = Math.hypot(vx, vy);
            double slower = speed > FASTEST ? FASTEST / speed : 1;
            force = Math.min(1, speed / FASTEST);
            double air = SHORTEST + (LONGEST - SHORTEST) * force;
            // a throw past the board lands at its edge: the die never leaves it
            double landX = Math.min(high, Math.max(low, x + vx * slower * air * 0.7));
            double landY = Math.min(high, Math.max(low, y + vy * slower * air * 0.7));
            sx = (landX - x) / air;
            sy = (landY - y) / air;
            up = GRAVITY * air / 2 - height / air;
        }

        void move() {
            time += STEP;
            x += sx * STEP;
            y += sy * STEP;
            up -= GRAVITY * STEP;
            height += up * STEP;
            if (height <= 0) {
                bounce();
            }
            if (landed) {
                slide();
            }
            pace = Math.hypot(sx, sy);
            turned += (landed ? pace * 0.35 : 2.2 + 3 * force) * STEP;
        }

        private void bounce() {
            height = 0;
            double hit = -up;
            if (hit > 1.2) {
                knocks.add(new Knock(time, Math.min(1, hit / (GRAVITY * LONGEST / 2))));
            }
            up = hit > 2.4 ? hit * BOUNCE : 0;
            double left = landed ? 0.82 : LANDING;
            sx *= left;
            sy *= left;
            landed = true;
        }

        /** On the board it gets slower, and it comes back from the edge. */
        private void slide() {
            double kept = Math.pow(SLIDE, STEP);
            sx *= kept;
            sy *= kept;
            if (x < low || x > high) {
                knocks.add(new Knock(time, Math.min(1, Math.abs(sx) / 20)));
                x = x < low ? low : high;
                sx = -sx * EDGE;
            }
            if (y < low || y > high) {
                knocks.add(new Knock(time, Math.min(1, Math.abs(sy) / 20)));
                y = y < low ? low : high;
                sy = -sy * EDGE;
            }
        }

        boolean lies() {
            return landed && height == 0 && up == 0 && pace < 0.6;
        }
    }

    /** A second die of the same throw. It goes a little another way, so the two never lie on each other. */
    static DieThrow beside(DieThrow first, double x, double y, double vx, double vy, int size, double margin) {
        DieThrow best = null;
        double far = -1;
        for (int i = 1; i <= 20; i++) {
            double turn = (i % 2 == 0 ? -1 : 1) * 0.13 * i;
            double less = 1 - 0.04 * i;
            // in a corner turning is not enough: it also bounces back to the middle
            double back = Math.max(0, i - 4) * 0.25;
            DieThrow way = new DieThrow(x, y, (vx * Math.cos(turn) - vy * Math.sin(turn)) * less + (size / 2.0 - x) * back,
                    (vx * Math.sin(turn) + vy * Math.cos(turn)) * less + (size / 2.0 - y) * back, size, margin);
            double apart = Math.hypot(way.end().x() - first.end().x(), way.end().y() - first.end().y());
            if (apart > far) {
                best = way;
                far = apart;
            }
            if (apart >= 2.6 * margin) {
                break;
            }
        }
        return best;
    }

    double seconds() {
        return (way.size() - 1) * STEP;
    }

    Moment at(double seconds) {
        int i = (int) Math.round(seconds / STEP);
        return way.get(Math.max(0, Math.min(way.size() - 1, i)));
    }

    Moment end() {
        return way.get(way.size() - 1);
    }

    List<Knock> knocks() {
        return List.copyOf(knocks);
    }
}
