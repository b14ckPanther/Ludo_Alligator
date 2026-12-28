package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import Model.Power;
import Model.PowerUse;
import View.ui.PowerArt;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a power shows on the screen. */
class PowerScreenTest {
    private static Game game(boolean powers) {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).powers(powers).seat("Aya", PlayerColor.RED)
                .seat("Lama", PlayerColor.GREEN).build();
        return new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
    }

    @Test
    void onlyAGameWithPowersHasTheLayer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BoardLight light = new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor color) { }
            };
            GameScreen.Actions nothing = (GameScreen.Actions) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[]{GameScreen.Actions.class}, (p, m, a) -> null);
            assertNull(new GameScreen(game(false), light, nothing).boardView().layer());
            assertTrue(new GameScreen(game(true), light, nothing).boardView().layer() instanceof PowerLayer);
        });
    }

    @Test
    void theButtonIsSeenOnlyWithAPower() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<PowerUse> pressed = new ArrayList<>();
            PowerButton button = new PowerButton(() -> pressed.add(null));
            assertFalse(button.isVisible());
            button.show(Power.SHIELD, true);
            button.setSize(PowerButton.SIZE, PowerButton.SIZE);
            assertTrue(button.isVisible() && button.isReady());
            assertEquals("Shield", button.getAccessibleContext().getAccessibleName());
            BufferedImage bright = new BufferedImage(PowerButton.SIZE, PowerButton.SIZE, BufferedImage.TYPE_INT_ARGB);
            button.paint(bright.createGraphics());
            button.show(Power.SHIELD, false);
            BufferedImage dark = new BufferedImage(PowerButton.SIZE, PowerButton.SIZE, BufferedImage.TYPE_INT_ARGB);
            button.paint(dark.createGraphics());
            assertTrue(bright.getRGB(39, 36) != dark.getRGB(39, 36));
            button.show(null, false);
            assertFalse(button.isVisible());
        });
    }

    @Test
    void theGuardianStaysLongerWithAGift() {
        int before = -1;
        for (int i = 0; i < Guardian.LONG_PICTURES; i++) {
            int now = Guardian.pictureWithStay(i);
            assertTrue(now >= 0 && now < Guardian.PICTURES);
            assertTrue(before < 0 || Math.abs(now - before) <= 1, "it never jumps: " + before + " to " + now);
            before = now;
        }
        assertEquals(0, Guardian.pictureWithStay(0));
        assertEquals(Guardian.PICTURES - 1, before);
    }

    @Test
    void everyPowerHasItsPictures() {
        for (Power power : Power.values()) {
            assertTrue(PowerArt.guardian(power).getColorModel().hasAlpha());
        }
    }
}
