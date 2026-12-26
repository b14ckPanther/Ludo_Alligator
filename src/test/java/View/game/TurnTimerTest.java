package View.game;

import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The turn timer with a clock of its own, so nobody waits for real seconds. */
class TurnTimerTest {
    private long now = 1000;
    private final AtomicInteger ended = new AtomicInteger();
    private boolean effectsWereOn;

    @BeforeEach
    void quiet() {
        System.setProperty("java.awt.headless", "true");
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
    }

    @AfterEach
    void soundBack() {
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    private TurnTimer timer(int seconds) {
        return new TurnTimer(seconds, () -> now, () -> { }, ended::incrementAndGet);
    }

    private void pass(TurnTimer timer, long millis) {
        now += millis;
        timer.tick();
    }

    @Test
    void offMeansNoLimitAndNothingToSee() {
        TurnTimer off = timer(0);
        off.go();
        pass(off, 1_000_000);
        assertFalse(off.isRunning());
        assertFalse(off.isShown());
        assertEquals(0, ended.get());
    }

    @Test
    void itEndsOnceWhenTheTimeIsOver() {
        TurnTimer timer = timer(15);
        timer.go();
        pass(timer, 14_999);
        assertEquals(1, timer.secondsLeft());
        assertEquals(0, ended.get());
        pass(timer, 1);
        assertEquals(1, ended.get());
        pass(timer, 60_000);
        assertEquals(1, ended.get());
        assertFalse(timer.isShown());
    }

    /** Animations and scenes play before go(), so they take nothing from the player's time. */
    @Test
    void itDoesntRunBeforeThePlayerCanAct() {
        TurnTimer timer = timer(15);
        pass(timer, 20_000);
        assertEquals(15, timer.secondsLeft());
        assertFalse(timer.isShown());
        timer.go();
        assertTrue(timer.isShown());
    }

    @Test
    void aPauseKeepsTheTimeThatIsLeft() {
        TurnTimer timer = timer(30);
        timer.go();
        pass(timer, 12_000);
        timer.hold();
        pass(timer, 100_000);
        assertEquals(18, timer.secondsLeft());
        assertTrue(timer.isShown(), "the pause menu doesn't hide it");
        timer.hold();
        timer.go();
        timer.go();
        pass(timer, 3_000);
        assertEquals(15, timer.secondsLeft());
        assertEquals(0, ended.get());
    }

    @Test
    void everyRollAndChoiceGetsTheWholeTime() {
        TurnTimer timer = timer(15);
        timer.go();
        pass(timer, 14_000);
        timer.renew();
        timer.go();
        pass(timer, 14_000);
        assertEquals(1, timer.secondsLeft());
        assertEquals(0, ended.get());
    }
}
