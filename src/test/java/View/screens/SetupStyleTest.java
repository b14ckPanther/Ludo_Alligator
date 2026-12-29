package View.screens;

import Model.BotStyle;
import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The character of a computer on the setup screen. */
class SetupStyleTest {
    private final GameConfig before = GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
            .seat("Computer", PlayerColor.GREEN, true, BotStyle.RUNNER).build();

    @Test
    void onlyAComputerHasOne() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<GameConfig> started = new ArrayList<>();
            SetupScreen screen = new SetupScreen(before, started::add, () -> { });
            SetupSeat person = screen.seats().get(0);
            SetupSeat computer = screen.seats().get(1);
            assertFalse(person.style.isVisible());
            assertTrue(computer.style.isVisible());
            assertEquals(BotStyle.RUNNER, computer.style.value(), "kept from the last game");
            computer.style.step(1);
            person.who.setValue(true);
            assertTrue(person.style.isVisible());
            screen.tryStart();
            assertEquals(List.of(BotStyle.NORMAL, BotStyle.CLEVER),
                    started.get(0).seats().stream().map(GameConfig.Seat::style).toList());
            person.who.setValue(false);
            assertFalse(person.style.isVisible());
        });
    }

    @Test
    void theHuntHasNoCharacters() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameConfig team = GameConfig.builder().team().difficulty(Difficulty.EASY).seat("C", PlayerColor.RED, true).build();
            SetupScreen screen = SetupScreen.forHunt(team, null, (config, alligator) -> { }, () -> { });
            assertFalse(screen.seats().get(0).style.isVisible());
        });
    }

    @Test
    void itSaysItsNameAndLooksDifferent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SetupStyle style = new SetupStyle(2, BotStyle.NORMAL);
            style.setSize(230, SetupStyle.HIGH);
            List<Integer> looks = new ArrayList<>();
            for (int i = 0; i < BotStyle.values().length; i++) {
                assertTrue(style.getAccessibleContext().getAccessibleName().endsWith(style.value().displayName()));
                BufferedImage image = new BufferedImage(230, SetupStyle.HIGH, BufferedImage.TYPE_INT_ARGB);
                style.paint(image.createGraphics());
                looks.add(java.util.Arrays.hashCode(image.getRGB(0, 0, 230, SetupStyle.HIGH, null, 0, 230)));
                style.step(1);
            }
            assertEquals(looks.size(), looks.stream().distinct().count());
            assertEquals(BotStyle.NORMAL, style.value());
        });
    }

    @Test
    void aNameTakesOnlyLettersAndStopsAtSixteen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<GameConfig> started = new ArrayList<>();
            SetupScreen screen = new SetupScreen(before, started::add, () -> { });
            javax.swing.JTextField name = screen.seats().get(0).name;
            name.setText("");
            name.replaceSelection("Nour;;''123");
            assertEquals("Nour'", name.getText());
            assertEquals(true, name.getClientProperty("field.error"), "the field says that something was left out");
            screen.tryStart();
            assertTrue(started.isEmpty(), "a sign at the end is no name");
            name.setText("Abdalrahman Alkhatib");
            assertEquals(16, name.getText().length());
            screen.tryStart();
            assertEquals(1, started.size());
            assertEquals("Abdalrahman Alkh", started.get(0).seats().get(0).name());
        });
    }
}
