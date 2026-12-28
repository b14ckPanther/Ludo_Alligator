package Controller;

import Model.ComputerPlayer;
import Model.GameConfig;
import Model.Hunt;
import Model.HuntPhase;
import Model.Piece;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Clicks and keys that come at the wrong moment must not break a hunt. */
class HuntControllerTest {
    private final Random random = new Random(3);
    private final Hunt hunt = new Hunt(List.of(new GameConfig.Seat("Aya", PlayerColor.RED),
            new GameConfig.Seat("Nour", PlayerColor.GREEN)), new QuestionDeck(() -> List.of(
            new Question(1, QuestionLevel.EASY, "Testing", "?", List.of("a", "b", "c", "d"), 2)), random), random);
    private final int[] left = {0, 0};
    private final HuntController controller = new HuntController(hunt, new ComputerPlayer(random),
            () -> left[0]++, () -> left[1]++);

    @Test
    void nothingHappensBeforeTheHuntRuns() {
        controller.roll();
        controller.answer(0);
        controller.pause();
        assertEquals(0, hunt.die());
        hunt.start();
        controller.answer(0);
        assertEquals(HuntPhase.ROLL, hunt.phase());
        controller.roll();
        assertTrue(hunt.die() > 0);
    }

    @Test
    void onlyThePiecesOfThePlayerCanBePicked() {
        hunt.start();
        controller.roll();
        Piece other = Hunt.pieces(hunt.players().get(1)).get(0);
        controller.pick(other);
        assertEquals(HuntPhase.MOVE, hunt.phase());
        controller.pick(hunt.movable().get(1));
        assertEquals(HuntPhase.ANSWER, hunt.phase());
        controller.answer(2);
        assertEquals("Nour", hunt.currentPlayer().name());
    }

    @Test
    void quitGoesHomeAndAgainStartsANewHunt() {
        controller.quit();
        controller.again();
        assertEquals(1, left[0]);
        assertEquals(1, left[1]);
    }

    @Test
    void theAlligatorOnlyPlaysInItsTurn() {
        hunt.playedBy(new Model.Alligator("Sleeman", false));
        hunt.start();
        int side = hunt.side();
        controller.alligator(Model.AlligatorMove.WALK_ON);
        controller.comeUp(3);
        controller.bite(Hunt.pieces(hunt.players().get(0)).get(0));
        assertEquals(side, hunt.side());
        for (int player = 0; player < 2; player++) {
            controller.roll();
            controller.pick(hunt.movable().get(0));
            controller.answer(2);
        }
        assertEquals(HuntPhase.ALLIGATOR, hunt.phase());
        controller.comeUp(3);
        assertEquals(side, hunt.side(), "it is not under water");
        controller.alligator(Model.AlligatorMove.WALK_BACK);
        assertEquals(Math.floorMod(side - 1, Hunt.SIDES), hunt.side());
        assertEquals("Aya", hunt.currentPlayer().name());
    }
}
