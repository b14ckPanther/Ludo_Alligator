package View.screens;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The gate behind the menu: every man is there, and Home never waits for the pictures. */
class DamascusGateTest {

    @Test
    void everyManIsAPictureWithClearCorners() {
        for (PlayerColor color : PlayerColor.values()) {
            BufferedImage man = DamascusGate.read(color.name().toLowerCase(Locale.ROOT) + ".png");
            assertTrue(man.getHeight() > man.getWidth());
            assertEquals(0, man.getRGB(0, 0) >>> 24);
            assertNotEquals(0, man.getRGB(man.getWidth() / 2, man.getHeight() / 3) >>> 24);
        }
    }

    @Test
    void paintsBeforeAndAfterThePicturesAreThere() {
        DamascusGate gate = new DamascusGate();
        gate.setSize(800, 500);
        BufferedImage screen = new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = screen.createGraphics();
        gate.paint(g);
        int before = screen.getRGB(520, 300);
        DamascusGate.preload();
        gate.start();
        gate.paint(g);
        gate.stop();
        g.dispose();
        assertNotEquals(before, screen.getRGB(520, 300));
    }
}
