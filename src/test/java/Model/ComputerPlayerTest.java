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
        List<Move> moves = game.findLegalMoves(red, new DiceRoll(3));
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
        List<Move> moves = game.findLegalMoves(red, new DiceRoll(4));
        assertEquals(at, computer.chooseMove(game, moves).to());
    }

    @Test
    void bringsAPieceOutOnASix() {
        red.pieces().get(0).moveTo(30);
        List<Move> moves = game.findLegalMoves(red, new DiceRoll(6));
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
}
