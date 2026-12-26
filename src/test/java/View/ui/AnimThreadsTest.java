package View.ui;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnimThreadsTest {
    /** An animation may begin on one thread while others begin or end on another. */
    @Test
    void animationsCanBeginOnTwoThreadsAtOnce() throws InterruptedException {
        AtomicReference<Throwable> problem = new AtomicReference<>();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch over = new CountDownLatch(2);
        for (int n = 0; n < 2; n++) {
            Thread thread = new Thread(() -> {
                ready.countDown();
                try {
                    ready.await();
                    for (int i = 0; i < 400; i++) {
                        Anim.delay(1, null).cancel();
                    }
                } catch (Throwable t) {
                    problem.set(t);
                } finally {
                    over.countDown();
                }
            });
            thread.start();
        }
        assertTrue(over.await(20, TimeUnit.SECONDS));
        assertNull(problem.get());
    }
}
