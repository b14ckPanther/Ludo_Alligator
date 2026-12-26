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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A betrayal goes through only when the hunt waits for it. */
class BetrayalControllerTest {
    private final Random random = new Random(3);
    private final Hunt hunt = new Hunt(List.of(new GameConfig.Seat("Aya", PlayerColor.RED),
            new GameConfig.Seat("Nour", PlayerColor.GREEN)), new QuestionDeck(() -> List.of(
            new Question(1, QuestionLevel.EASY, "Testing", "?", List.of("a", "b", "c", "d"), 2)), random), random);
    private final HuntController controller = new HuntController(hunt, new ComputerPlayer(random), () -> { }, () -> { });

    private void toBite() {
        hunt.allowBetrayal();
        hunt.start();
        while (hunt.phase() != HuntPhase.BETRAY) {
            controller.roll();
            if (hunt.phase() == HuntPhase.MOVE) {
                controller.pick(hunt.movable().get(0));
            }
            controller.answer(0);
        }
    }

    @Test
    void aFriendIsPushedOnlyDuringTheQuestion() {
        Piece early = Hunt.pieces(hunt.players().get(1)).get(0);
        controller.betray(early);
        controller.takeBite();
        assertTrue(hunt.isAlive(early));
        toBite();
        Piece own = hunt.threatened();
        controller.betray(own);
        assertEquals(HuntPhase.BETRAY, hunt.phase());
        Piece friend = hunt.betrayable().get(0);
        controller.betray(friend);
        assertFalse(hunt.isAlive(friend));
        assertTrue(hunt.isAlive(own));
    }

    @Test
    void whoDoesNothingIsBitten() {
        toBite();
        Piece own = hunt.threatened();
        controller.takeBite();
        assertFalse(hunt.isAlive(own));
    }
}
