package View.screens;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The podium is painted for every number of players and also in a small window. */
class ResultsScreenTest {
    private static final List<ResultsScreen.Place> ALL = List.of(
            new ResultsScreen.Place(1, "Sleeman", PlayerColor.BLUE),
            new ResultsScreen.Place(2, "Aya", PlayerColor.RED),
            new ResultsScreen.Place(3, "A very long name of a player", PlayerColor.YELLOW, true),
            new ResultsScreen.Place(4, "Lama", PlayerColor.GREEN));

    private static void layOut(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container inner) {
                layOut(inner);
            }
        }
    }

    private static BufferedImage picture(int players, int w, int h) {
        ResultsScreen screen = new ResultsScreen(ALL.subList(0, players), 95, () -> { }, () -> { });
        screen.setSize(w, h);
        layOut(screen);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        screen.ahead(g);
        screen.paint(g);
        g.dispose();
        return image;
    }

    @Test
    void theWinnerStandsInTheBrightestLight() {
        for (int players = 2; players <= 4; players++) {
            BufferedImage image = picture(players, 1200, 800);
            // the gold letters of his name are at the top
            int gold = 0;
            for (int x = 300; x < 900; x++) {
                for (int y = 60; y < 130; y++) {
                    int rgb = image.getRGB(x, y);
                    if ((rgb >> 16 & 255) > 200 && (rgb & 255) < 210) {
                        gold++;
                    }
                }
            }
            assertTrue(gold > 400, players + " players: " + gold);
        }
    }

    @Test
    void aSmallWindowIsPaintedToo() {
        picture(4, 640, 420);
    }
}
