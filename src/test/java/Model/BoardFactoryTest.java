package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The boards the factory builds (Factory pattern, P-BRD-1 to P-BRD-7). */
class BoardFactoryTest {

    private static Board board(Difficulty difficulty, long seed) {
        return BoardFactory.create(difficulty, new Random(seed));
    }

    @Test
    void easyIsTheClassicBoard() {
        Board b = board(Difficulty.EASY, 1);
        assertEquals(15, b.size());
        assertEquals(1, b.rings().size());
        assertEquals(52, b.track().size());
    }

    @Test
    void mediumAddsOneRingAround() {
        Board b = board(Difficulty.MEDIUM, 1);
        assertEquals(17, b.size());
        assertEquals(2, b.rings().size());
        assertEquals(64, b.rings().get(0).size());
        assertEquals(52, b.rings().get(1).size());
        assertEquals(116, b.track().size());
    }

    @Test
    void hardAddsASecondRingAroundMedium() {
        Board b = board(Difficulty.HARD, 1);
        assertEquals(19, b.size());
        assertEquals(3, b.rings().size());
        assertEquals(72, b.rings().get(0).size());
        assertEquals(64, b.rings().get(1).size());
        assertEquals(52, b.rings().get(2).size());
        assertEquals(188, b.track().size());
    }

    @Test
    void hardStartSquaresAreOnTheOuterCorners() {
        Board b = board(Difficulty.HARD, 3);
        Set<String> corners = Set.of("0,0", "0,18", "18,18", "18,0");
        for (PlayerColor color : PlayerColor.values()) {
            Square start = b.route(color).get(0);
            assertTrue(corners.contains(start.row() + "," + start.col()), color.name());
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void specialSquaresMatchTheLevel(Difficulty difficulty) {
        Board b = board(difficulty, 5);
        assertEquals(difficulty.safeSquares(), b.count(SquareType.SAFE));
        assertEquals(difficulty.arrowSquares(), b.count(SquareType.ARROW));
        assertEquals(3L * difficulty.questionsPerLevel(), b.count(SquareType.QUESTION));
        assertEquals(difficulty.surpriseSquares(), b.count(SquareType.SURPRISE));
        assertEquals(4, b.count(SquareType.START));
        assertEquals(4L * BoardFactory.HOME_SQUARES, b.count(SquareType.HOME));
    }

    @ParameterizedTest
    @EnumSource(value = Difficulty.class, names = {"MEDIUM", "HARD"})
    void questionSquaresOfEveryLevel(Difficulty difficulty) {
        Board b = board(difficulty, 9);
        for (QuestionLevel level : QuestionLevel.values()) {
            long n = b.track().stream()
                    .filter(s -> s.type() == SquareType.QUESTION && s.questionLevel() == level).count();
            assertEquals(difficulty.questionsPerLevel(), n, level.displayName());
        }
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void everyColorHasARouteOfTheSameLength(Difficulty difficulty) {
        Board b = board(difficulty, 2);
        int length = b.route(PlayerColor.RED).size();
        for (PlayerColor color : PlayerColor.values()) {
            List<Square> route = b.route(color);
            assertEquals(length, route.size(), color.name());
            assertEquals(SquareType.START, route.get(0).type());
            assertEquals(color, route.get(0).owner());
            assertEquals(SquareType.FINISH, b.finish(color).type());
            for (int i = b.homeColumnStart(); i < b.finishIndex(); i++) {
                assertEquals(SquareType.HOME, route.get(i).type());
                assertEquals(color, route.get(i).owner());
            }
            // a route never visits the same square twice
            assertEquals(route.size(), new HashSet<>(route).size());
        }
    }

    @Test
    void mediumRouteGoesRoundBothRings() {
        Board b = board(Difficulty.MEDIUM, 2);
        Set<Integer> rings = new HashSet<>();
        for (Square s : b.route(PlayerColor.GREEN)) {
            if (s.isTrack()) {
                rings.add(s.ring());
            }
        }
        assertEquals(Set.of(0, 1), rings);
    }

    @Test
    void hardRouteGoesRoundAllThreeRings() {
        Board b = board(Difficulty.HARD, 2);
        Set<Integer> rings = new HashSet<>();
        for (Square s : b.route(PlayerColor.BLUE)) {
            if (s.isTrack()) {
                rings.add(s.ring());
            }
        }
        assertEquals(Set.of(0, 1, 2), rings);
    }

    @Test
    void specialSquaresMoveBetweenGames() {
        Board first = board(Difficulty.MEDIUM, 1);
        Board second = board(Difficulty.MEDIUM, 2);
        assertNotEquals(positions(first, SquareType.QUESTION), positions(second, SquareType.QUESTION));
        assertEquals(positions(first, SquareType.SAFE), positions(board(Difficulty.MEDIUM, 1), SquareType.SAFE));
    }

    @Test
    void specialSquaresAreOnlyOnTheTrack() {
        for (Difficulty difficulty : List.of(Difficulty.MEDIUM, Difficulty.HARD)) {
            Board b = board(difficulty, 4);
            for (Square s : b.squares()) {
                if (s.type() == SquareType.SAFE || s.type() == SquareType.QUESTION || s.type() == SquareType.SURPRISE) {
                    assertTrue(s.isTrack(), s.toString());
                }
            }
        }
    }

    private static Set<String> positions(Board b, SquareType type) {
        Set<String> cells = new HashSet<>();
        for (Square s : b.squares()) {
            if (s.type() == type) {
                cells.add(s.row() + "," + s.col());
            }
        }
        return cells;
    }
}
