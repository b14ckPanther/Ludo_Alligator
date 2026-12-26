package Controller;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import Model.SavedGame;
import Model.SavedGameStore;
import Model.TurnPhase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The running game is saved by itself, and a finished one is not offered again. */
class AutoSaveTest {
    @TempDir
    Path folder;
    private SavedGameStore store;
    private AutoSave saver;

    @BeforeEach
    void open() {
        store = new SavedGameStore(folder.resolve("saved-game.db"));
        saver = new AutoSave(store);
    }

    private static Game game(long seed) {
        Random random = new Random(seed);
        return new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).build(), BoardFactory.create(Difficulty.EASY, random), random);
    }

    private static void act(Game game) {
        if (game.phase() == TurnPhase.ROLL) {
            game.roll();
        } else {
            game.play(game.legalMoves().get(0));
        }
    }

    /** Waits for the newest save, like a player who comes back to Home. */
    private SavedGame saved() {
        saver.leave();
        return store.load().orElseThrow();
    }

    /** Nobody calls leave() when the computer goes off, so the save must come from the turn itself. */
    @Test
    void aTurnIsOnTheDiskWithoutLeavingTheGame() throws Exception {
        Game game = game(1);
        saver.follow(game);
        game.start();
        for (int i = 0; i < 40; i++) {
            act(game);
        }
        SavedGame now = game.snapshot();
        long end = System.currentTimeMillis() + 5000;
        while (store.load().filter(s -> s.seats().equals(now.seats()) && s.log().equals(now.log())).isEmpty()) {
            assertTrue(System.currentTimeMillis() < end, "the last turn was never saved");
            Thread.sleep(20);
        }
    }

    @Test
    void leavingKeepsTheGameAsItIs() {
        Game game = game(2);
        saver.follow(game);
        game.start();
        for (int i = 0; i < 25; i++) {
            act(game);
        }
        SavedGame now = game.snapshot();
        assertEquals(now.seats(), saved().seats());
        act(game);
        assertEquals(now.seats(), saved().seats(), "a game that was left isn't followed any more");
    }

    @Test
    void aFinishedGameIsNotOffered() {
        Game game = game(3);
        saver.follow(game);
        game.start();
        while (game.phase() != TurnPhase.GAME_OVER) {
            act(game);
        }
        saver.leave();
        assertTrue(store.load().isEmpty());
    }

    /** Leaving during "Who starts first" doesn't touch the game that was saved before. */
    @Test
    void aGameThatDidntStartDoesntReplaceTheSavedOne() {
        Game first = game(4);
        saver.follow(first);
        first.start();
        SavedGame kept = saved();
        saver.follow(game(5));
        assertEquals(kept, saved());
    }

    /** A disk that can't be written: the game goes on, only without a saved game. */
    @Test
    void theGameGoesOnWhenItCantBeSaved() throws Exception {
        Path notAFolder = Files.writeString(folder.resolve("file"), "x");
        AutoSave blocked = new AutoSave(new SavedGameStore(notAFolder.resolve("saved-game.db")));
        Game game = game(6);
        blocked.follow(game);
        game.start();
        for (int i = 0; i < 10; i++) {
            act(game);
        }
        blocked.leave();
        assertEquals(TurnPhase.class, game.phase().getDeclaringClass());
    }
}
