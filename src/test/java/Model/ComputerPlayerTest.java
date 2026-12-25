package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The computer player's choices (US-19). */
class ComputerPlayerTest {
    private Game game;
    private Player red;
    private Player green;
    private ComputerPlayer computer;

    @BeforeEach
    void setUp() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Aya", PlayerColor.RED, true).seat("Lama", PlayerColor.GREEN).build();
        Random random = new Random(4);
        game = new Game(config, BoardFactory.create(Difficulty.EASY, random), random);
        red = game.players().get(0);
        green = game.players().get(1);
        computer = new ComputerPlayer(new Random(1));
    }

    @Test
    void seatFlagMakesAComputerPlayer() {
        assertTrue(red.isComputer());
        assertEquals(false, green.isComputer());
    }

    @Test
    void finishingBeatsEverythingElse() {
        Piece nearHome = red.pieces().get(0);
        nearHome.moveTo(game.board().finishIndex() - 3);
        red.pieces().get(1).moveTo(5);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(3));
        assertEquals(nearHome, computer.chooseMove(game, moves).piece());
    }

    @Test
    void capturesWhenItCan() {
        int at = 9;
        while (game.board().route(PlayerColor.RED).get(at).isProtected()) {
            at++;
        }
        Square target = game.board().route(PlayerColor.RED).get(at);
        green.pieces().get(0).moveTo(game.board().route(PlayerColor.GREEN).indexOf(target));
        red.pieces().get(0).moveTo(at - 4);
        red.pieces().get(1).moveTo(at + 10);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(4));
        assertEquals(at, computer.chooseMove(game, moves).to());
    }

    @Test
    void bringsAPieceOutOnASix() {
        red.pieces().get(0).moveTo(30);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(6));
        assertTrue(computer.chooseMove(game, moves).isEnter());
    }

    @Test
    void noMoveToChooseIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> computer.chooseMove(game, List.of()));
    }

    @Test
    void answersEasyQuestionsRightMoreOftenThanHard() {
        Question easy = new Question(1, QuestionLevel.EASY, "T", "Q?", List.of("a", "b", "c", "d"), 2);
        Question hard = new Question(2, QuestionLevel.HARD, "T", "Q?", List.of("a", "b", "c", "d"), 2);
        int easyRight = 0;
        int hardRight = 0;
        for (int i = 0; i < 2000; i++) {
            easyRight += computer.answer(easy) == 2 ? 1 : 0;
            hardRight += computer.answer(hard) == 2 ? 1 : 0;
        }
        assertTrue(easyRight > 1550 && easyRight < 1850, "easy right " + easyRight);
        assertTrue(hardRight > 750 && hardRight < 1050, "hard right " + hardRight);
    }

    @Test
    void wrongAnswerIsAlwaysAnotherValidAnswer() {
        Question q = new Question(1, QuestionLevel.HARD, "T", "Q?", List.of("a", "b", "c", "d"), 0);
        for (int i = 0; i < 500; i++) {
            int a = computer.answer(q);
            assertTrue(a >= 0 && a < 4);
        }
    }

    @Test
    void pushesBackTheOpponentClosestToItsFinish() {
        Piece far = green.pieces().get(0);
        Piece near = green.pieces().get(1);
        far.moveTo(40);
        near.moveTo(5);
        assertEquals(far, computer.choosePushTarget(List.of(near, far)));
        assertNotEquals(near, computer.choosePushTarget(List.of(near, far)));
    }

    // ---- how a move is scored: every move also gets 0.1 for each square of its place

    /** The score without its small random part. */
    private double score(Game game, Piece piece, int from, int to) {
        ComputerPlayer exact = new ComputerPlayer(new Random() {
            @Override
            public double nextDouble() {
                return 0;
            }
        });
        return exact.score(game, new Move(piece, from, to));
    }

    /** The points a move of Red gets for what it does, without the 0.1 for each square. */
    private double points(int from, int to) {
        Piece piece = red.pieces().get(0);
        piece.moveTo(from);
        return score(game, piece, from, to) - 0.1 * to;
    }

    /** A place on Red's way of this type, with room behind it on Green's way too. */
    private int place(SquareType type) {
        for (int i = 12; i < game.board().homeColumnStart(); i++) {
            if (game.board().route(PlayerColor.RED).get(i).type() == type && onGreensWay(i) > 11) {
                return i;
            }
        }
        throw new AssertionError("no " + type + " square");
    }

    private int onGreensWay(int redPlace) {
        return game.board().route(PlayerColor.GREEN).indexOf(game.board().route(PlayerColor.RED).get(redPlace));
    }

    private void greenBehind(int redPlace, int squares) {
        green.pieces().get(0).moveTo(onGreensWay(redPlace) - squares);
    }

    @Test
    void finishingGetsTheMostPoints() {
        int finish = game.board().finishIndex();
        assertEquals(115, points(finish - 3, finish), 0.001, "100, and 15 for a protected square");
    }

    @Test
    void leavingTheCastleGetsPoints() {
        assertEquals(55, points(Piece.IN_CASTLE, 0), 0.001, "40, and 15 for the protected start square");
    }

    @Test
    void capturingGetsPoints() {
        int at = place(SquareType.NORMAL);
        greenBehind(at, 0);
        assertEquals(60, points(at - 10, at), 0.001);
    }

    @Test
    void safeAndHomeSquaresGetPoints() {
        int safe = place(SquareType.SAFE);
        assertEquals(15, points(safe - 10, safe), 0.001);
        int home = game.board().homeColumnStart();
        assertEquals(35, points(home - 10, home), 0.001, "20, and 15 for a protected square");
    }

    @Test
    void aSurpriseSquareGetsAFewPoints() {
        Game medium = new Game(GameConfig.builder().difficulty(Difficulty.MEDIUM)
                .seat("Aya", PlayerColor.RED, true).seat("Lama", PlayerColor.GREEN).build(),
                BoardFactory.create(Difficulty.MEDIUM, new Random(1)), new Random(1));
        Board board = medium.board();
        int at = 1;
        while (board.route(PlayerColor.RED).get(at).type() != SquareType.SURPRISE) {
            at++;
        }
        Piece piece = medium.players().get(0).pieces().get(0);
        assertEquals(23 + 0.1 * at, score(medium, piece, 0, at), 0.001, "8, and 15 for a protected square");
    }

    @Test
    void landingInFrontOfAnOpponentCostsPoints() {
        int at = place(SquareType.NORMAL);
        assertEquals(0, points(at - 10, at), 0.001, "nobody near");
        for (int squares = 1; squares <= 6; squares++) {
            greenBehind(at, squares);
            assertEquals(-30, points(at - 10, at), 0.001, squares + " squares in front of Green");
        }
    }

    @Test
    void anOpponentThatCannotReachItIsNoDanger() {
        int at = place(SquareType.NORMAL);
        greenBehind(at, 7);
        assertEquals(0, points(at - 10, at), 0.001, "seven squares are too far for one die");
        greenBehind(at, -1);
        assertEquals(0, points(at - 10, at), 0.001, "Green already passed it");
    }

    @Test
    void aProtectedSquareIsNeverInDanger() {
        int safe = place(SquareType.SAFE);
        greenBehind(safe, 1);
        assertEquals(15, points(safe - 10, safe), 0.001);
    }

    @Test
    void gettingAwayFromDangerGetsPoints() {
        int from = place(SquareType.NORMAL);
        int to = from + 1;
        while (game.board().route(PlayerColor.RED).get(to).type() != SquareType.NORMAL || to - from < 7) {
            to++;
        }
        greenBehind(from, 2);
        assertEquals(20, points(from, to), 0.001);
    }

    @Test
    void aWrongAnswerCanBeAnyOfTheOtherThree() {
        Question q = new Question(1, QuestionLevel.HARD, "T", "Q?", List.of("a", "b", "c", "d"), 1);
        int[] times = new int[Question.ANSWERS];
        for (int i = 0; i < 4000; i++) {
            times[computer.answer(q)]++;
        }
        assertTrue(times[0] > 500 && times[2] > 500 && times[3] > 500, java.util.Arrays.toString(times));
    }

    @Test
    void anOwnPieceOnTheSquareIsNotACapture() {
        int at = place(SquareType.NORMAL);
        double empty = points(at - 1, at);
        red.pieces().get(1).moveTo(at);
        assertEquals(empty, points(at - 1, at), 1e-9);
    }
}
