package View.screens;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.GameStory;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MangaScreenTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 28);

    @TempDir
    Path folder;

    private static MangaPage page() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED, false)
                .seat("Nour", PlayerColor.BLUE, false).build();
        Game game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
        return new MangaPage(new GameStory(game, true), List.of(new ResultsScreen.Place(1, "Nour", PlayerColor.BLUE),
                new ResultsScreen.Place(2, "Aya", PlayerColor.RED)), 600, false, DAY);
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static MangaScreen saveTo(File file) throws Exception {
        MangaScreen[] made = new MangaScreen[1];
        SwingUtilities.invokeAndWait(() -> {
            made[0] = new MangaScreen(page(), DAY, () -> file, () -> { }, () -> { });
            made[0].saveButton().press();
        });
        return made[0];
    }

    private static String messageOf(MangaScreen screen) throws Exception {
        String[] message = new String[1];
        for (int i = 0; i < 400 && message[0] == null; i++) {
            Thread.sleep(25);
            SwingUtilities.invokeAndWait(() -> message[0] = screen.message());
        }
        return message[0];
    }

    @Test
    void aGameWithoutCapturesAndQuestionsHasAPageToo() {
        BufferedImage drawn = page().draw(0.25);
        assertEquals(400, drawn.getWidth());
        assertEquals(566, drawn.getHeight());
        assertTrue(java.util.Arrays.stream(pixels(drawn)).distinct().count() > 1000);
    }

    @Test
    void twoDrawingsAtTheSameMomentDontMix() {
        MangaPage page = page();
        int[] alone = pixels(page.draw(0.25));
        List<CompletableFuture<int[]>> together = java.util.stream.IntStream.range(0, 4)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> pixels(page.draw(0.25)))).toList();
        together.forEach(drawn -> assertArrayEquals(alone, drawn.join()));
    }

    @Test
    void theFileIsAPictureEvenWithoutTheEnding() throws Exception {
        MangaScreen screen = saveTo(folder.resolve("my game").toFile());
        assertEquals("The picture is saved.", messageOf(screen));
        BufferedImage saved = ImageIO.read(folder.resolve("my game.png").toFile());
        assertNotNull(saved);
        assertEquals(2400, saved.getWidth());
    }

    @Test
    void aFolderThatIsNotThereIsTold() throws Exception {
        MangaScreen screen = saveTo(folder.resolve("nowhere/page.png").toFile());
        assertEquals("The picture couldn't be saved. Try another folder.", messageOf(screen));
    }

    @Test
    void cancelSavesNothing() throws Exception {
        assertNull(saveTo(null).message());
        assertEquals(0, folder.toFile().list().length);
    }
}
