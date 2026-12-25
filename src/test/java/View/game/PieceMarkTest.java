package View.game;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pieces can be told apart without their colors. */
class PieceMarkTest {
    private static BufferedImage draw(PlayerColor color, int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = image.createGraphics();
        PieceMark.paint(g, color, size / 2.0, size / 2.0, size / 2.0 - 1);
        g.dispose();
        return image;
    }

    @Test
    void everyColorHasAnotherSignEvenSmallAndInGrey() {
        for (PlayerColor a : PlayerColor.values()) {
            for (PlayerColor b : PlayerColor.values()) {
                if (a.ordinal() < b.ordinal()) {
                    BufferedImage one = draw(a, 20);
                    BufferedImage two = draw(b, 20);
                    int different = 0;
                    for (int i = 0; i < 400; i++) {
                        int x = i % 20;
                        int y = i / 20;
                        if (Math.abs(one.getRaster().getSample(x, y, 0) - two.getRaster().getSample(x, y, 0)) > 80) {
                            different++;
                        }
                    }
                    assertTrue(different >= 12, a + " and " + b + " differ in " + different + " points");
                }
            }
        }
    }

    @Test
    void theSignIsOnThePieceItself() {
        Set<Integer> plates = new HashSet<>();
        for (PlayerColor color : PlayerColor.values()) {
            BufferedImage piece = DamascusArt.piece(color);
            // on the light plate, beside the sign
            plates.add(piece.getRGB(piece.getWidth() * 225 / 449, piece.getHeight() * 252 / 449));
        }
        assertEquals(1, plates.size(), "every piece has the same light plate");
    }
}
