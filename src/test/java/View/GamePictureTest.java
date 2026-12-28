package View;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import Model.SavedGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The picture as a file: what is kept in it and what is lost. */
class GamePictureTest {
    @TempDir
    Path folder;

    private static SavedGame saved() {
        Random random = new Random(1);
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).build(), BoardFactory.create(Difficulty.EASY, random), random);
        game.start();
        return game.snapshot();
    }

    private File written(String kind) throws Exception {
        File file = folder.resolve("game." + kind).toFile();
        assertTrue(ImageIO.write(GamePicture.draw(new BufferedImage(1520, 1100, BufferedImage.TYPE_INT_RGB), saved()),
                kind, file));
        return file;
    }

    @Test
    void theGameIsStillInTheFile() throws Exception {
        SavedGame found = GamePicture.gameIn(GamePicture.read(written("png"))).orElseThrow();
        assertEquals(saved().seats(), found.seats());
        assertEquals(saved().specials(), found.specials());
        assertEquals(saved().current(), found.current());
    }

    @Test
    void aPhotoAppThatSquashesThePictureLosesTheGame() throws Exception {
        assertTrue(GamePicture.gameIn(GamePicture.read(written("jpg"))).isEmpty());
    }

    @Test
    void anotherKindOfFileIsNoPicture() throws Exception {
        Path text = Files.writeString(folder.resolve("notes.png"), "not a picture");
        assertNull(GamePicture.read(text.toFile()));
    }
}
