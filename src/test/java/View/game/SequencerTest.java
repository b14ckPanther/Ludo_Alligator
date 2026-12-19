package View.game;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The sequencer plays the game's animations one after the other, in the order they came. */
class SequencerTest {

    @Test
    void stepsRunInOrder() {
        Sequencer sequencer = new Sequencer();
        List<Integer> order = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            int n = i;
            sequencer.add(done -> {
                order.add(n);
                done.run();
            });
        }
        assertEquals(List.of(1, 2, 3), order);
        assertTrue(sequencer.isIdle());
    }

    @Test
    void nextStepWaitsUntilTheFirstIsDone() {
        Sequencer sequencer = new Sequencer();
        List<String> order = new ArrayList<>();
        Runnable[] finishFirst = new Runnable[1];
        sequencer.add(done -> {
            order.add("first");
            finishFirst[0] = done;
        });
        sequencer.add(done -> {
            order.add("second");
            done.run();
        });
        assertEquals(List.of("first"), order);
        assertFalse(sequencer.isIdle());
        finishFirst[0].run();
        assertEquals(List.of("first", "second"), order);
        assertTrue(sequencer.isIdle());
    }

    @Test
    void doneCalledTwiceStartsTheNextStepOnlyOnce() {
        Sequencer sequencer = new Sequencer();
        int[] runs = {0};
        Runnable[] finish = new Runnable[1];
        sequencer.add(done -> finish[0] = done);
        sequencer.add(done -> {
            runs[0]++;
            done.run();
        });
        finish[0].run();
        finish[0].run();
        assertEquals(1, runs[0]);
    }

    @Test
    void whenIdleRunsRightAwayIfNothingIsPlaying() {
        Sequencer sequencer = new Sequencer();
        boolean[] ran = {false};
        sequencer.whenIdle(() -> ran[0] = true);
        assertTrue(ran[0]);
    }

    @Test
    void whenIdleWaitsForTheLastStep() {
        Sequencer sequencer = new Sequencer();
        boolean[] ran = {false};
        Runnable[] finish = new Runnable[1];
        sequencer.add(done -> finish[0] = done);
        sequencer.whenIdle(() -> ran[0] = true);
        assertFalse(ran[0]);
        finish[0].run();
        assertTrue(ran[0]);
    }

    @Test
    void clearDropsWaitingSteps() {
        Sequencer sequencer = new Sequencer();
        boolean[] ran = {false};
        sequencer.add(done -> { }); // never finishes, like a screen that was left
        sequencer.add(done -> ran[0] = true);
        sequencer.clear();
        assertTrue(sequencer.isIdle());
        assertFalse(ran[0]);
    }
}
