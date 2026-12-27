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
    void everyColorHasEachOfThemOnce() {
        for (PlayerColor color : PlayerColor.values()) {
            assertTrue(watch.comesForSix(color));
            assertFalse(watch.comesForSix(color));
            assertTrue(watch.comesForSafe(color));
            assertFalse(watch.comesForSafe(color));
        }
    }

    @Test
    void theSafeSquareWaitsToo() {
        watch.sceneShown();
        assertFalse(watch.comesForSafe(PlayerColor.GREEN));
        turns(GuardianWatch.WAIT);
        assertTrue(watch.comesForSafe(PlayerColor.GREEN));
    }

    @Test
    void inTheShowNobodyComes() {
        watch.silence();
        turns(10);
        assertFalse(watch.comesForSix(PlayerColor.YELLOW));
        assertFalse(watch.comesForSafe(PlayerColor.YELLOW));
    }
}
