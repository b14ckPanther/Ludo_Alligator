package View.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The look of iteration 3 is there only for what is painted inside of it. */
class OldLookTest {
    @Test
    void theOldColorsAreThereOnlyInside() {
        int today = Theme.INK_2.getRGB();
        OldLook.paint(() -> {
            assertTrue(OldLook.on());
            assertEquals(0xFF0B2228, Theme.INK_2.getRGB());
            assertEquals(0xFFFFC94A, Theme.GOLD.getRGB());
            assertTrue(DamascusCard.plate(0, 0, 100, 50, 10) instanceof RoundRectangle2D);
        });
        assertFalse(OldLook.on());
        assertEquals(today, Theme.INK_2.getRGB());
        assertFalse(DamascusCard.plate(0, 0, 100, 50, 10) instanceof RoundRectangle2D);
    }

    @Test
    void anotherThreadKeepsTheColorsOfToday() throws Exception {
        int today = Theme.INK_2.getRGB();
        AtomicInteger seen = new AtomicInteger();
        Thread other = new Thread(() -> seen.set(Theme.INK_2.getRGB()));
        OldLook.paint(() -> {
            other.start();
            try {
                other.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        assertEquals(today, seen.get());
    }

    @Test
    void itEndsAlsoWhenPaintingFails() {
        assertThrows(IllegalStateException.class, () -> OldLook.paint(() -> {
            throw new IllegalStateException();
        }));
        assertFalse(OldLook.on());
    }

    @Test
    void aKeptPictureIsDrawnAgainForTheOtherLook() {
        StillFrame still = new StillFrame();
        AtomicInteger drawn = new AtomicInteger();
        Graphics2D g = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB).createGraphics();
        still.paint(g, 10, 10, p -> drawn.incrementAndGet());
        OldLook.paint(() -> still.paint(g, 10, 10, p -> drawn.incrementAndGet()));
        OldLook.paint(() -> still.paint(g, 10, 10, p -> drawn.incrementAndGet()));
        assertEquals(2, drawn.get());
        still.paint(g, 10, 10, p -> drawn.incrementAndGet());
        assertEquals(3, drawn.get());
        g.dispose();
    }

    @Test
    void titlesGetTheirFontAndGiveItBack() {
        JLabel title = Text.label("Game paused", Theme.display(900, 26f), Color.WHITE);
        JLabel text = Text.label("The clock is stopped", Theme.ui(500, 14f), Color.WHITE);
        JPanel inside = new JPanel();
        JPanel all = new JPanel();
        inside.add(title);
        all.add(inside);
        all.add(text);
        Font today = title.getFont();
        Font small = text.getFont();
        OldLook.fonts(all, true);
        assertNotEquals(today.getName(), title.getFont().getName());
        assertEquals(26f, title.getFont().getSize2D(), 0.1f);
        assertSame(small, text.getFont());
        OldLook.fonts(all, true);
        OldLook.fonts(all, false);
        assertSame(today, title.getFont());
    }

    @Test
    void theAnimationsStandStillWhileTheyAreHeld() throws Exception {
        AtomicInteger done = new AtomicInteger();
        try {
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                Anim.delay(60, done::incrementAndGet);
                Anim.hold(true);
                Anim.hold(true);
            });
            Thread.sleep(250);
            assertEquals(0, done.get());
        } finally {
            javax.swing.SwingUtilities.invokeAndWait(() -> Anim.hold(false));
        }
        long end = System.currentTimeMillis() + 10_000;
        while (done.get() == 0 && System.currentTimeMillis() < end) {
            Thread.sleep(10);
        }
        assertEquals(1, done.get());
    }
}
