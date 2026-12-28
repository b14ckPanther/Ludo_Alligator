package Controller;

import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.GameListener;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Power;
import Model.PowerUse;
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

import javax.swing.SwingUtilities;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A game with powers, with the real screen but without a window: the fox comes with a six and is used once. */
class PowerControllerTest {
    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> events = new CopyOnWriteArrayList<>();
    private Game game;
    private GameController controller;
    private GameScreen screen;
    private boolean effectsWereOn;
    private boolean motionWasReduced;
    private boolean guardiansWereOn;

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
        guardiansWereOn = Settings.on(Settings.Flag.GUARDIANS);
        Settings.set(Settings.Flag.GUARDIANS, false);
        Sfx.get().setEffectsOn(false);
        Anim.setReducedMotion(true);
    }

    @AfterEach
    void leave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            controller.stop();
            screen.onHide();
        });
        Settings.set(Settings.Flag.GUARDIANS, guardiansWereOn);
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    private void open(boolean computers, int... faces) throws Exception {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).powers(true)
                .seat("Lama", PlayerColor.YELLOW, computers).seat("Aya", PlayerColor.GREEN, computers).build();
        SwingUtilities.invokeAndWait(() -> {
            game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), random);
            controller = new GameController(game, new ComputerPlayer(new Random(1)), () -> { }, over -> { });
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
                public void powerGained(Player player, Power power) {
                    events.add("gained " + power);
                }

                @Override
                public void powerUsed(Player player, Power power, Piece piece) {
                    events.add("used " + power + " on a " + game.lastRoll().step());
                }
            });
            screen.onShow();
            for (int face : faces) {
                dice.add(face - 1);
            }
            controller.start(random);
        });
    }

    private void await(String what, BooleanSupplier done) throws Exception {
        long end = System.currentTimeMillis() + 20_000;
        boolean[] ok = {false};
        while (!ok[0] && System.currentTimeMillis() < end) {
            SwingUtilities.invokeAndWait(() -> ok[0] = done.getAsBoolean());
            Thread.sleep(15);
        }
        assertTrue(ok[0], what + ": " + events);
    }

    @Test
    void aPersonUsesThePowerOnceAndTheTurnGoesOn() throws Exception {
        open(false, 1, 6, 6, 1, 5);
        long end = System.currentTimeMillis() + 20_000;
        while (!game.isStarted() && System.currentTimeMillis() < end) {
            SwingUtilities.invokeAndWait(() -> controller.rollForStart());
            Thread.sleep(40);
        }
        await("the first turn", () -> game.isStarted() && game.phase() == TurnPhase.ROLL);
        assertEquals(PlayerColor.YELLOW, game.currentPlayer().color());
        PowerUse trick = new PowerUse(Power.TRICK, null);
        SwingUtilities.invokeAndWait(() -> controller.usePower(trick));
        assertTrue(events.isEmpty(), "there is no power yet");
        SwingUtilities.invokeAndWait(() -> controller.roll());
        await("the piece that comes out", () -> game.phase() == TurnPhase.CHOOSE_MOVE);
        SwingUtilities.invokeAndWait(() -> controller.pick(game.legalMoves().get(0).piece()));
        SwingUtilities.invokeAndWait(() -> controller.roll());
        SwingUtilities.invokeAndWait(() -> {
            controller.usePower(trick);
            controller.usePower(trick);
        });
        assertEquals(List.of("gained TRICK", "used TRICK on a 1"), events);
        assertEquals(5, game.lastRoll().step());
    }

    @Test
    void theComputerUsesItByItself() throws Exception {
        open(true, 1, 6, 6, 1, 5);
        await("the trick of the computer", () -> events.size() >= 2);
        assertEquals(List.of("gained TRICK", "used TRICK on a 1"), events.subList(0, 2));
        await("the game goes on", () -> game.currentPlayer().color() == PlayerColor.GREEN);
    }
}
