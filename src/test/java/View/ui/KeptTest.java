package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pictures are kept as long as they are needed, and not longer. */
class KeptTest {

    private static BufferedImage get(String name) {
        return Kept.get(name, () -> new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB));
    }

    @Test
    void onlyThePicturesOfThatScreenGo() {
        BufferedImage seat = get("test-seat/red");
        BufferedImage face = get("test-face/red");
        assertSame(seat, get("test-seat/red"));
        Kept.letGo("test-seat/");
        assertNotSame(seat, get("test-seat/red"));
        assertSame(face, get("test-face/red"));
    }

    @Test
    void askingTwiceCleansUpOnce() throws Exception {
        ScheduledFuture<?> first = Memory.tidy(60_000);
        ScheduledFuture<?> second = Memory.tidy(1);
        assertTrue(first.isCancelled());
        second.get(20, TimeUnit.SECONDS);
        assertFalse(second.isCancelled());
    }
}
