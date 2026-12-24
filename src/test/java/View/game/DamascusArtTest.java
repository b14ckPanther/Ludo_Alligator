package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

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
}
