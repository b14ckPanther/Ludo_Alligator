package View.game;

import Model.GameConfig;
import Model.Hunt;
import Model.HuntPhase;
import Model.Piece;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import View.ui.Settings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DieEscapeTest {
    private final AtomicInteger done = new AtomicInteger();

    @AfterEach
    void putTheOptionBack() {
        Settings.set(Settings.Flag.DESKTOP, true);
    }

    private static DieEscape scene() {
        DieEscape scene = new DieEscape(AlligatorModel.load());
        scene.setSize(1280, 800);
        return scene;
    }

    @Test
    void everySoundIsThere() {
        for (String clip : DieEscape.CLIPS) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }

    @Test
    void turnedOffTheRollGoesOnAtOnce() throws Exception {
        Settings.set(Settings.Flag.DESKTOP, false);
        SwingUtilities.invokeAndWait(() -> {
            DieEscape scene = scene();
            scene.play(() -> new Point(1000, 400), done::incrementAndGet);
            assertEquals(1, done.get());
            assertFalse(scene.isOpen());
        });
    }

    @Test
    void skippingGoesOnWithTheRollOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DieEscape scene = scene();
            scene.play(() -> new Point(1000, 400), done::incrementAndGet);
            assertTrue(scene.isOpen());
            scene.skip();
            scene.skip();
            assertEquals(1, done.get());
            assertFalse(scene.isOpen());
            assertFalse(scene.isVisible());
        });
    }

    @Test
    void leavingTheScreenForgetsTheRoll() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DieEscape scene = scene();
            scene.play(() -> new Point(1000, 400), done::incrementAndGet);
            scene.close();
            assertFalse(scene.isOpen());
            assertEquals(0, done.get());
        });
    }

    /** Same dice with and without the scene: it takes nothing from the luck of the hunt. */
    @Test
    void theRolledNumberIsTheSame() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Hunt plain = hunt();
            Hunt shown = hunt();
            HuntScreen screen = new HuntScreen(shown, LIGHT, NOTHING);
            screen.setSize(1280, 800);
            screen.doLayout();
            plain.start();
            shown.start();
            for (int turn = 0; turn < 8 && plain.phase() == HuntPhase.ROLL; turn++) {
                screen.escapeNext();
                plain.roll();
                shown.roll();
                assertEquals(plain.die(), shown.die());
                plain.move(plain.movable().get(0));
                shown.move(shown.movable().get(0));
                if (plain.phase() == HuntPhase.ANSWER) {
                    plain.answer(0);
                    shown.answer(0);
                }
            }
            screen.onHide();
            assertFalse(find(screen, DieEscape.class).isOpen());
        });
    }

    private static <T> T find(Container in, Class<T> type) {
        for (Component c : in.getComponents()) {
            if (type.isInstance(c)) {
                return type.cast(c);
            }
            T inside = c instanceof Container box ? find(box, type) : null;
            if (inside != null) {
                return inside;
            }
        }
        return null;
    }

    private static Hunt hunt() {
        Random random = new Random(11);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        return new Hunt(Arrays.stream(PlayerColor.values()).map(c -> new GameConfig.Seat(c.name(), c)).toList(),
                new QuestionDeck(() -> bank, random), random);
    }

    private static final BoardLight LIGHT = new BoardLight() {
        @Override
        public void updateBackdrop() { }

        @Override
        public void focusBackdrop(PlayerColor color) { }
    };

    private static final HuntScreen.Actions NOTHING = new HuntScreen.Actions() {
        @Override
        public void roll() { }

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

        @Override
        public void again() { }
    };
}
