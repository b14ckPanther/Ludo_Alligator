package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Piece;
import Model.Place;
import Model.PlayerColor;
import Model.TurnPhase;
import View.ui.Settings;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.event.ActionEvent;
import java.util.Random;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The film camera in a real game, without a window: it goes close to a capture and is back before the next turn. */
class FilmGameTest {
    private Game game;
    private GameScreen screen;
    private Piece red;
    private Piece blue;
    private int place;
    private boolean effectsWereOn;
    private boolean scenesWereOn;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void ready() {
        effectsWereOn = Sfx.get().effectsOn();
        scenesWereOn = Settings.on(Settings.Flag.SCENES);
        Sfx.get().setEffectsOn(false);
        Settings.set(Settings.Flag.SCENES, false);
    }

    @AfterEach
    void leave() throws Exception {
        SwingUtilities.invokeAndWait(screen::onHide);
        Settings.set(Settings.Flag.FILM_CAMERA, false);
        Settings.set(Settings.Flag.SCENES, scenesWereOn);
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    /** Red stands this many squares before a piece of Blue. */
    private void open(boolean film, int steps) throws Exception {
        Settings.set(Settings.Flag.FILM_CAMERA, film);
        Random die = new Random() {
            @Override
            public int nextInt(int bound) {
                return Math.min(bound, steps) - 1;
            }
        };
        SwingUtilities.invokeAndWait(() -> {
            game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                    .seat("Sleeman", PlayerColor.BLUE).build(), BoardFactory.create(Difficulty.EASY, new Random(1)), die);
            red = game.players().get(0).pieces().get(0);
            blue = game.players().get(1).pieces().get(0);
            var way = game.board().route(PlayerColor.RED);
            var other = game.board().route(PlayerColor.BLUE);
            for (place = 10; way.get(place).isProtected() || other.indexOf(way.get(place)) < 1; ) {
                place++;
            }
            Place.piece(red, place - steps);
            Place.piece(blue, other.indexOf(way.get(place)));
            screen = new GameScreen(game, new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor player) { }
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
            });
            screen.setSize(1280, 800);
            game.start();
        });
        waitFor("the game is open", () -> screen.sequencer().isIdle());
        SwingUtilities.invokeAndWait(() -> game.roll());
        waitFor("the die was shown", () -> screen.sequencer().isIdle());
        SwingUtilities.invokeAndWait(() -> {
            if (game.phase() == TurnPhase.CHOOSE_MOVE) {
                game.play(game.legalMoves().stream().filter(m -> m.piece() == red).findFirst().orElseThrow());
            }
        });
    }

    private void waitFor(String what, BooleanSupplier now) throws Exception {
        long end = System.currentTimeMillis() + 15_000;
        boolean[] done = {false};
        while (!done[0]) {
            assertTrue(System.currentTimeMillis() < end, what);
            Thread.sleep(10);
            SwingUtilities.invokeAndWait(() -> done[0] = now.getAsBoolean());
        }
    }

    private void isBackInTheCastle() throws Exception {
        waitFor("the game goes on", () -> screen.sequencer().isIdle());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Piece.IN_CASTLE, blue.position());
            assertEquals(place, red.position());
            if (screen.boardView().film() != null) {
                assertTrue(screen.boardView().film().atRest(), "the whole board is seen when the next player rolls");
            }
        });
    }

    @Test
    void itGoesCloseToACapture() throws Exception {
        open(true, 4);
        waitFor("it follows", () -> screen.boardView().film().zoom() > 1.1);
        waitFor("it is close", () -> screen.boardView().film().isClose() && screen.boardView().film().wide() > 0.8);
        isBackInTheCastle();
    }

    @Test
    void aStepOfOneSquareIsSeenToo() throws Exception {
        open(true, 1);
        waitFor("it is close", () -> screen.boardView().film().isClose());
        isBackInTheCastle();
    }

    @Test
    void spaceSkipsIt() throws Exception {
        open(true, 4);
        waitFor("it is close", () -> screen.boardView().film().isClose());
        SwingUtilities.invokeAndWait(() -> {
            Object name = screen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("SPACE"));
            screen.getActionMap().get(name).actionPerformed(new ActionEvent(screen, 0, "SPACE"));
            assertFalse(screen.boardView().film().isClose());
        });
        isBackInTheCastle();
    }

    @Test
    void leavingInTheMiddleIsQuiet() throws Exception {
        open(true, 4);
        waitFor("it is close", () -> screen.boardView().film().isClose());
        SwingUtilities.invokeAndWait(() -> {
            screen.onHide();
            assertTrue(screen.boardView().film().atRest());
        });
    }

    @Test
    void withoutItTheBoardStaysAsItIs() throws Exception {
        open(false, 4);
        SwingUtilities.invokeAndWait(() -> assertNull(screen.boardView().film()));
        isBackInTheCastle();
    }

    @Test
    void itIsOffUntilSomebodyTurnsItOn() throws Exception {
        open(false, 1);
        var first = Settings.Flag.class.getDeclaredField("first");
        first.setAccessible(true);
        assertFalse(first.getBoolean(Settings.Flag.FILM_CAMERA));
        isBackInTheCastle();
    }
}
