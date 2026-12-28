package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Piece;
import Model.PlayerColor;
import Model.PowerUse;
import Model.SavedGame;
import Model.TurnPhase;
import View.GamePicture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Saving the running game as a picture from the pause menu. */
class PictureGameTest {
    @TempDir
    Path folder;

    @BeforeAll
    static void quiet() {
        System.setProperty("java.awt.headless", "true");
    }

    private static Game game() {
        Random random = new Random(1);
        return new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).build(), BoardFactory.create(Difficulty.EASY, random), random);
    }

    private static GameScreen screenOf(Game game) {
        GameScreen screen = new GameScreen(game, new BoardLight() {
            @Override
            public void focusBackdrop(PlayerColor color) { }

            @Override
            public void updateBackdrop() { }
        }, new GameScreen.Actions() {
            @Override
            public void roll() { }

            @Override
            public void rollForStart() { }

            @Override
            public void pick(Piece piece) { }

            @Override
            public void answer(int chosen) { }

            @Override
            public void pause() { }

            @Override
            public void resume() { }

            @Override
            public void quit() { }

            @Override
            public void usePower(PowerUse use) { }
        });
        screen.setSize(1400, 900);
        layout(screen);
        return screen;
    }

    private static void layout(java.awt.Container parent) {
        parent.doLayout();
        for (java.awt.Component c : parent.getComponents()) {
            if (c instanceof java.awt.Container inner) {
                layout(inner);
            }
        }
    }

    @Test
    void theSavedPictureHoldsTheRunningGame() throws Exception {
        Game game = game();
        File file = folder.resolve("our game").toFile();
        GameScreen[] made = new GameScreen[1];
        SwingUtilities.invokeAndWait(() -> {
            made[0] = screenOf(game);
            game.start();
            made[0].savePicture(file, new BufferedImage(1520, 1250, BufferedImage.TYPE_INT_RGB));
        });
        File written = new File(file.getPath() + ".png");
        for (int i = 0; i < 400; i++) {
            Thread.sleep(25);
            boolean[] ready = new boolean[1];
            SwingUtilities.invokeAndWait(() -> ready[0] = made[0].pauseMenu().pictureButton().isEnabled());
            if (ready[0]) {
                break;
            }
        }
        BufferedImage picture = GamePicture.read(written);
        SavedGame inside = GamePicture.gameIn(picture).orElseThrow();
        assertEquals("Aya", inside.seats().get(0).name());
        assertEquals(TurnPhase.ROLL, inside.phase());
        assertEquals(1600, picture.getWidth());
        SwingUtilities.invokeAndWait(() -> made[0].onHide());
    }

    @Test
    void aGameThatIsNeverKeptOffersNoPicture() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameScreen screen = screenOf(game());
            screen.pauseMenu().open();
            assertFalse(screen.pauseMenu().pictureButton().isVisible(), "the game didn't start yet");
            PauseMenu menu = new PauseMenu(() -> true, () -> { }, () -> { });
            menu.offerPicture(() -> true, () -> { });
            menu.open();
            assertTrue(menu.pictureButton().isVisible());
            menu.confirm(true);
            assertFalse(menu.pictureButton().isVisible());
            menu.whenQuit("This game is not kept. Y quits, Esc keeps playing.");
            menu.open();
            assertFalse(menu.pictureButton().isVisible());
        });
    }
}
