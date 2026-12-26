package View.screens;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import Model.SavedGame;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Continue on Home can be pressed only when there is a game to go on with. */
class HomeSavedGameTest {
    private static boolean effectsWereOn;

    @BeforeAll
    static void quiet() {
        System.setProperty("java.awt.headless", "true");
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
    }

    @AfterAll
    static void soundBack() {
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    private static SavedGame saved() {
        Random random = new Random(1);
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).build(), BoardFactory.create(Difficulty.EASY, random), random);
        game.start();
        return game.snapshot();
    }

    @Test
    void continueAndPlayBothWork() throws Exception {
        AtomicInteger played = new AtomicInteger();
        AtomicInteger continued = new AtomicInteger();
        Runnable nothing = () -> { };
        SwingUtilities.invokeAndWait(() -> {
            HomeScreen plain = new HomeScreen(nothing, nothing, nothing, nothing, nothing);
            assertFalse(Find.named(plain, "Continue").get(0).isEnabled(), "shown, but there is nothing to go on with");
            HomeScreen home = new HomeScreen(played::incrementAndGet, nothing, nothing, nothing, nothing);
            home.offerSaved(saved(), continued::incrementAndGet);
            assertTrue(Find.named(home, "Continue").get(0).isEnabled());
            assertTrue(Find.buttons(home).containsAll(java.util.List.of("Continue", "Play")));
            Find.press(home, "Continue");
        });
        long end = System.currentTimeMillis() + 5000;
        while (continued.get() == 0 && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertEquals(1, continued.get());
        assertEquals(0, played.get());
    }

    @Test
    void theTextSaysWhichGameItIs() {
        assertEquals("Your Easy game is waiting. It's Aya's turn, after 00:00 of play. "
                + "A new game takes the place of this one.", HomeScreen.about(saved()));
    }
}
