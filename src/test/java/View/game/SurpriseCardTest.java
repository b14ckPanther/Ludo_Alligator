package View.game;

import Model.Player;
import Model.PlayerColor;
import Model.Surprise;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The surprise card never keeps the game waiting. */
class SurpriseCardTest {

    @Test
    void aComputerThatClosesTooEarlyStillGoesOn() throws Exception {
        CountDownLatch after = new CountDownLatch(1);
        SurpriseCard card = new SurpriseCard();
        SwingUtilities.invokeAndWait(() -> {
            card.open(new Player("Computer", PlayerColor.RED, true), Surprise.BACK_THREE, 0.1, after::countDown);
            card.closeByItself();
            assertTrue(card.isOpen());
        });
        assertTrue(after.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> assertFalse(card.isOpen()));
    }
}
