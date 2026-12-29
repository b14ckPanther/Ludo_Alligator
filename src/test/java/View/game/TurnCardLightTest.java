package View.game;

import Model.Player;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The card of the turn lights up, and the pieces that stand are kept. */
class TurnCardLightTest {
    @Test
    void theSecondCoatGivesTheColorOfOneStrongCoat() throws Exception {
        TurnCard card = new TurnCard(() -> new Player("Aya", PlayerColor.RED));
        card.setSize(360, 96);
        Field flash = TurnCard.class.getDeclaredField("flash");
        flash.setAccessible(true);
        double before = redAt(card);
        flash.set(card, 0.5);
        double half = redAt(card);
        flash.set(card, 1.0);
        double full = redAt(card);
        assertTrue(full > half && half > before, "the card lights up");
        assertEquals((before + full) / 2, half, 3, "evenly");
    }

    private static double redAt(TurnCard card) {
        BufferedImage screen = new BufferedImage(360, 96, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = screen.createGraphics();
        card.paintComponent(g);
        g.dispose();
        return new Color(screen.getRGB(180, 12)).getRed();
    }

    @Test
    void awayFromTheScreenAPieceIsAlwaysDrawn() {
        int[] drawn = {0};
        StandingPieces standing = new StandingPieces();
        Graphics2D g = new BufferedImage(50, 50, BufferedImage.TYPE_INT_RGB).createGraphics();
        for (int i = 0; i < 3; i++) {
            standing.paint(g, "piece", "here", new Rectangle2D.Double(0, 0, 20, 20), p -> drawn[0]++);
        }
        g.dispose();
        assertEquals(3, drawn[0]);
    }
}
