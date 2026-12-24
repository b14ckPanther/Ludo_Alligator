package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import View.ui.Settings;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every picture the Damascus board can ask for is in the game, on every level. */
class DamascusArtTest {

    @Test
    void everyKindOfSquareHasItsPicture() {
        for (Difficulty level : Difficulty.values()) {
            var board = BoardFactory.create(level, new Random(3));
            var kinds = DamascusArt.kinds(board);
            assertEquals("normal", kinds.get(0));
            assertEquals(level == Difficulty.EASY ? 2 : 6, kinds.size());
            for (String kind : kinds) {
                assertNotNull(getClass().getResource("/damascus/board-" + board.size() + "-" + kind + ".jpg"), level + " " + kind);
            }
        }
    }

    @Test
    void everyPieceAndEveryDieSideHasItsPicture() {
        for (PlayerColor color : PlayerColor.values()) {
            assertNotNull(DamascusArt.piece(color));
        }
        for (int i = 0; i <= 6; i++) {
            assertNotNull(DamascusArt.small("die-" + i));
            assertNotNull(DamascusArt.small("mult-" + i));
        }
        for (int i = 1; i <= 3; i++) {
            assertNotNull(DamascusArt.small("boost-" + i));
        }
        for (int i = 0; i < DamascusArt.ROLL_FRAMES; i++) {
            assertNotNull(DamascusArt.small(String.format("die-roll-%02d", i)));
            assertNotNull(DamascusArt.small(String.format("mult-roll-%02d", i)));
        }
    }

    /** Every table can be played on every level, and Setup can show it. */
    @Test
    void everyTableHasABoardOfEverySize() {
        for (Settings.Board table : Settings.Board.values()) {
            for (Difficulty level : Difficulty.values()) {
                int size = BoardFactory.create(level, new Random(3)).size();
                BufferedImage picture = DamascusArt.board(table, size, "normal");
                assertEquals(3200, picture.getWidth(), table + " " + level);
                assertEquals(2000, picture.getHeight(), table + " " + level);
                String start = table == Settings.Board.COURTYARD ? "" : table.key() + "-";
                assertNotNull(getClass().getResource("/damascus/setup/" + start + level.name().toLowerCase(Locale.ROOT)
                        + ".jpg"), table + " " + level);
            }
        }
    }

    /** A die is kept big enough for the sharpest screen of this computer, but not as big as its file. */
    @Test
    void diceAreKeptInTheSizeTheyAreShown() throws IOException {
        for (String name : List.of("die-6", "mult-roll-00")) {
            int file = ImageIO.read(getClass().getResource("/damascus/" + name + ".png")).getWidth();
            int kept = DamascusArt.small(name).getWidth();
            assertTrue(kept >= DamascusArt.DIE_WIDE && kept < file, name + " is " + kept + " wide, its file " + file);
        }
    }
}
