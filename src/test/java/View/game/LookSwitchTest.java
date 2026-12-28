package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Piece;
import Model.Place;
import Model.Player;
import Model.PlayerColor;
import Model.SquareType;
import Model.Surprise;
import Model.TurnPhase;
import View.ui.Settings;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** L in a game: the same game with the look of iteration 3, and back. */
class LookSwitchTest {
    private Game game;
    private GameScreen screen;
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
        Settings.set(Settings.Flag.SCENES, scenesWereOn);
        Sfx.get().setEffectsOn(effectsWereOn);
        assertFalse(Sfx.get().musicHeld(), "the music is back when the game is left");
    }

    private void open(boolean powers) throws Exception {
        Random ones = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        SwingUtilities.invokeAndWait(() -> {
            game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).powers(powers).seat("Aya", PlayerColor.RED)
                    .seat("Sleeman", PlayerColor.BLUE).build(), BoardFactory.create(Difficulty.EASY, new Random(1)), ones);
            Place.piece(game.players().get(0).pieces().get(0), 10);
            GameScreen.Actions actions = (GameScreen.Actions) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[]{GameScreen.Actions.class}, (p, m, a) -> null);
            screen = new GameScreen(game, new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor player) { }
            }, actions);
            screen.setSize(1280, 800);
            layOut(screen);
        });
    }

    private void start() throws Exception {
        SwingUtilities.invokeAndWait(game::start);
        waitFor("the first turn", () -> screen.sequencer().isIdle());
    }

    private static void layOut(Container part) {
        part.doLayout();
        for (Component c : part.getComponents()) {
            if (c instanceof Container inside) {
                layOut(inside);
            }
        }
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

    private void press(String key) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Object name = screen.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(key));
            screen.getActionMap().get(name).actionPerformed(new ActionEvent(screen, 0, key));
        });
    }

    private boolean isOld() {
        return screen.boardView().isOld();
    }

    private String position() {
        StringBuilder out = new StringBuilder(game.currentPlayer().name() + " " + game.phase());
        for (Player player : game.players()) {
            player.pieces().forEach(piece -> out.append(' ').append(piece.position()));
        }
        return out.toString();
    }

    private int[] picture() throws Exception {
        BufferedImage out = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_RGB);
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = out.createGraphics();
            screen.paint(g);
            g.dispose();
        });
        return out.getRGB(0, 0, 1280, 800, null, 0, 1280);
    }

    @Test
    void theKeyChangesWhatIsSeenAndNotTheGame() throws Exception {
        open(false);
        start();
        String before = position();
        press("L");
        waitFor("the old look", this::isOld);
        assertEquals(before, position());
        assertTrue(Sfx.get().musicHeld(), "it is quiet while the lecturer looks");
        assertEquals(0xFFFCF6, plainSquare(picture()), "a cream square");
        press("L");
        waitFor("the look of today", () -> !isOld());
        assertEquals(before, position());
        assertFalse(Sfx.get().musicHeld());
    }

    /** The color of a plain square, near its lower edge. */
    private int plainSquare(int[] picture) {
        var plain = game.board().track().stream().filter(s -> s.type() == SquareType.NORMAL).findFirst().orElseThrow();
        Point2D.Double at = screen.boardView().at(plain.col() + 0.5, plain.row() + 0.9);
        return picture[(int) at.y * 1280 + (int) at.x] & 0xFFFFFF;
    }

    @Test
    void aTurnIsPlayedOnTheOldBoard() throws Exception {
        open(false);
        start();
        press("L");
        waitFor("the old look", this::isOld);
        SwingUtilities.invokeAndWait(game::roll);
        waitFor("the die lies", () -> screen.sequencer().isIdle());
        Piece piece = game.players().get(0).pieces().get(0);
        SwingUtilities.invokeAndWait(() -> {
            if (game.phase() == TurnPhase.CHOOSE_MOVE) {
                game.play(game.legalMoves().get(0));
            }
        });
        waitFor("the piece walked", () -> screen.sequencer().isIdle());
        assertEquals(11, piece.position());
        Point2D.Double at = screen.boardView().pointOf(piece);
        assertEquals(screen.boardView().routePoint(piece, 11), at);
        picture();
        assertTrue(isOld(), "it stays until L is pressed again");
    }

    @Test
    void aPieceIsFoundUnderTheMouseOnTheOldBoard() throws Exception {
        open(false);
        start();
        press("L");
        waitFor("the old look", this::isOld);
        SwingUtilities.invokeAndWait(() -> {
            BoardView view = screen.boardView();
            Piece piece = game.players().get(0).pieces().get(0);
            Point2D.Double on = view.pointOf(piece);
            Point2D.Double at = view.at(on.x, on.y);
            OldBoard board = new OldBoard(view);
            board.projection();
            var all = game.players().stream().flatMap(p -> p.pieces().stream()).toList();
            assertEquals(piece, board.pieceAt((int) at.x, (int) at.y, all));
            assertEquals(null, board.pieceAt(2, 2, all));
        });
    }

    @Test
    void afterASurpriseTheHuntIsNotShown() throws Exception {
        open(false);
        start();
        press("L");
        waitFor("the old look", this::isOld);
        SwingUtilities.invokeAndWait(() -> screen.surpriseOpened(game.currentPlayer(),
                game.currentPlayer().pieces().get(0), Surprise.TO_CASTLE));
        Thread.sleep(700);
        picture();
        SwingUtilities.invokeAndWait(screen::closeCard); // it closes when it was seen
        long closed = System.currentTimeMillis();
        waitFor("the game goes on", () -> screen.sequencer().isIdle());
        assertTrue(System.currentTimeMillis() - closed < 4_000, "no film");
        assertTrue(isOld());
    }

    @Test
    void aSceneIsSkippedFirst() throws Exception {
        Settings.set(Settings.Flag.SCENES, true);
        open(false);
        SwingUtilities.invokeAndWait(game::start);
        press("L");
        waitFor("the old look", this::isOld);
        waitFor("the first turn", () -> screen.sequencer().isIdle());
        assertTrue(isOld());
    }

    @Test
    void beforeTheGameTheKeyDoesNothing() throws Exception {
        open(false);
        press("L");
        Thread.sleep(150);
        assertFalse(isOld());
    }

    @Test
    void aGameWithPowersHasNoOldLook() throws Exception {
        open(true);
        start();
        press("L");
        Thread.sleep(150);
        assertFalse(isOld());
    }

    @Test
    void theXrayStaysOutOfTheOldLook() throws Exception {
        open(false);
        start();
        press("L");
        waitFor("the old look", this::isOld);
        press("X");
        picture();
        assertTrue(isOld());
    }
}
