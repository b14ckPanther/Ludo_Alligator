package View.game;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The guardians don't come one right after the other. */
class GuardianWatchTest {
    private final GuardianWatch watch = new GuardianWatch();

    private void turns(int count) {
        for (int i = 0; i < count; i++) {
            watch.turnStarted();
        }
    }

    @Test
    void aSixRightAfterAnotherGuardianIsLeftForLater() {
        assertTrue(watch.comesForSix(PlayerColor.RED));
        watch.sceneShown();
        turns(GuardianWatch.WAIT - 1);
        assertFalse(watch.comesForSix(PlayerColor.BLUE));
        turns(1);
        assertTrue(watch.comesForSix(PlayerColor.BLUE), "Blue didn't lose its guardian");
    }

    @Test
    void everyGuardianComesOnceInAGame() {
        for (PlayerColor color : PlayerColor.values()) {
            assertTrue(watch.comesForSix(color));
        }
        for (int six = 0; six < 20; six++) {
            turns(GuardianWatch.WAIT);
            for (PlayerColor color : PlayerColor.values()) {
                assertFalse(watch.comesForSix(color));
            }
        }
    }

    @Test
    void inTheShowNobodyComes() {
        watch.silence();
        turns(10);
        assertFalse(watch.comesForSix(PlayerColor.YELLOW));
    }
}
