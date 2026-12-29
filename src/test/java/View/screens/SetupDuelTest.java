package View.screens;

import Model.Alligator;
import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import View.ui.GameButton;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The button "The alligator" on the setup screen of The Hunt. */
class SetupDuelTest {
    private final List<Alligator> started = new ArrayList<>();
    private final GameConfig team = GameConfig.builder().team().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
            .seat("Nour", PlayerColor.GREEN).build();

    private static void collect(Container c, List<Component> all) {
        for (Component child : c.getComponents()) {
            all.add(child);
            if (child instanceof Container inner) {
                collect(inner, all);
            }
        }
    }

    private static List<GameButton> buttons(SetupScreen screen, String text) {
        List<Component> all = new ArrayList<>();
        collect(screen, all);
        return all.stream().filter(c -> c instanceof GameButton b && text.equals(b.getText())).map(c -> (GameButton) c).toList();
    }

    private static SetupDuel duel(SetupScreen screen) {
        List<Component> all = new ArrayList<>();
        collect(screen, all);
        return (SetupDuel) all.stream().filter(SetupDuel.class::isInstance).findFirst().orElseThrow();
    }

    @Test
    void theButtonShowsTheTeamInFrontOfItAndBack() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SetupScreen screen = SetupScreen.forHunt(team, null, (config, alligator) -> started.add(alligator), () -> { });
            screen.setSize(1280, 800);
            GameButton button = buttons(screen, "The alligator").get(0);
            screen.tryStart();
            assertNull(started.get(0), "nobody is the alligator before the click");
            button.press();
            assertTrue(duel(screen).isVisible());
            duel(screen).name.setText("Sleeman");
            screen.tryStart();
            assertEquals(new Alligator("Sleeman", false), started.get(1));
            button.press();
            assertFalse(duel(screen).isVisible());
            screen.tryStart();
            assertNull(started.get(2));
        });
    }

    @Test
    void theLastAlligatorIsRemembered() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SetupScreen screen = SetupScreen.forHunt(team, new Alligator("Lama", true), (config, alligator) -> started.add(alligator),
                    () -> { });
            assertTrue(duel(screen).isVisible());
            screen.tryStart();
            assertEquals(new Alligator("Lama", true), started.get(0));
            assertEquals("The computer is the alligator", duel(screen).line());
            duel(screen).who.choose(false);
            assertEquals("One of you is the alligator", duel(screen).line());
        });
    }

    @Test
    void aNormalGameHasNoSuchButton() throws Exception {
        SwingUtilities.invokeAndWait(() ->
                assertTrue(buttons(new SetupScreen(null, config -> { }, () -> { }), "The alligator").isEmpty()));
    }

    @Test
    void theAlligatorCantHaveNoNameOrTheNameOfAPlayer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SetupScreen screen = SetupScreen.forHunt(team, null, (config, alligator) -> started.add(alligator), () -> { });
            screen.setSize(1280, 800);
            buttons(screen, "The alligator").get(0).press();
            for (String wrong : List.of("", "  ", "aya", "mslhndjhn")) {
                duel(screen).name.setText(wrong);
                screen.tryStart();
                assertTrue(started.isEmpty(), wrong);
                assertEquals(true, duel(screen).name.getClientProperty("field.error"), wrong);
            }
            duel(screen).name.setText("Sleeman");
            assertEquals(false, duel(screen).name.getClientProperty("field.error"), "typed again, so not red any more");
            screen.tryStart();
            assertEquals(1, started.size());
            assertEquals(false, duel(screen).name.getClientProperty("field.error"));
        });
    }
}
