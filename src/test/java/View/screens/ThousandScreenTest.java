package View.screens;

import Model.PlayerColor;
import Model.ThousandGames;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThousandScreenTest {
    @Test
    void itStaysCloseThenGoesBackAndStopsThere() {
        assertEquals(0, ThousandScreen.back(0));
        assertEquals(0, ThousandScreen.back(ThousandScreen.STAYS));
        double half = ThousandScreen.back(ThousandScreen.STAYS + ThousandScreen.GOES_BACK / 2);
        assertEquals(0.5, half, 0.001);
        assertEquals(1, ThousandScreen.back(ThousandScreen.STAYS + ThousandScreen.GOES_BACK));
        assertEquals(1, ThousandScreen.back(1000));
    }

    @Test
    void theGamesGetQuickerAndNoStepIsLost() {
        double first = ThousandScreen.stepsBetween(0, 1);
        double later = ThousandScreen.stepsBetween(15, 16);
        assertTrue(first > 5 && later > 5 * first, first + " and " + later);
        assertEquals(ThousandScreen.stepsBetween(0, 20),
                ThousandScreen.stepsBetween(0, 6.9) + ThousandScreen.stepsBetween(6.9, 20), 0.001);
    }

    @Test
    void aWonGameShowsTheColorOfItsWinner() {
        ThousandGames games = new ThousandGames(1, 3);
        BufferedImage played = picture(games);
        games.finish();
        BufferedImage won = picture(games);
        assertNotEquals(played.getRGB(3, 80), won.getRGB(3, 80));
        PlayerColor winner = games.winner(0);
        Color edge = new Color(won.getRGB(3, 80));
        Color strong = View.ui.Theme.player(winner);
        assertTrue(Math.abs(edge.getRed() - strong.getRed()) < 45 && Math.abs(edge.getBlue() - strong.getBlue()) < 45);
    }

    private static BufferedImage picture(ThousandGames games) {
        BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        new ThousandBoards().paint(g, games, 0, 0, 100, 100, 100);
        g.dispose();
        return img;
    }
}
