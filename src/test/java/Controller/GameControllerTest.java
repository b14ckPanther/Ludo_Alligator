package Controller;

import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.GameListener;
import Model.Piece;
import Model.Place;
import Model.Player;
import Model.PlayerColor;
import Model.TurnPhase;
import View.game.BoardLight;
import View.game.GameScreen;
import View.ui.Anim;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A game from "Who starts first" on, with the real screen but without a window (P-DIC-2, P-CTL-1, P-CTL-2, US-19). */
class GameControllerTest {
    private final Deque<Integer> dice = new ArrayDeque<>();
    private final AtomicInteger home = new AtomicInteger();
    private final AtomicReference<Game> results = new AtomicReference<>();
    private volatile boolean started;
    private Game game;
    private GameController controller;
    private GameScreen screen;
    private boolean effectsWereOn;
    private boolean motionWasReduced;

    /** Gives the queued numbers, then ones. */
    private final Random random = new Random() {
        @Override
        public int nextInt(int bound) {
            return dice.isEmpty() ? 0 : Math.min(dice.poll(), bound - 1);
        }
    };

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void quiet() {
        effectsWereOn = Sfx.get().effectsOn();
        motionWasReduced = Anim.reducedMotion();
        Sfx.get().setEffectsOn(false);
        Anim.setReducedMotion(true);
    }

