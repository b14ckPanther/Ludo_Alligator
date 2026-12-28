package Controller;

import Model.ComputerPlayer;
import Model.GameConfig;
import Model.Hunt;
import Model.HuntPhase;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Time turns back only after a bite, and the loss is accepted only when the hunt asks. */
class TurnBackControllerTest {
    private final Random random = new Random(3);
    private final Hunt hunt = new Hunt(List.of(new GameConfig.Seat("Aya", PlayerColor.RED)), new QuestionDeck(() -> List.of(
            new Question(1, QuestionLevel.EASY, "Testing", "?", List.of("a", "b", "c", "d"), 2)), random), random);
    private final HuntController controller = new HuntController(hunt, new ComputerPlayer(random), () -> { }, () -> { });

    @BeforeEach
    void start() {
        hunt.allowTurningBack();
        hunt.start();
    }

    private void playWrong() {
        controller.roll();
        if (hunt.phase() == HuntPhase.MOVE) {
            controller.pick(hunt.movable().get(0));
        }
        controller.answer(0);
    }

    private long alive() {
        return Hunt.pieces(hunt.currentPlayer()).stream().filter(hunt::isAlive).count();
    }

    @Test
    void timeTurnsBackAfterABite() {
        controller.turnBack();
        assertTrue(hunt.hasClock(), "nothing to undo yet");
        while (!hunt.canTurnBack()) {
            playWrong();
        }
        assertEquals(1, alive());
        controller.acceptLoss();
        assertEquals(HuntPhase.ROLL, hunt.phase(), "one piece is left");
        controller.turnBack();
        assertEquals(2, alive());
        assertFalse(hunt.hasClock());
    }

    @Test
    void theLossCanBeAccepted() {
        while (hunt.phase() != HuntPhase.LAST_CHANCE) {
            playWrong();
        }
        controller.acceptLoss();
        assertEquals(HuntPhase.OVER, hunt.phase());
    }
}
