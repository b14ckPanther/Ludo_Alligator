package View.screens;

import Model.GameConfig;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** From Home to a new game, also with a wrong name on the way (P-SET-1, P-SET-4). */
class NewGameTest {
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

    @Test
    void playOnHomeOpensTheSetupAndStartStartsTheGame() throws Exception {
        AtomicInteger setup = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        List<GameConfig> started = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            HomeScreen home = new HomeScreen(setup::incrementAndGet, other::incrementAndGet, other::incrementAndGet,
                    other::incrementAndGet, other::incrementAndGet);
            Find.press(home, "Play");
            Find.press(new SetupScreen(null, started::add, () -> { }), "Start game");
        });
        long end = System.currentTimeMillis() + 5000;
        while (setup.get() == 0 && System.currentTimeMillis() < end) {
            Thread.sleep(20); // the gate opens first
        }
        assertEquals(1, setup.get());
        assertEquals(0, other.get());
        assertEquals(1, started.size());
        assertTrue(started.get(0).seats().size() >= GameConfig.MIN_PLAYERS);
    }

    @Test
    void aWrongNameIsMarkedAndTheGameDoesNotStart() throws Exception {
        List<GameConfig> started = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            SetupScreen screen = new SetupScreen(null, started::add, () -> { });
            SetupSeat first = screen.seats().get(0);
            SetupSeat second = screen.seats().get(1);
            first.name.setText("Aya");
            second.name.setText("  ");
            Find.press(screen, "Start game");
            assertEquals(List.of(), started, "no game with an empty name");
            assertTrue(second.flagged, "the seat with the mistake is marked");
            assertFalse(first.flagged, "and only that one");

            second.name.setText("Aya");
            Find.press(screen, "Start game");
            assertEquals(List.of(), started, "no game with the same name twice");

            second.name.setText("Nour");
            Find.press(screen, "Start game");
            assertEquals(1, started.size(), "the mistake is fixed");
            assertFalse(second.flagged);
        });
    }
}
