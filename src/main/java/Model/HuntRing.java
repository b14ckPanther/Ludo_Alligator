package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;

/**
 * The ground of {@link Hunt}: the ring of the Easy board, and what the alligator does to it. When it is wounded part of
 * the ring goes under water, and when it is furious some squares break. A square is its number on the ring, clockwise.
 */
final class HuntRing {
    /** So many squares break. */
    private static final int BROKEN = 6;

    private final Board board;
    private final List<Square> squares;
    private final Random random;
    private final Set<Integer> flooded = new TreeSet<>();
    private final Set<Integer> broken = new TreeSet<>();

    HuntRing(Random random) {
        this.random = random;
        board = BoardFactory.create(Difficulty.EASY, random);
        squares = board.rings().get(0);
    }

    Board board() {
        return board;
    }

    List<Square> squares() {
        return squares;
    }

    Set<Integer> flooded() {
        return Collections.unmodifiableSet(flooded);
    }

    Set<Integer> broken() {
        return Collections.unmodifiableSet(broken);
    }

    /** The side of the board this square belongs to: 0 is the top, then clockwise. */
    int sideOf(int square) {
        Square s = squares.get(square);
        int arm = board.size() / 2 - 1;
        if (s.row() < arm) {
            return 0;
        }
        if (s.col() > board.size() - 1 - arm) {
            return 1;
        }
        return s.row() > board.size() - 1 - arm ? 2 : 3;
    }

    /** The alligator can't eat a piece here. */
    boolean isSafe(int square) {
        return squares.get(square).isProtected() && !flooded.contains(square);
    }

    int startOf(PlayerColor color) {
        return squares.indexOf(board.route(color).get(0));
    }

    /** The number of this square, also after the end of the ring and before its beginning. */
    int wrap(int square) {
        return Math.floorMod(square, squares.size());
    }

    /** The way from here, square by square. Broken squares are jumped over and not counted. */
    List<Integer> path(int from, int steps) {
        List<Integer> path = new ArrayList<>(List.of(from));
        int at = from;
        for (int left = steps; left > 0; left--) {
            do {
                at = wrap(at + 1);
            } while (broken.contains(at));
            path.add(at);
        }
        return path;
    }

    /** Two of the four stars go under water, each with the squares next to it. */
    void flood() {
        List<Integer> stars = new ArrayList<>();
        for (int i = 0; i < squares.size(); i++) {
            if (squares.get(i).type() == SquareType.SAFE) {
                stars.add(i);
            }
        }
        Collections.shuffle(stars, random);
        for (int star : stars.subList(0, stars.size() / 2)) {
            for (int next = -1; next <= 1; next++) {
                flooded.add(wrap(star + next));
            }
        }
    }

    /** Only plain squares break, never two in a row and never under somebody. */
    void breakSquares(IntPredicate taken) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < squares.size(); i++) {
            all.add(i);
        }
        Collections.shuffle(all, random);
        for (int square : all) {
            if (broken.size() < BROKEN && canBreak(square) && !taken.test(square)) {
                broken.add(square);
            }
        }
    }

    private boolean canBreak(int square) {
        return squares.get(square).type() == SquareType.NORMAL && !flooded.contains(square)
                && !broken.contains(wrap(square - 1)) && !broken.contains(wrap(square + 1));
    }
}