    @AfterEach
    void leave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            if (screen != null) {
                screen.onHide();
            }
        });
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    /** Opens the game screen; the numbers are the faces of the dice (1-6), in the order they are rolled. */
    private void open(boolean computers, int... faces) throws Exception {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Sleeman", PlayerColor.RED, computers).seat("Aya", PlayerColor.GREEN, computers).build();
        SwingUtilities.invokeAndWait(() -> {
            game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), random);
            controller = new GameController(game, new ComputerPlayer(new Random(1)), home::incrementAndGet, results::set);
            screen = new GameScreen(game, new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor color) { }
            }, controller);
            screen.setSize(1280, 800);
            screen.doLayout();
            controller.attach(screen);
            game.addListener(new GameListener() {
                @Override
                public void turnStarted(Player player) {
                    started = true;
                }
            });
            screen.onShow();
            for (int face : faces) {
                dice.add(face - 1);
            }
            controller.start(random);
        });
    }

    private static boolean ask(BooleanSupplier question) throws Exception {
        boolean[] answer = new boolean[1];
        SwingUtilities.invokeAndWait(() -> answer[0] = question.getAsBoolean());
        return answer[0];
    }

    private void waitFor(String what, BooleanSupplier done) throws Exception {
        long end = System.currentTimeMillis() + 15_000;
        while (!ask(done)) {
            assertTrue(System.currentTimeMillis() < end, "never happened: " + what + " (phase " + game.phase() + ")");
            Thread.sleep(10);
        }
    }

    /** Presses Space until this many dice are used. */
    private void rollForStart(int left) throws Exception {
        waitFor("a roll for the start", () -> {
            if (dice.size() > left) {
                screen.getActionMap().get("roll").actionPerformed(null); // Space; ignored while a die still rolls
            }
            return dice.size() <= left;
        });
    }

    private void waitUntilStarted() throws Exception {
        waitFor("the first turn", () -> started && screen.sequencer().isIdle());
    }

    @Test
    void theHighestRollHasTheFirstTurn() throws Exception {
        open(false, 2, 5);
        rollForStart(0);
        waitUntilStarted();
        assertEquals("Aya", game.currentPlayer().name());
        assertEquals(TurnPhase.ROLL, game.phase());
    }

    @Test
    void aTieIsRolledAgain() throws Exception {
        open(false, 4, 4, 6, 1);
        rollForStart(0);
        waitUntilStarted();
        assertEquals("Sleeman", game.currentPlayer().name());
    }

    @Test
    void theDiceOfTheGameWaitUntilTheStartIsDecided() throws Exception {
        open(false, 2, 5);
        SwingUtilities.invokeAndWait(controller::roll);
        assertEquals(2, dice.size(), "no die was rolled");
    }

    @Test
    void rollingAndPickingAPieceMovesIt() throws Exception {
        open(false, 5, 2, 6);
        rollForStart(1);
        waitUntilStarted();
        Piece piece = game.currentPlayer().pieces().get(0);
        SwingUtilities.invokeAndWait(() -> {
            controller.pick(piece);
            assertTrue(piece.inCastle(), "nothing moves before the roll");
            controller.roll();
            controller.roll();
            assertEquals(TurnPhase.CHOOSE_MOVE, game.phase(), "a second roll does nothing");
            controller.pick(game.players().get(1).pieces().get(0));
            assertEquals(TurnPhase.CHOOSE_MOVE, game.phase(), "an opponent's piece can't be picked");
            controller.pick(piece);
        });
        assertEquals(0, piece.position(), "the six brought it out");
        assertEquals("Sleeman", game.currentPlayer().name(), "and gives another roll");
    }

    @Test
    void theArrowsChooseAPieceAndSpacePicksIt() throws Exception {
        open(false, 5, 2, 6);
        rollForStart(1);
        waitUntilStarted();
        SwingUtilities.invokeAndWait(() -> key("roll"));
        waitFor("the choice of a piece", () -> game.phase() == TurnPhase.CHOOSE_MOVE && screen.sequencer().isIdle());
        SwingUtilities.invokeAndWait(() -> {
            key("roll");
            assertEquals(TurnPhase.CHOOSE_MOVE, game.phase(), "Space picks nothing before a piece is chosen");
        });
        waitFor("the second piece outside", () -> {
            if (game.phase() == TurnPhase.CHOOSE_MOVE) {
                key("nextPiece");
                key("nextPiece");
                key("roll");
            }
            return !game.players().get(0).pieces().get(1).inCastle();
        });
        assertTrue(game.players().get(0).pieces().get(0).inCastle(), "the first piece stayed");
    }

    @Test
    void aPauseStopsWhoStartsFirstUntilResume() throws Exception {
        open(true, 5, 2);
        SwingUtilities.invokeAndWait(controller::pause);
        Thread.sleep(700);
        assertEquals(2, dice.size(), "the computers wait");
        SwingUtilities.invokeAndWait(controller::resume);
        waitFor("the computers' rolls", dice::isEmpty);
    }

    @Test
    void computersPlayOnTheirOwnAndStopWhilePaused() throws Exception {
        open(true, 5, 2, 6);
        waitFor("a piece of Red outside", () -> game.players().get(0).pieces().stream().anyMatch(p -> !p.inCastle()));
        SwingUtilities.invokeAndWait(controller::pause);
        assertTrue(game.isPaused());
        String before = ask(() -> true) ? state() : "";
        Thread.sleep(700);
        assertEquals(before, state(), "nothing is played during a pause");
        SwingUtilities.invokeAndWait(controller::resume);
        waitFor("the next action", () -> !before.equals(state()));
    }

    /** The time in the side panel, for example 00:07. */
    private String clock() {
        return texts(screen).stream().filter(t -> t.matches("\\d\\d:\\d\\d")).findFirst().orElse("none");
    }

    private static List<String> texts(Container in) {
        List<String> found = new ArrayList<>();
        for (Component c : in.getComponents()) {
            if (c instanceof JLabel label && label.getText() != null) {
                found.add(label.getText());
            }
            if (c instanceof Container inside) {
                found.addAll(texts(inside));
            }
        }
        return found;
    }

    @Test
    void theClockOnTheScreenStopsDuringAPause() throws Exception {
        open(false, 5, 2);
        rollForStart(0);
        waitUntilStarted();
        waitFor("the first second", () -> clock().equals("00:01"));
        SwingUtilities.invokeAndWait(controller::pause);
        Thread.sleep(300);
        String before = clock();
        Thread.sleep(1500);
        assertEquals(before, clock(), "the pause is not counted");
        SwingUtilities.invokeAndWait(controller::resume);
        waitFor("the clock going on", () -> !clock().equals(before));
    }

    @Test
    void theKeyOfTheBoardOpensAndCloses() throws Exception {
        open(false, 5, 2);
        assertFalse(ask(this::keyShown), "the log is shown first");
        SwingUtilities.invokeAndWait(() -> key("boardKey"));
        waitFor("the key", this::keyShown);
        SwingUtilities.invokeAndWait(() -> key("boardKey"));
        waitFor("the log", () -> !keyShown());
    }

    private boolean keyShown() {
        return keyShown(screen);
    }

    private static boolean keyShown(Container in) {
        for (Component c : in.getComponents()) {
            if (c.getClass().getSimpleName().equals("BoardKey")) {
                return c.isVisible();
            }
            if (c instanceof Container inside && keyShown(inside)) {
                return true;
            }
        }
        return false;
    }

    private String state() {
        return game.currentPlayer().name() + game.phase() + game.players().stream()
                .map(p -> p.pieces().stream().map(Piece::position).toList()).toList();
    }

    @Test
    void quitGoesHomeWithoutResults() throws Exception {
        open(true, 5, 2);
        SwingUtilities.invokeAndWait(controller::quit);
        Thread.sleep(500);
        assertEquals(1, home.get());
        assertEquals(2, dice.size(), "nobody goes on rolling");
        assertEquals(null, results.get());
    }

    private void key(String action) {
        screen.getActionMap().get(action).actionPerformed(null);
    }

    @Test
    void quitWorksWithTheKeyboardOnlyAfterItAsked() throws Exception {
        open(false, 5, 2);
        SwingUtilities.invokeAndWait(() -> {
            key("quit");
            key("quitYes");
            assertEquals(0, home.get(), "nothing outside the pause menu");
            key("pause");
            key("quitYes");
            assertEquals(0, home.get(), "Y does nothing before Q");
            key("quit");
            key("pause"); // Esc: keep playing
            key("quitYes");
            assertEquals(0, home.get(), "Esc took the question back");
            key("quit");
            key("quitYes");
        });
        waitFor("Home", () -> home.get() == 1);
    }

    @Test
    void theLastPieceHomeOpensTheResults() throws Exception {
        open(false, 5, 2, 2);
        rollForStart(1);
        waitUntilStarted();
        int finish = game.board().finishIndex();
        List<Piece> pieces = game.currentPlayer().pieces();
        SwingUtilities.invokeAndWait(() -> {
            pieces.subList(0, 3).forEach(p -> Place.piece(p, finish));
            Place.piece(pieces.get(3), finish - 2);
            controller.roll();
            controller.pick(pieces.get(3));
            assertEquals(TurnPhase.GAME_OVER, game.phase());
        });
        waitFor("the results", () -> {
            screen.getActionMap().get("pause").actionPerformed(null); // Esc skips the last film
            return results.get() != null;
        });
        assertSame(game, results.get());
    }
}
