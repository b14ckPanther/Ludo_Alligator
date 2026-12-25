package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where a piece goes after an answer (P-QUE-3, P-QUE-5, P-QUE-6, P-QUE-7), on the Medium board. */
class QuestionMoveTest {
    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> events = new ArrayList<>();
    private Game game;
    private Board board;
    private Player red;
    private Player green;
    private Piece piece;

    @BeforeEach
    void setUp() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.MEDIUM)
                .seat("Lama", PlayerColor.RED).seat("Sleeman", PlayerColor.GREEN).build();
        board = BoardFactory.create(Difficulty.MEDIUM, new Random(1));
        Random random = new Random() {
            @Override
            public int nextInt(int bound) {
                return dice.isEmpty() ? 0 : dice.poll();
            }
        };
        game = new Game(config, board, random);
        game.useQuestions(new QuestionDeck(DefaultQuestions::all, new Random(3)));
        game.addListener(new GameListener() {
            @Override
            public void questionAsked(Player player, Piece p, Question question) {
                events.add("asked");
            }

            @Override
            public void questionAnswered(Player player, Question question, int chosen, boolean correct) {
                events.add(correct ? "right" : "wrong");
            }

            @Override
            public void pieceMoved(Piece p, int from, int to) {
                events.add(from + ">" + to);
            }

            @Override
            public void captured(Piece attacker, Piece victim) {
                events.add("captured " + victim.color());
            }
        });
        red = game.players().get(0);
        green = game.players().get(1);
        piece = red.pieces().get(0);
        game.start();
    }

    /** Red moves 3 squares and lands on a question of this level; returns its place on the route. */
    private int land(QuestionLevel level) {
        List<Square> route = board.route(PlayerColor.RED);
        for (int i = 6; i < board.homeColumnStart(); i++) {
            if (route.get(i).type() == SquareType.QUESTION && route.get(i).questionLevel() == level) {
                piece.moveTo(i - 3);
                dice.addAll(List.of(2, 1)); // step 3, Boost 2: 3 squares
                game.roll();
                game.play(game.legalMoves().get(0));
                assertEquals(TurnPhase.ANSWER_QUESTION, game.phase());
                assertEquals(level, game.currentQuestion().level());
                return i;
            }
        }
        throw new AssertionError("no " + level + " question on the route");
    }

    private int right() {
        return game.currentQuestion().correctIndex();
    }

    private int wrong() {
        return (right() + 1) % Question.ANSWERS;
    }

    /** A place on Green's route that is the same square as this place on Red's. */
    private int greenAt(int redPlace) {
        int place = board.route(PlayerColor.GREEN).indexOf(board.route(PlayerColor.RED).get(redPlace));
        assertTrue(place > 0, "Green passes there too");
        return place;
    }

    @ParameterizedTest
    @EnumSource(QuestionLevel.class)
    void aRightAnswerMovesForwardByTheLevel(QuestionLevel level) {
        int at = land(level);
        game.answer(right());
        assertEquals(at + level.ordinal() + 1, piece.position(), "1, 2 or 3 squares");
        assertEquals(List.of((at - 3) + ">" + at, "asked", "right", at + ">" + piece.position()), events);
        assertNull(game.currentQuestion());
        assertSame(green, game.currentPlayer());
    }

    @ParameterizedTest
    @EnumSource(QuestionLevel.class)
    void aWrongAnswerMovesBackByTheLevel(QuestionLevel level) {
        int at = land(level);
        game.answer(wrong());
        assertEquals(at - level.ordinal() - 1, piece.position());
        assertSame(green, game.currentPlayer());
    }

    @Test
    void noAnswerInTimeCountsAsWrong() {
        int at = land(QuestionLevel.HARD);
        game.answer(-1);
        assertEquals(at - 3, piece.position());
        assertTrue(events.contains("wrong"));
    }

    @Test
    void theMoveNeverGoesBehindTheStartSquare() {
        piece.moveTo(2);
        assertEquals(0, game.rules().shiftTarget(piece, -3));
        assertEquals(1, game.rules().shiftTarget(piece, -1), "with room it goes the whole way");
    }

    @Test
    void theMoveStopsBeforeAnOpponentsDoubleBlock() {
        int at = land(QuestionLevel.HARD);
        int block = greenAt(at + 2);
        green.pieces().get(0).moveTo(block);
        green.pieces().get(1).moveTo(block);
        game.answer(right());
        assertEquals(at + 1, piece.position(), "one square instead of three");
    }

    @Test
    void theMoveIsCancelledWhenTheBlockIsNext() {
        int at = land(QuestionLevel.HARD);
        int block = greenAt(at + 1);
        green.pieces().get(0).moveTo(block);
        green.pieces().get(1).moveTo(block);
        game.answer(right());
        assertEquals(at, piece.position());
        assertSame(green, game.currentPlayer());
    }

    @Test
    void theMoveCapturesALonePiece() {
        int at = land(QuestionLevel.HARD);
        Square target = board.route(PlayerColor.RED).get(at + 3);
        Piece victim = green.pieces().get(0);
        victim.moveTo(greenAt(at + 3));
        game.answer(right());
        boolean protectedThere = target.type() == SquareType.SAFE || target.type() == SquareType.START;
        assertEquals(!protectedThere, victim.inCastle());
        assertEquals(!protectedThere, events.contains("captured GREEN"));
    }

    @Test
    void theMoveNeverOpensAnotherQuestionOrSurprise() {
        for (QuestionLevel level : QuestionLevel.values()) {
            setUp();
            events.clear();
            land(level);
            game.answer(right());
            assertEquals(1, events.stream().filter("asked"::equals).count());
            assertEquals(TurnPhase.ROLL, game.phase());
        }
    }
}
