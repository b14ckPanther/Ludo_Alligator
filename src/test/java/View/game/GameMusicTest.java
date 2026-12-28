package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The music of a game begins small and grows with the fight. */
class GameMusicTest {
    private final GameMusic music = new GameMusic(game());

    private static Game game() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Aya", PlayerColor.RED, false).seat("Nour", PlayerColor.GREEN, false).build();
        return new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
    }

    @AfterEach
    void backToTheMenus() {
        Sfx.get().score(null);
    }

    @Test
    void aNewGameBeginsSmall() {
        music.begin();
        assertEquals(GameMusic.BEGIN, Sfx.get().score());
    }

    @Test
    void theFirstPieceHomeStartsTheBattle() {
        music.begin();
        music.pieceHome();
        assertEquals(GameMusic.BATTLE, Sfx.get().score());
    }

    @Test
    void theThirdCaptureStartsTheBattle() {
        music.begin();
        music.captured();
        music.captured();
        assertEquals(GameMusic.BEGIN, Sfx.get().score());
        music.captured();
        assertEquals(GameMusic.BATTLE, Sfx.get().score());
    }

    @Test
    void theWinnerHearsThePodium() {
        music.pieceHome();
        music.won();
        assertEquals(Sfx.PODIUM, Sfx.get().score());
    }
}
