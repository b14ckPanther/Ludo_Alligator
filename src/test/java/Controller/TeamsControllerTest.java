package Controller;

import Model.BoardFactory;
import Model.BotStyle;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Place;
import Model.Player;
import Model.PlayerColor;
import Model.TurnPhase;
import View.game.BoardLight;
import View.game.GameScreen;
import View.ui.Anim;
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
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A game with teams on the real screen but without a window: a player who is home moves the pieces of the partner. */
class TeamsControllerTest {
    private final List<List<Player>> results = new CopyOnWriteArrayList<>();
    private Game game;
    private GameController controller;
    private GameScreen screen;
    private boolean effectsWereOn;
    private boolean motionWasReduced;
    private boolean scenesWereOn;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void quiet() {
        effectsWereOn = Sfx.get().effectsOn();
        motionWasReduced = Anim.reducedMotion();
        scenesWereOn = Settings.on(Settings.Flag.SCENES);
        Settings.set(Settings.Flag.SCENES, false);
        Sfx.get().setEffectsOn(false);
        Anim.setReducedMotion(true);
    }

    @AfterEach
    void leave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            controller.stop();
            screen.onHide();
        });
        Settings.set(Settings.Flag.SCENES, scenesWereOn);
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    /** Red is home, and Yellow has one piece left; the die always gives a 1. */
    private void open(boolean computers, int lastPiece) throws Exception {
        GameConfig.Builder config = GameConfig.builder().difficulty(Difficulty.EASY).blitz(true).teams(true);
        for (PlayerColor color : PlayerColor.values()) {
            config.seat(color.displayName(), color, computers, BotStyle.NORMAL);
        }
        Random ones = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        SwingUtilities.invokeAndWait(() -> {
            game = new Game(config.build(), BoardFactory.create(Difficulty.EASY, new Random(1)), ones);
            int end = game.board().finishIndex();
            Player red = game.players().get(0);
            Player yellow = game.players().get(2);
            Place.piece(red.pieces().get(0), end);
            Place.piece(red.pieces().get(1), end);
            Place.piece(yellow.pieces().get(0), end);
            Place.piece(yellow.pieces().get(1), lastPiece < 0 ? end + lastPiece : lastPiece);
            controller = new GameController(game, new ComputerPlayer(new Random(1)), () -> { },
                    over -> results.add(List.copyOf(over.ranking())));
            screen = new GameScreen(game, new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor player) { }
            }, controller);
            screen.setSize(1280, 800);
            controller.attach(screen);
            game.start();
        });
    }

    private void waitFor(String what, BooleanSupplier now) throws Exception {
        long end = System.currentTimeMillis() + 15_000;
        boolean[] done = {false};
        while (!done[0]) {
            assertTrue(System.currentTimeMillis() < end, what);
            Thread.sleep(15);
            SwingUtilities.invokeAndWait(() -> done[0] = now.getAsBoolean());
        }
    }

    private void press(String key) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Object name = screen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(key));
            screen.getActionMap().get(name).actionPerformed(new ActionEvent(screen, 0, key));
        });
    }

    @Test
    void theKeysPickThePiecesOfThePartner() throws Exception {
        open(false, 20);
        waitFor("Red can roll", () -> screen.sequencer().isIdle() && game.phase() == TurnPhase.ROLL);
        Thread.sleep(50);
        press("SPACE");
        waitFor("Red can choose", () -> screen.sequencer().isIdle() && game.phase() == TurnPhase.CHOOSE_MOVE
                && screen.boardView().chosen() == null);
        Thread.sleep(50);
        press("2");
        waitFor("the piece of Yellow went on", () -> game.players().get(2).pieces().get(1).position() == 21);
        assertEquals(PlayerColor.GREEN, game.currentPlayer().color());
    }

    @Test
    void computersFinishAGameTogether() throws Exception {
        open(true, -1);
        waitFor("the results are shown", () -> !results.isEmpty());
        assertEquals(List.of("Red", "Yellow"), results.get(0).stream().limit(2).map(Player::name).toList());
    }
}
