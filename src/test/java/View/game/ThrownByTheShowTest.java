package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Proxy;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The show throws the dice with the events of a mouse, and that rolls them once. */
class ThrownByTheShowTest {
    private final AtomicInteger rolled = new AtomicInteger();
    private GameScreen screen;
    private boolean effectsWereOn;
    private boolean motionWasReduced;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void quiet() {
        effectsWereOn = Sfx.get().effectsOn();
        motionWasReduced = Anim.reducedMotion();
        Sfx.get().setEffectsOn(false);
    }

    @AfterEach
    void closed() throws Exception {
        SwingUtilities.invokeAndWait(screen::onHide);
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    private static void layOut(Container part) {
        part.doLayout();
        for (Component child : part.getComponents()) {
            if (child instanceof Container inner) {
                layOut(inner);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void oneThrowIsOneRoll(boolean reduced) throws Exception {
        Anim.setReducedMotion(reduced);
        SwingUtilities.invokeAndWait(() -> {
            Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                    .seat("Sleeman", PlayerColor.BLUE).build(), BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
            GameScreen.Actions actions = (GameScreen.Actions) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{GameScreen.Actions.class}, (proxy, method, args) -> {
                        if (method.getName().equals("roll")) {
                            rolled.incrementAndGet();
                            game.roll();
                        }
                        return null;
                    });
            screen = new GameScreen(game, new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor color) { }
            }, actions);
            screen.asMoment();
            screen.setSize(1280, 800);
            layOut(screen);
            game.start();
        });
        long until = System.currentTimeMillis() + 10_000;
        boolean[] rests = {false};
        while (!rests[0]) {
            assertTrue(System.currentTimeMillis() < until, "the screen never came to rest");
            Thread.sleep(20);
            SwingUtilities.invokeAndWait(() -> rests[0] = screen.isResting());
        }
        SwingUtilities.invokeAndWait(() -> {
            screen.showPhase();
            screen.throwDice();
        });
        while (rolled.get() == 0) {
            assertTrue(System.currentTimeMillis() < until, "the throw didn't roll the dice");
            Thread.sleep(20);
        }
        Thread.sleep(200);
        assertEquals(1, rolled.get());
    }
}
