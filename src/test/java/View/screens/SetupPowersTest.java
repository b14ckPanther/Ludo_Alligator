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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The switch for the powers. */
class SetupPowersTest {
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
    void itSaysWhetherItIsOn() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> changes = new ArrayList<>();
            SetupPowers powers = new SetupPowers(false, () -> changes.add("changed"));
            assertEquals("Powers: Off", powers.getAccessibleContext().getAccessibleName());
            powers.turn();
            assertTrue(powers.isOn());
            assertEquals("Powers: On", powers.getAccessibleContext().getAccessibleName());
            assertEquals(1, changes.size());
        });
    }
}
