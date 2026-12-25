package Controller;

import Model.BoardFactory;
import Model.CsvHistoryRepository;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.HistoryRepository;
import Model.Piece;
import Model.Place;
import Model.PlayerColor;
import Model.TurnPhase;
import View.screens.ResultsScreen;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The results of a finished game, saved or not (P-END-4, P-END-5). */
class ResultsTest {
    @TempDir
    Path folder;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    /** A game that Red wins: the last piece is two squares from the finish. */
    private static Game finished() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Lama", PlayerColor.RED).seat("Nour", PlayerColor.GREEN).build();
        Random twos = new Random() {
            @Override
            public int nextInt(int bound) {
                return 1;
            }
        };
        Game game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), twos);
        game.start();
        int finish = game.board().finishIndex();
        List<Piece> pieces = game.currentPlayer().pieces();
        pieces.forEach(p -> Place.piece(p, finish));
        Place.piece(pieces.get(3), finish - 2);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(TurnPhase.GAME_OVER, game.phase());
        return game;
    }

    private static List<String> texts(Container in) {
        List<String> found = new ArrayList<>();
        for (Component c : in.getComponents()) {
            String name = c.getAccessibleContext() == null ? null : c.getAccessibleContext().getAccessibleName();
            if (name != null) {
                found.add(name);
            }
            if (c instanceof Container inside) {
                found.addAll(texts(inside));
            }
        }
        return found;
    }

    private static List<String> show(HistoryRepository history) {
        ResultsScreen screen = AppController.results(finished(), history, () -> { }, () -> { });
        return texts(screen);
    }

    @Test
    void aFinishedGameIsSavedAndSaysSo() {
        HistoryRepository history = new CsvHistoryRepository(folder.resolve("history.csv"));
        List<String> texts = show(history);
        assertEquals(1, history.findAll().size());
        assertTrue(texts.stream().anyMatch(t -> t.contains("Saved to the history as game #1")), texts.toString());
    }

    @Test
    void aGameThatCannotBeSavedStillShowsItsResults() throws Exception {
        // the data folder can't be made, because a file has its name
        Path taken = Files.writeString(folder.resolve("data"), "not a folder");
        List<String> texts = show(new CsvHistoryRepository(taken.resolve("history.csv")));
        assertTrue(texts.stream().anyMatch(t -> t.startsWith("The game couldn't be saved to the history.")), texts.toString());
        assertTrue(texts.contains("Play again") && texts.contains("Main menu"), texts.toString());
    }
}
