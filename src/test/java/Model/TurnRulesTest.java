package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rules that the mutation tests showed were not checked well enough, on the Medium board. */
class TurnRulesTest {
    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> reasons = new ArrayList<>();
    private Game game;
    private Board board;
    private Player red;
    private Player green;

    @BeforeEach
    void setUp() {
        board = BoardFactory.create(Difficulty.MEDIUM, new Random(1));
        game = new Game(GameConfig.builder().difficulty(Difficulty.MEDIUM)
                .seat("Aya", PlayerColor.RED).seat("Nour", PlayerColor.GREEN).build(), board, new Random() {
            @Override
            public int nextInt(int bound) {
                return dice.isEmpty() ? 0 : dice.poll();
            }
        });
        game.addListener(new GameListener() {
            @Override
            public void noMove(Player player, String reason) {
                reasons.add(reason);
            }
        });
        red = game.players().get(0);
        green = game.players().get(1);
        game.start();
    }

    private void roll(int step, int boost) {
        dice.add(step - 1);
        dice.add(boost - 1);
        game.roll();
    }

    private Piece redAt(int place) {
        Piece piece = red.pieces().get(0);
        piece.moveTo(place);
        return piece;
    }

    private void greenBlockOnRed(int place) {
        int there = board.route(PlayerColor.GREEN).indexOf(board.route(PlayerColor.RED).get(place));
        assertTrue(there >= 0);
        green.pieces().get(0).moveTo(there);
        green.pieces().get(1).moveTo(there);
    }

    private void assertReason(String part) {
        assertEquals(1, reasons.size());
        assertTrue(reasons.get(0).contains(part), reasons.get(0));
        assertSame(green, game.currentPlayer());
    }

    @Test
    void inTheHomeColumnOnlyTheStepDieCounts() {
        int start = board.homeColumnStart();
        redAt(start);
        roll(2, 3);
        assertEquals(start + 2, game.legalMoves().get(0).to(), "2 squares, not 2 x (3 - 1)");
    }

    @Test
    void onTheLastSquareBeforeItTheMultiplierStillCounts() {
        int last = board.homeColumnStart() - 1;
        redAt(last);
        roll(2, 3);
        assertEquals(last + 4, game.legalMoves().get(0).to());
    }

    @Test
    void aOneOnTheBoostDieDoesNotStopAPieceInTheHomeColumn() {
        int start = board.homeColumnStart();
        redAt(start);
        roll(3, 1);
        assertEquals(start + 3, game.legalMoves().get(0).to());
    }

    @Test
    void withAllPiecesInTheCastleTheReasonIsASix() {
        roll(5, 3);
        assertReason("needs a six");
    }

    @Test
    void aOneOnTheBoostDieIsTheReason() {
        redAt(10);
        roll(5, 1);
        assertReason("nothing moves (x0)");
    }

    @Test
    void aBlockRightInFrontIsTheReason() {
        int place = 10;
        while (!board.route(PlayerColor.GREEN).contains(board.route(PlayerColor.RED).get(place + 1))) {
            place++; // Green doesn't pass on every square of Red's way
        }
        redAt(place);
        greenBlockOnRed(place + 1);
        roll(2, 2);
        assertReason("Double Block is right in front");
    }

    @Test
    void goingPastTheFinishIsTheReason() {
        redAt(board.finishIndex() - 1);
        roll(3, 2);
        assertReason("past the finish");
    }

    @Test
    void aBlockOnTheStartSquareKeepsEveryoneInEvenWithASix() {
        greenBlockOnRed(0);
        roll(6, 2);
        assertEquals(1, reasons.size());
        assertTrue(reasons.get(0).contains("Double Block stands on the start square"), reasons.get(0));
        assertSame(red, game.currentPlayer(), "a six still gives another roll");
    }

    /** P-SUR-1 f: the extra roll of a six is not lost when the piece also wins an UltraBoost roll. */
    @Test
    void anUltraBoostRollDoesNotUseUpTheRollOfASix() {
        int surprise = -1;
        List<Square> route = board.route(PlayerColor.RED);
        for (int i = 7; i < board.homeColumnStart() && surprise < 0; i++) {
            if (route.get(i).type() == SquareType.SURPRISE) {
                surprise = i;
            }
        }
        redAt(surprise - 6);
        dice.addAll(List.of(5, 1, 95)); // a six, Boost 2 (6 squares), and 95 of 100: UltraBoost roll
        game.roll();
        Move onto = game.legalMoves().stream().filter(m -> !m.isEnter()).findFirst().orElseThrow();
        game.play(onto);
        assertTrue(game.nextRollIsBonus());
        dice.addAll(List.of(2, 0)); // 3 and UltraBoost 1: nothing moves
        game.roll();
        assertTrue(game.lastRollWasBonus() || game.lastRoll() == null);
        assertFalse(game.nextRollIsBonus());
        assertSame(red, game.currentPlayer());
        assertEquals(TurnPhase.ROLL, game.phase());
        roll(2, 1);
        assertSame(green, game.currentPlayer(), "and only one more roll");
    }
}
