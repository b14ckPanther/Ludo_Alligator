package View.screens;

import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The switches for the powers and for Blitz. */
class SetupSwitchTest {
    @Test
    void thePowersAreOffUntilSomebodyTurnsThemOn() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Boolean> started = new ArrayList<>();
            SetupScreen screen = new SetupScreen(null, config -> started.add(config.powers()), () -> { });
            assertFalse(screen.withPowers());
            screen.tryStart();
            GameConfig last = GameConfig.builder().difficulty(Difficulty.EASY).powers(true).seat("A", PlayerColor.RED)
                    .seat("B", PlayerColor.BLUE).build();
            SetupScreen again = new SetupScreen(last, config -> started.add(config.powers()), () -> { });
            assertTrue(again.withPowers(), "kept from the last game");
            again.tryStart();
            assertEquals(List.of(false, true), started);
        });
    }

    @Test
    void blitzIsOffUntilSomebodyTurnsItOn() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<GameConfig> started = new ArrayList<>();
            SetupScreen screen = new SetupScreen(null, started::add, () -> { });
            screen.tryStart();
            assertFalse(started.get(0).blitz());
            screen.blitz().turn();
            screen.tryStart();
            assertTrue(started.get(1).blitz());
            assertFalse(started.get(1).powers());
            assertTrue(new SetupScreen(started.get(1), started::add, () -> { }).blitz().isOn(), "kept from the last game");
        });
    }

    @Test
    void teamsBringFourPlayers() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameConfig two = GameConfig.builder().difficulty(Difficulty.EASY).seat("A", PlayerColor.RED)
                    .seat("B", PlayerColor.BLUE).build();
            List<GameConfig> started = new ArrayList<>();
            SetupScreen screen = new SetupScreen(two, started::add, () -> { });
            screen.tryStart();
            assertFalse(started.get(0).teams());
            assertNull(screen.partnerOf(screen.seats().get(0)));
            screen.teams().turn();
            assertEquals(4, screen.playerCount());
            SetupSeat first = screen.seats().get(0);
            assertEquals(PlayerColor.YELLOW, screen.partnerOf(first).color);
            assertSame(first, screen.partnerOf(screen.partnerOf(first)));
            screen.tryStart();
            assertTrue(started.get(1).teams());
            assertTrue(new SetupScreen(started.get(1), started::add, () -> { }).teams().isOn(), "kept from the last game");
        });
    }

    @Test
    void fewerPlayersEndTheTeams() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<GameConfig> started = new ArrayList<>();
            SetupScreen screen = new SetupScreen(null, started::add, () -> { });
            screen.teams().turn();
            screen.setPlayerCount(3);
            assertFalse(screen.teams().isOn());
            screen.setPlayerCount(4);
            assertFalse(screen.teams().isOn(), "only a click turns it on again");
            screen.tryStart();
            assertFalse(started.get(0).teams());
        });
    }

    @Test
    void itSaysWhetherItIsOn() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> changes = new ArrayList<>();
            SetupSwitch powers = new SetupSwitch("Powers", "What it does", false, () -> changes.add("changed"));
            assertEquals("Powers: Off", powers.getAccessibleContext().getAccessibleName());
            powers.turn();
            assertTrue(powers.isOn());
            assertEquals("Powers: On", powers.getAccessibleContext().getAccessibleName());
            assertEquals(1, changes.size());
        });
    }
}
