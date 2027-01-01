package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.MultiplierDie;
import Model.Piece;
import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How fast the game answers and how long a move takes, with the limits from the SRS (PER-2). */
class ResponseTimeTest {
    /** A busy computer can make one try slow, so the best of a few counts. */
    private static final int TRIES = 5;

    private boolean effectsWereOn;
    private boolean motionWasReduced;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void fullMotion() {
        effectsWereOn = Sfx.get().effectsOn();
        motionWasReduced = Anim.reducedMotion();
        Sfx.get().setEffectsOn(false);
        Anim.setReducedMotion(false);
    }

    @AfterEach
    void back() {
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    private static Game game(Difficulty level) {
        GameConfig config = GameConfig.builder().difficulty(level)
                .seat("Lama", PlayerColor.RED, false).seat("Nour", PlayerColor.GREEN, false).build();
        Random random = new Random(3);
        return new Game(config, BoardFactory.create(level, random), random);
    }

    /** The most squares one roll can give: a six, times the highest second die less one. */
    private static int longestRoll(Difficulty level) {
        MultiplierDie die = level.diceStrategy().multiplier();
        return die.faces() > 1 ? 6 * (die.faces() - 1) : 6;
    }

    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void theLongestRollIsShownWithinThreeSeconds(Difficulty level) throws Exception {
        arrivesInTime(game(level), 0, longestRoll(level));
    }

    /** The same on a computer that needs a tenth of a second for every picture. */
    @Test
    void theLongestRollIsInTimeOnASlowComputer() throws Exception {
        AtomicBoolean slow = new AtomicBoolean(true);
        SwingUtilities.invokeLater(() -> keepBusy(slow));
        try {
            arrivesInTime(game(Difficulty.HARD), 0, longestRoll(Difficulty.HARD));
        } finally {
            slow.set(false);
        }
    }

    private static void keepBusy(AtomicBoolean slow) {
        if (slow.get()) {
            LockSupport.parkNanos(100_000_000);
            SwingUtilities.invokeLater(() -> keepBusy(slow));
        }
    }

    /** The surprise that brings a piece from its first squares to the finish. */
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void straightToTheFinishIsShownWithinThreeSeconds(Difficulty level) throws Exception {
        Game game = game(level);
        int finish = game.board().finishIndex();
        arrivesInTime(game, 1, finish);
        arrivesInTime(game, finish - 37, finish); // a little more than the longest roll
    }

    private static void arrivesInTime(Game game, int from, int to) throws Exception {
        Piece piece = game.players().get(0).pieces().get(0);
        BoardView[] view = new BoardView[1];
        SwingUtilities.invokeAndWait(() -> {
            view[0] = new BoardView(game);
            view[0].setSize(900, 800);
        });
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 3 && best > 3; i++) {
            CountDownLatch arrived = new CountDownLatch(1);
            long start = System.nanoTime();
            SwingUtilities.invokeAndWait(() -> view[0].animateMove(piece, from, to, arrived::countDown));
            assertTrue(arrived.await(20, TimeUnit.SECONDS), "the piece arrived");
            best = Math.min(best, (System.nanoTime() - start) / 1e9);
        }
        assertTrue(best <= 3, (to - from) + " squares took " + best + " s");
    }

    /** Space (roll) and K (board key), from the key to the new picture of the side panel. */
    @ParameterizedTest
    @ValueSource(strings = {"roll", "boardKey"})
    void aKeyIsAnsweredOnTheScreenWithinAFifthOfASecond(String key) throws Exception {
        double[] best = {Double.MAX_VALUE};
        SwingUtilities.invokeAndWait(() -> {
            GameScreen screen = new GameScreen(game(Difficulty.HARD), new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor color) { }
            }, new NoActions());
            screen.setSize(1280, 800);
            layOut(screen);
            JScrollPane side = sidePanel(screen);
            for (int i = 0; i < TRIES; i++) {
                screen.showPhase(); // the player may roll
                int[] before = paint(side);
                long start = System.nanoTime();
                screen.getActionMap().get(key).actionPerformed(null);
                layOut(screen);
                int[] after = paint(side);
                best[0] = Math.min(best[0], (System.nanoTime() - start) / 1e9);
                assertFalse(Arrays.equals(before, after), "the key changed the screen");
            }
            screen.onHide();
        });
        assertTrue(best[0] <= 0.2, "the answer took " + best[0] + " s");
    }

    private static JScrollPane sidePanel(Container part) {
        for (Component c : part.getComponents()) {
            if (c instanceof JScrollPane side) {
                return side;
            }
            JScrollPane inside = c instanceof Container more ? sidePanel(more) : null;
            if (inside != null) {
                return inside;
            }
        }
        return null;
    }

    private static void layOut(Container part) {
        part.doLayout();
        for (Component c : part.getComponents()) {
            if (c instanceof Container inside) {
                layOut(inside);
            }
        }
    }

    private static int[] paint(Component part) {
        BufferedImage picture = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        part.paint(g);
        g.dispose();
        return picture.getRGB(0, 0, picture.getWidth(), picture.getHeight(), null, 0, picture.getWidth());
    }

    /** The screen without a controller behind it: only what it shows by itself is tested here. */
    private static final class NoActions implements GameScreen.Actions {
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
    }
}
