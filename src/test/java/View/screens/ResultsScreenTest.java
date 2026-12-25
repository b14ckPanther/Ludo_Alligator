package View.screens;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    /** Counts the pixels that differ between two pictures, in the columns from x to x + w. */
    private static int changed(BufferedImage a, BufferedImage b, int x, int w) {
        int count = 0;
        for (int i = x; i < x + w; i++) {
            for (int y = 0; y < a.getHeight(); y++) {
                if (a.getRGB(i, y) != b.getRGB(i, y)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static BufferedImage pictureOf(List<ResultsScreen.Place> places) {
        ResultsScreen screen = new ResultsScreen(places, 95, () -> { }, () -> { });
        screen.setSize(1200, 800);
        layOut(screen);
        BufferedImage image = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        screen.paint(g);
        g.dispose();
        return image;
    }

    @Test
    void everyPlaceShowsItsPlayerAndTheTimeIsUnderIt() {
        BufferedImage all = pictureOf(ALL);
        assertEquals(0, changed(all, pictureOf(ALL), 0, 1200), "the same players give the same picture");
        for (int i = 0; i < ALL.size(); i++) {
            List<ResultsScreen.Place> other = new ArrayList<>(ALL);
            ResultsScreen.Place p = ALL.get(i);
            other.set(i, new ResultsScreen.Place(p.rank(), "Wxyz", p.color(), p.computer()));
            assertTrue(changed(all, pictureOf(other), 0, 1200) > 40, "the name of place " + p.rank() + " is not shown");
        }
        ResultsScreen screen = new ResultsScreen(ALL, 95, () -> { }, () -> { });
        assertEquals(1, Find.named(screen, "Game time 01:35").size());
    }
}
