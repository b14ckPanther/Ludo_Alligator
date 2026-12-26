package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Place;
import Model.PlayerColor;
import Model.TurnPhase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The short "Previously..." of a game that is continued. */
class RecapCardTest {
    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    private static Game game() {
        Random random = new Random(1);
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).build(), BoardFactory.create(Difficulty.EASY, random), random);
        game.start();
        return game;
    }

    @Test
    void itTellsTheLastThreeThings() {
        assertEquals(List.of("b", "c", "d"), RecapCard.lastLines(List.of("a", "b", "c", "d")));
        assertEquals(List.of("a"), RecapCard.lastLines(List.of("a")));
    }

    @Test
    void itCountsThePiecesThatAreHome() {
        Game game = game();
        Place.piece(game.players().get(0).pieces().get(2), game.board().finishIndex());
        assertEquals("Pieces home: Aya 1, Nour 0", RecapCard.home(game));
    }

    /** The game waits for the card, and goes on exactly once however it is closed. */
    @Test
    void theGameGoesOnOnceWhenItCloses() throws Exception {
        AtomicInteger wentOn = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> {
            Game game = game();
            while (game.phase() == TurnPhase.ROLL && game.recentLog().isEmpty()) {
                game.roll();
            }
            RecapCard card = new RecapCard();
            card.setSize(1280, 800);
            card.open(game, wentOn::incrementAndGet);
            card.paint(new BufferedImage(1280, 800, BufferedImage.TYPE_INT_ARGB).createGraphics());
            assertTrue(card.isOpen());
            assertEquals(0, wentOn.get());
            card.close();
            card.close();
            assertFalse(card.isOpen());
            card.open(game, wentOn::incrementAndGet);
            card.drop();
        });
        assertEquals(1, wentOn.get());
    }
}
