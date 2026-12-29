package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Builds the board for a difficulty (Factory pattern). The rest of the game
 * only calls {@link #create}, so it doesn't need to know how a level's board
 * is put together.
 *
 * <p><b>Shape.</b> The classic 15x15 cross (52 squares) is always in the
 * middle. Medium adds one ring of squares around it, the edge of a 17x17
 * grid (64 squares). Hard adds a second ring around that one, the edge of
 * a 19x19 grid (72 squares), so a Hard piece goes round three rings.
 *
 * <p><b>Route (P-BRD-7).</b> A piece starts on its start square, goes
 * clockwise round the outer ring to its own arrow, then moves one square
 * inwards to the next ring and goes round that one to its next arrow, and
 * after the inner ring it enters its home column. The arrows of one color
 * are on a small "staircase", one row lower on each inner ring, so a piece
 * goes a full lap round every ring.
 *
 * <p><b>Colors.</b> We only write the squares for Red (top-left castle).
 * Green, Yellow and Blue get the same squares turned 90 degrees clockwise
 * once, twice or three times, so all routes are the same length.
 *
 * <p><b>Specials (P-BRD-5).</b> Start and arrow squares are fixed. Safe,
 * question and surprise squares are put at random on normal track squares
 * every game.
 */
public final class BoardFactory {
    public static final int HOME_SQUARES = 5;
    static final int CLASSIC = 15;

    private BoardFactory() { }

    public static Board create(Difficulty difficulty, Random random) {
        Board board = withoutSpecials(difficulty);
        placeSpecials(board, difficulty, random);
        return board;
    }

    /** The random squares of this board, for {@link #restore}. */
    static List<SavedGame.Special> specials(Board board) {
        return board.track().stream()
                .filter(s -> s.type() == SquareType.SAFE || s.type() == SquareType.QUESTION
                        || s.type() == SquareType.SURPRISE)
                .map(s -> new SavedGame.Special(s.row(), s.col(), s.type(), s.questionLevel())).toList();
    }

    /**
     * The board of a saved game, with its special squares where they were.
     *
     * @throws IllegalArgumentException if they can't be from a board of this level
     */
    static Board restore(Difficulty difficulty, List<SavedGame.Special> specials) {
        Board board = withoutSpecials(difficulty);
        for (SavedGame.Special s : specials) {
            Square square = board.at(s.row(), s.col());
            if (square == null || !square.isTrack() || square.type() != SquareType.NORMAL) {
                throw new IllegalArgumentException("No special square can be at " + s.row() + "," + s.col());
            }
            if (s.type() == SquareType.QUESTION && s.level() != null) {
                square.markQuestion(s.level());
            } else if (s.type() == SquareType.SAFE || s.type() == SquareType.SURPRISE) {
                square.mark(s.type(), null);
            } else {
                throw new IllegalArgumentException("Not a special square: " + s.type());
            }
        }
        if (board.count(SquareType.SAFE) != difficulty.safeSquares()
                || board.count(SquareType.SURPRISE) != difficulty.surpriseSquares()
                || board.count(SquareType.QUESTION)
                        != (long) difficulty.questionsPerLevel() * QuestionLevel.values().length) {
            throw new IllegalArgumentException("Wrong number of special squares");
        }
        return board;
    }

    /** The track, the home columns and the routes; no random squares yet. */
    private static Board withoutSpecials(Difficulty difficulty) {
        int n = difficulty.gridSize();
        int offset = (n - CLASSIC) / 2;      // where the classic cross starts inside the bigger grid
        int center = offset + 7;             // middle row/column of the board
        int rings = difficulty.ringCount();
        Board board = new Board(n);

        // 1. the shared track: outer rings first, the classic cross last
        List<List<int[]>> ringCells = new ArrayList<>();
        for (int t = 0; t < rings - 1; t++) {
            ringCells.add(edgeOfGrid(n, t));
        }
        ringCells.add(crossTrack(offset));
        board.setTrack(layTrack(board, ringCells));

        // 2. Red's route in grid cells, then the same route turned for each color
        List<int[]> redRoute = redRoute(difficulty, ringCells, offset, center);
        for (PlayerColor color : PlayerColor.values()) {
            List<Square> route = layRoute(board, color, redRoute);
            route.get(0).mark(SquareType.START, color);
            for (int t = 0; t < rings; t++) {
                int[] arrow = rotate(arrowCell(t, rings, center), n, color.quadrant());
                board.at(arrow[0], arrow[1]).mark(SquareType.ARROW, color);
            }
            board.setRoute(color, route);
        }
        return board;
    }

    /** Puts the squares of all rings on the board, one ring after the other. */
    private static List<Square> layTrack(Board board, List<List<int[]>> ringCells) {
        List<Square> track = new ArrayList<>();
        for (int t = 0; t < ringCells.size(); t++) {
            List<Square> ring = new ArrayList<>();
            for (int[] cell : ringCells.get(t)) {
                Square square = new Square(cell[0], cell[1], t);
                board.put(square);
                ring.add(square);
            }
            board.addRing(ring);
            track.addAll(ring);
        }
        return track;
    }

    /** The route of this color: squares of the track, then its own home squares and its finish. */
    private static List<Square> layRoute(Board board, PlayerColor color, List<int[]> redRoute) {
        List<Square> route = new ArrayList<>();
        for (int i = 0; i < redRoute.size(); i++) {
            int[] cell = rotate(redRoute.get(i), board.size(), color.quadrant());
            int fromEnd = redRoute.size() - 1 - i;
            Square square;
            if (fromEnd == 0) {
                square = new Square(cell[0], cell[1], -1);
                square.mark(SquareType.FINISH, color);
            } else if (fromEnd <= HOME_SQUARES) {
                square = new Square(cell[0], cell[1], -1);
                square.mark(SquareType.HOME, color);
                board.put(square);
            } else {
                square = board.at(cell[0], cell[1]);
            }
            route.add(square);
        }
        return route;
    }

    /** Red's whole route: track squares ring by ring, then 5 home squares and the finish. */
    private static List<int[]> redRoute(Difficulty difficulty, List<List<int[]>> rings, int offset, int center) {
        List<int[]> route = new ArrayList<>();
        // Easy: the classic start next to the castle. Medium and Hard: the outer corner next to the castle.
        int[] entry = difficulty == Difficulty.EASY ? new int[]{6, 1} : new int[]{0, 0};
        for (int t = 0; t < rings.size(); t++) {
            List<int[]> ring = rings.get(t);
            int[] arrow = arrowCell(t, rings.size(), center);
            int i = indexOf(ring, entry);
            while (true) {
                int[] cell = ring.get(i);
                route.add(cell);
                if (same(cell, arrow)) {
                    break;
                }
                i = (i + 1) % ring.size();
            }
            // at the arrow the piece steps one square inwards, onto the next ring
            entry = new int[]{arrow[0], arrow[1] + 1};
        }
        for (int k = 1; k <= HOME_SQUARES + 1; k++) {
            route.add(new int[]{center, offset + k});
        }
        return route;
    }

    /** Red's arrow on ring t: one row lower on each inner ring, the last one in line with the home column. */
    static int[] arrowCell(int t, int rings, int center) {
        return new int[]{center - (rings - 1 - t), t};
    }

    /** The edge of the grid, t squares in from the outside, clockwise from the top-left corner. */
    static List<int[]> edgeOfGrid(int n, int t) {
        int last = n - 1 - t;
        List<int[]> cells = new ArrayList<>();
        for (int c = t; c <= last; c++) cells.add(new int[]{t, c});             // top row
        for (int r = t + 1; r <= last; r++) cells.add(new int[]{r, last});      // right column
        for (int c = last - 1; c >= t; c--) cells.add(new int[]{last, c});      // bottom row
        for (int r = last - 1; r > t; r--) cells.add(new int[]{r, t});          // left column
        return cells;
    }

    /**
     * The 52 squares of the classic cross, clockwise, starting on the left arm.
     * offset moves the cross into the middle of a bigger grid.
     */
    static List<int[]> crossTrack(int offset) {
        List<int[]> cells = new ArrayList<>();
        for (int c = 0; c <= 5; c++) cells.add(new int[]{6, c});    // left arm, top row
        for (int r = 5; r >= 0; r--) cells.add(new int[]{r, 6});    // top arm, going up
        cells.add(new int[]{0, 7});
        cells.add(new int[]{0, 8});
        for (int r = 1; r <= 5; r++) cells.add(new int[]{r, 8});    // top arm, going down
        for (int c = 9; c <= 14; c++) cells.add(new int[]{6, c});   // right arm, top row
        cells.add(new int[]{7, 14});
        cells.add(new int[]{8, 14});
        for (int c = 13; c >= 9; c--) cells.add(new int[]{8, c});   // right arm, bottom row
        for (int r = 9; r <= 14; r++) cells.add(new int[]{r, 8});   // bottom arm, going down
        cells.add(new int[]{14, 7});
        cells.add(new int[]{14, 6});
        for (int r = 13; r >= 9; r--) cells.add(new int[]{r, 6});   // bottom arm, going up
        for (int c = 5; c >= 0; c--) cells.add(new int[]{8, c});    // left arm, bottom row
        cells.add(new int[]{7, 0});
        for (int[] cell : cells) {
            cell[0] += offset;
            cell[1] += offset;
        }
        return cells;
    }

    /** Turns a cell clockwise around the middle of the grid, 90 degrees per turn. */
    static int[] rotate(int[] cell, int n, int turns) {
        int r = cell[0];
        int c = cell[1];
        for (int i = 0; i < turns; i++) {
            int newRow = c;
            int newCol = n - 1 - r;
            r = newRow;
            c = newCol;
        }
        return new int[]{r, c};
    }

    /**
     * Puts the safe, question and surprise squares for this game (P-BRD-5):
     * only on normal squares of the shared track (never on start, arrow or
     * home squares), one per square, and if possible not right next to
     * another special square, so they are spread round the board.
     */
    private static void placeSpecials(Board board, Difficulty difficulty, Random random) {
        List<Square> pool = new ArrayList<>(board.track());
        Collections.shuffle(pool, random);
        Set<Square> taken = new HashSet<>();
        for (int i = 0; i < difficulty.surpriseSquares(); i++) {
            pick(board, pool, taken).mark(SquareType.SURPRISE, null);
        }
        for (QuestionLevel level : QuestionLevel.values()) {
            for (int i = 0; i < difficulty.questionsPerLevel(); i++) {
                pick(board, pool, taken).markQuestion(level);
            }
        }
        for (int i = 0; i < difficulty.safeSquares(); i++) {
            pick(board, pool, taken).mark(SquareType.SAFE, null);
        }
    }

    /** The next shuffled normal square that is not next to a special one; any free normal square if there is none. */
    private static Square pick(Board board, List<Square> pool, Set<Square> taken) {
        for (Square square : pool) {
            if (!taken.contains(square) && square.type() == SquareType.NORMAL && !nextToSpecial(board, square)) {
                taken.add(square);
                return square;
            }
        }
        for (Square square : pool) {
            if (!taken.contains(square) && square.type() == SquareType.NORMAL) {
                taken.add(square);
                return square;
            }
        }
        throw new IllegalStateException("Not enough free squares for the special squares");
    }

    /** True if the square before or after it on its ring is not a normal square. */
    private static boolean nextToSpecial(Board board, Square square) {
        List<Square> ring = board.rings().get(square.ring());
        int i = ring.indexOf(square);
        Square before = ring.get((i - 1 + ring.size()) % ring.size());
        Square after = ring.get((i + 1) % ring.size());
        return before.type() != SquareType.NORMAL || after.type() != SquareType.NORMAL;
    }

    private static int indexOf(List<int[]> ring, int[] cell) {
        for (int i = 0; i < ring.size(); i++) {
            if (same(ring.get(i), cell)) {
                return i;
            }
        }
        throw new IllegalStateException("Cell is not on the ring: " + cell[0] + "," + cell[1]);
    }

    private static boolean same(int[] a, int[] b) {
        return a[0] == b[0] && a[1] == b[1];
    }
}
