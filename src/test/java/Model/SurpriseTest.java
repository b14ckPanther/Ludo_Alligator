package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Surprise squares (P-SUR-1) on the Medium board, with a Random that gives what the test asks for. */
class SurpriseTest {

    /** Gives the queued numbers to nextInt, then 0. */
    private static final class Scripted extends Random {
        private final Deque<Integer> next = new ArrayDeque<>();

        Scripted then(int... values) {
            for (int v : values) {
                next.add(v);
            }
            return this;
        }

        @Override
        public int nextInt(int bound) {
            return next.isEmpty() ? 0 : next.poll();
        }
    }

    private Scripted random;
    private Game game;
    private Player red;
    private Player green;
    private int surpriseAt;

    @BeforeEach
    void setUp() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.MEDIUM)
                .seat("Sleeman", PlayerColor.RED).seat("Aya", PlayerColor.GREEN).build();
        Board board = BoardFactory.create(Difficulty.MEDIUM, new Random(1));
        random = new Scripted();
        game = new Game(config, board, random);
        red = game.players().get(0);
        green = game.players().get(1);
        for (int i = 5; i < board.homeColumnStart(); i++) {
            if (board.route(PlayerColor.RED).get(i).type() == SquareType.SURPRISE) {
                surpriseAt = i;
                break;
            }
        }
        assertTrue(surpriseAt > 0, "the test board has a surprise square on Red's route");
        game.start();
    }

    /** Red's piece 1 stands 3 before the surprise square; roll 3 x (Boost 2 - 1) = 3 and draw this ticket. */
    private Piece landOnSurprise(int ticket) {
        Piece piece = red.pieces().get(0);
        piece.moveTo(surpriseAt - 3);
        random.then(2, 1, ticket);            // step 3, Boost 2, then the surprise ticket (0-99)
        game.roll();
        game.play(game.legalMoves().get(0));
        return piece;
    }

    @Test
    void oddsAreTheOnesFromTheBrief() {
        Map<Surprise, Integer> count = new EnumMap<>(Surprise.class);
        Random r = new Random(9);
        for (int i = 0; i < 100_000; i++) {
            count.merge(Surprise.draw(r), 1, Integer::sum);
        }
        int sum = 0;
        for (Surprise s : Surprise.values()) {
            sum += s.percent();
            double share = count.get(s) / 1000.0;
            assertTrue(Math.abs(share - s.percent()) < 1, s + " came " + share + "%");
        }
        assertEquals(100, sum);
    }

    @Test
    void straightToTheFinish() {
        Piece piece = landOnSurprise(0);
        assertEquals(game.board().finishIndex(), piece.position());
    }

    @Test
    void backToTheCastle() {
        Piece piece = landOnSurprise(20);
        assertTrue(piece.inCastle());
    }

    @Test
    void threeSquaresBack() {
        Piece piece = landOnSurprise(30);
        assertEquals(surpriseAt - 3, piece.position());
    }

    @Test
    void loseTheNextTurn() {
        landOnSurprise(60);
        assertTrue(red.skipsTurn());
        assertSame(green, game.currentPlayer());
        random.then(0, 0);                    // Aya rolls 1 x (Boost 1 - 1): no move
        game.roll();
        assertSame(green, game.currentPlayer(), "Sleeman's turn was skipped");
        assertFalse(red.skipsTurn(), "only one turn is lost");
    }

    @Test
    void ultraBoostRollRightAway() {
        landOnSurprise(90);
        assertSame(red, game.currentPlayer());
        assertTrue(game.nextRollIsBonus());
        DiceRoll roll = game.roll();
        assertTrue(game.lastRollWasBonus());
        assertEquals(MultiplierDie.ULTRA_BOOST, roll.kind());
    }

    @Test
    void pushAnOpponentBackHalfTheRoll() {
        Piece target = green.pieces().get(0);
        target.moveTo(10);
        landOnSurprise(10);
        assertEquals(TurnPhase.CHOOSE_PUSH_TARGET, game.phase());
        assertTrue(game.pushTargets().contains(target));
        random.then(4);                        // the step die shows 5: back 3 (half, rounded up)
        game.pushBack(target);
        assertEquals(7, target.position());
        assertSame(green, game.currentPlayer());
    }

    @Test
    void pushBackWithNoOpponentOnTheBoardDoesNothing() {
        landOnSurprise(10);
        assertEquals(TurnPhase.ROLL, game.phase());
        assertSame(green, game.currentPlayer());
    }

    @Test
    void theSurpriseRollDoesNotCountTowardThreeSixes() {
        red.pieces().get(1).moveTo(1);
        // two sixes first: 6 x (Boost 2 - 1) = 6, the move ends next to nothing special
        random.then(5, 1);
        game.roll();
        game.play(game.legalMoves().stream().filter(m -> m.piece() == red.pieces().get(1)).findFirst().orElseThrow());
        assertEquals(1, game.sixesInRow());
        landOnSurprise(90);                    // the third roll is not a six, it lands on the surprise
        random.then(5, 5);                     // the UltraBoost roll is a six
        game.roll();
        assertTrue(game.lastRollWasBonus());
        assertEquals(1, game.sixesInRow(), "the bonus six isn't counted");
    }

    @Test
    void everySurpriseTellsThePlayerWhatHappens() {
        for (Surprise s : Surprise.values()) {
            assertFalse(s.title().isBlank());
            assertTrue(s.text().endsWith("."), s + ": " + s.text());
        }
    }
}
