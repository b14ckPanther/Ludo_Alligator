package Controller;

import Model.DiceRoll;
import Model.Game;
import Model.GameListener;
import Model.Hunt;
import Model.Player;
import Model.PlayerColor;
import Model.Power;
import Model.Powers;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import View.Screen;
import View.ShowMenu.Extra;
import View.game.BoardLight;
import View.game.GameScreen;
import View.game.HuntScreen;
import View.screens.MangaScreen;
import View.ui.Anim;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Nobody touches the keyboard: every moment plays on the real screens by itself and ends on Home. */
class ShowControllerTest {
    private static final BoardLight LIGHT = new BoardLight() {
        @Override
        public void updateBackdrop() { }

        @Override
        public void focusBackdrop(PlayerColor color) { }
    };
    private static final int PATIENCE = 25_000;

    private volatile Screen shown;
    private volatile int homes;
    private volatile int rolls;
    private Game game;
    private Hunt hunt;
    private boolean effectsWereOn;
    private boolean motionWasReduced;
    private final ShowController show = new ShowController(LIGHT, (screen, there) -> {
        leave();
        shown = screen;
        screen.setSize(1280, 800);
        layOut(screen);
        screen.onShow();
        there.run();
    }, () -> new QuestionDeck(ShowControllerTest::bank, new Random(1)), () -> {
        leave();
        homes++;
    });

    private static List<Question> bank() {
        List<Question> bank = new ArrayList<>();
        for (QuestionLevel level : QuestionLevel.values()) {
            for (int i = 0; i < 5; i++) {
                bank.add(new Question(bank.size() + 1, level, "Testing", "?", List.of("a", "b", "c", "d"), 1));
            }
        }
        return bank;
    }

    /** There is no window that does it. */
    private static void layOut(Container part) {
        part.doLayout();
        for (Component child : part.getComponents()) {
            if (child instanceof Container inner) {
                layOut(inner);
            }
        }
    }

    private void leave() {
        if (shown != null) {
            shown.onHide();
            shown = null;
        }
    }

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
        show.hurry(0.05);
    }

    @AfterEach
    void closed() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            show.stop();
            leave();
        });
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    /** Opens the moment and waits until the show is back on Home. */
    private void watch(Extra extra) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            show.open(extra);
            game = show.game();
            hunt = show.hunt();
            if (game != null) {
                game.addListener(new GameListener() {
                    @Override
                    public void rolled(Player player, DiceRoll roll) {
                        rolls++;
                    }
                });
            }
        });
        long until = System.currentTimeMillis() + PATIENCE;
        while (homes == 0) {
            assertTrue(System.currentTimeMillis() < until, extra + " never came back to Home");
            Thread.sleep(20);
        }
        assertEquals(1, homes);
    }

    @Test
    void theDuelIsWonAndItsRollIsPlayed() throws Exception {
        watch(Extra.DUEL);
        assertTrue(game.duel().isOver());
        assertEquals(1, rolls, "the winner rolled");
    }

    @Test
    void everyTimeAnotherGuardianUsesItsPower() throws Exception {
        Set<Power> used = EnumSet.noneOf(Power.class);
        for (int i = 0; i < Power.values().length; i++) {
            homes = 0;
            List<PlayerColor> ready = new ArrayList<>();
            SwingUtilities.invokeAndWait(() -> {
                show.open(Extra.POWERS);
                game = show.game();
                for (PlayerColor color : PlayerColor.values()) {
                    if (game.powers().stateOf(color) == Powers.State.READY) {
                        ready.add(color);
                    }
                }
            });
            assertEquals(1, ready.size());
            long until = System.currentTimeMillis() + PATIENCE;
            while (homes == 0) {
                assertTrue(System.currentTimeMillis() < until, ready + " never came back to Home");
                Thread.sleep(20);
            }
            assertEquals(Powers.State.USED, game.powers().stateOf(ready.get(0)), ready + " didn't use it");
            used.add(Power.of(ready.get(0)));
        }
        assertEquals(EnumSet.allOf(Power.class), used);
    }

    @Test
    void theTeamsPlayATurn() throws Exception {
        watch(Extra.TEAMS);
        assertEquals(1, rolls);
    }

    @Test
    void theClockIsUsed() throws Exception {
        watch(Extra.TURN_BACK);
        assertFalse(hunt.hasClock(), "the bite was undone");
    }

    @Test
    void theFlightEndsOnHome() throws Exception {
        watch(Extra.FLIGHT);
    }

    @Test
    void theBoardRestsInTheWeather() throws Exception {
        long begun = System.nanoTime();
        watch(Extra.WEATHER);
        assertEquals(0, rolls);
        assertTrue((System.nanoTime() - begun) / 1e6 > 0.04 * GameScreen.WEATHER_MILLIS, "nobody could see it");
    }

    @Test
    void theGameGoesOnUnderTheXray() throws Exception {
        watch(Extra.XRAY);
        assertTrue(rolls > 0);
    }

    /** The turn is played in the old look, and before the end today's look is back. */
    @Test
    void theOldLookComesAndGoes() throws Exception {
        SwingUtilities.invokeAndWait(() -> show.open(Extra.OLD_LOOK));
        GameScreen screen = (GameScreen) shown;
        boolean old = false;
        boolean back = false;
        long until = System.currentTimeMillis() + PATIENCE;
        while (homes == 0) {
            assertTrue(System.currentTimeMillis() < until, "never came back to Home");
            old |= screen.isOldLook();
            back = old && !screen.isOldLook();
            Thread.sleep(5);
        }
        assertTrue(old);
        assertTrue(back);
    }

    @Test
    void theDiceAreThrownWithTheEventsOfAMouse() throws Exception {
        watch(Extra.THROW);
        assertEquals(1, rolls);
    }

    /** The page stays until somebody leaves it: it can be saved. */
    @Test
    void theMangaPageStays() throws Exception {
        SwingUtilities.invokeAndWait(() -> show.open(Extra.MANGA));
        assertInstanceOf(MangaScreen.class, shown);
        assertEquals(0, homes);
    }

    @Test
    void aBreakStopsTheGameAndEndsIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            show.open(Extra.THROW);
            game = show.game();
            Runnable goOn = shown.takeBreak();
            assertTrue(game.isPaused());
            goOn.run();
            assertFalse(game.isPaused());
            show.open(Extra.TURN_BACK);
            assertInstanceOf(HuntScreen.class, shown);
            HuntScreen screen = (HuntScreen) shown;
            boolean rested = screen.isResting();
            Runnable on = screen.takeBreak();
            assertFalse(screen.isResting());
            on.run();
            assertEquals(rested, screen.isResting());
        });
    }
}
