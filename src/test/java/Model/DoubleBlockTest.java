package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Double Blocks (P-MOV-6, P-MOV-7, P-MOV-8) on the Easy board. */
class DoubleBlockTest {
    private Game game;
    private Board board;
    private Player red;
    private Player green;

    @BeforeEach
    void setUp() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Sleeman", PlayerColor.RED).seat("Lama", PlayerColor.GREEN).build();
        Random random = new Random(3);
        board = BoardFactory.create(Difficulty.EASY, random);
        game = new Game(config, board, random);
        red = game.players().get(0);
        green = game.players().get(1);
    }

    /** Puts two green pieces on the square that is {@code redIndex} on Red's route. */
    private Square greenBlockAt(int redIndex) {
        Square square = board.route(PlayerColor.RED).get(redIndex);
        int greenIndex = board.route(PlayerColor.GREEN).indexOf(square);
        green.pieces().get(0).moveTo(greenIndex);
        green.pieces().get(1).moveTo(greenIndex);
        return square;
    }

    @Test
    void twoPiecesOfOneColorAreABlock() {
        Square square = greenBlockAt(10);
        assertTrue(game.isBlockedFor(square, PlayerColor.RED));
        assertFalse(game.isBlockedFor(square, PlayerColor.GREEN), "own block doesn't stop its owner");
    }

    @Test
    void onePieceIsNotABlock() {
        Square square = board.route(PlayerColor.RED).get(10);
        green.pieces().get(0).moveTo(board.route(PlayerColor.GREEN).indexOf(square));
        assertFalse(game.isBlockedFor(square, PlayerColor.RED));
    }

    @Test
    void cantPassABlock() {
        greenBlockAt(10);
        red.pieces().get(0).moveTo(8);
        red.pieces().get(1).moveTo(20);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(5));
        assertEquals(List.of(new Move(red.pieces().get(1), 20, 25)), moves, "only the piece with a free way moves");
    }

    @Test
    void cantLandOnABlock() {
        greenBlockAt(10);
        red.pieces().get(0).moveTo(6);
        red.pieces().get(1).moveTo(20);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(4));
        assertEquals(List.of(new Move(red.pieces().get(1), 20, 24)), moves);
    }

    @Test
    void stopsBeforeTheBlockWhenNothingElseCanMove() {
        greenBlockAt(10);
        red.pieces().get(0).moveTo(7);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(5));
        assertEquals(List.of(new Move(red.pieces().get(0), 7, 9)), moves, "P-MOV-7: stops on the square before");
    }

    @Test
    void noMoveWhenTheBlockIsRightInFront() {
        greenBlockAt(10);
        red.pieces().get(0).moveTo(9);
        assertTrue(game.rules().findLegalMoves(red, new DiceRoll(3)).isEmpty());
    }

    @Test
    void cantComeOutOntoABlockedStart() {
        greenBlockAt(0);
        assertTrue(game.rules().findLegalMoves(red, new DiceRoll(6)).isEmpty(), "P-MOV-8");
    }

    @Test
    void comesOutWhenTheStartIsFree() {
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(6));
        assertEquals(4, moves.size());
        assertTrue(moves.stream().allMatch(Move::isEnter));
    }

    @Test
    void aBlockIsNotCaptured() {
        Square square = greenBlockAt(10);
        Piece mover = red.pieces().get(0);
        mover.moveTo(10);
        game.captureAt(mover);
        assertEquals(2, game.piecesOn(square).stream().filter(p -> p.color() == PlayerColor.GREEN).count());
    }
}
