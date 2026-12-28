package View.game;

import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionLevel;
import View.ui.Anim;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The scene of the last duel: whose key is whose, the time, and how computers answer. */
class DuelSceneTest {
    private static final Question QUESTION = new Question(1, QuestionLevel.HARD, "Testing", "Which one?",
            List.of("a", "b", "c", "d"), 1);

    private final List<String> told = new ArrayList<>();
    private final Set<Player> out = new HashSet<>();
    private final Player left = new Player("Aya", PlayerColor.RED, false);
    private final Player right = new Player("Lama", PlayerColor.BLUE, false);
    private final Player computer = new Player("Bot", PlayerColor.GREEN, true);
    private boolean paused;
    private boolean effectsWereOn;
    private boolean motionWasReduced;
    private final DuelScene scene = new DuelScene(new DuelScene.Answers() {
        @Override
        public void answer(Player player, int chosen) {
            told.add(player.name() + " " + chosen);
            out.add(player);
            scene().answered(player, chosen, false);
        }

        @Override
        public void timeUp() {
            told.add("time");
        }
    }, () -> paused);

    private DuelScene scene() {
        return scene;
    }

    @BeforeEach
    void quiet() {
        effectsWereOn = Sfx.get().effectsOn();
        motionWasReduced = Anim.reducedMotion();
        Sfx.get().setEffectsOn(false);
        Anim.setReducedMotion(true);
        scene.setSize(1200, 800);
    }

    @AfterEach
    void back() throws Exception {
        SwingUtilities.invokeAndWait(scene::close);
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    private interface Step {
        void run();
    }

    private void on(Step step) throws Exception {
        SwingUtilities.invokeAndWait(step::run);
    }

    /** Opens it without the films; the time only passes when the test says so. */
    private void open(Player one, Player two) throws Exception {
        on(() -> {
            scene.open(one, two, QUESTION, p -> !out.contains(p), true, () -> told.add("ready"));
            paused = true; // the real clock stands still
            paint();
        });
        assertEquals(DuelScene.Stage.ASKING, scene.stage());
        assertEquals(List.of("ready"), told);
        told.clear();
    }

    private BufferedImage paint() {
        BufferedImage picture = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        scene.paintComponent(g);
        g.dispose();
        return picture;
    }

    private void press(int chosen, boolean rightKeys) {
        paused = false;
        scene.press(chosen, rightKeys);
        paused = true;
    }

    private void click(int x, int y) {
        paused = false;
        scene.dispatchEvent(new MouseEvent(scene, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false));
        paused = true;
    }

    @Test
    void everyPlayerHasTheOwnKeys() throws Exception {
        open(left, right);
        on(() -> {
            scene.pass(1);
            press(3, true);
            press(2, true);
            press(0, false);
        });
        assertEquals(List.of("Lama 3", "Aya 0"), told, "and everybody answers once");
    }

    @Test
    void aKeyThatIsStillHeldFromTheBoardIsNoAnswer() throws Exception {
        open(left, right);
        on(() -> press(1, false));
        assertEquals(List.of(), told);
        on(() -> {
            scene.pass(DuelScene.GRACE);
            press(1, false);
        });
        assertEquals(List.of("Aya 1"), told);
    }

    @Test
    void nobodyAnswersWhileTheGameIsPaused() throws Exception {
        open(left, right);
        on(() -> {
            scene.pass(1);
            scene.press(1, false);
        });
        assertEquals(List.of(), told);
    }

    @Test
    void theOnlyPersonCanUseBothKeys() throws Exception {
        open(computer, right);
        on(() -> {
            scene.pass(1);
            press(2, false);
        });
        assertEquals(List.of("Lama 2"), told);
    }

    @Test
    void theKeysOnTheCardCanBeClicked() throws Exception {
        open(left, right);
        on(() -> {
            scene.pass(1);
            Set<String> found = new HashSet<>();
            for (int y = 100; y < 700; y += 10) {
                for (int x = 300; x < 900; x += 10) {
                    out.clear();
                    told.clear();
                    click(x, y);
                    if (!told.isEmpty()) {
                        assertEquals(x < 600 ? "Aya" : "Lama", told.get(0).split(" ")[0]);
                        found.add(told.get(0));
                    }
                }
            }
            assertEquals(8, found.size(), "four keys for each of them: " + found);
        });
    }

    @Test
    void theTimeRunsOutOnce() throws Exception {
        open(left, right);
        on(() -> {
            scene.pass(19.5);
            assertEquals(1, scene.secondsLeft());
            assertEquals(List.of(), told);
            scene.pass(0.6);
        });
        assertEquals(0, scene.secondsLeft());
        assertEquals(List.of("time"), told);
    }

    @Test
    void aComputerAnswersAfterItsTimeAndOnlyOnce() throws Exception {
        open(left, computer);
        on(() -> {
            scene.computerWill(computer, 8000, 3);
            scene.computerWill(computer, 100, 1); // it already knows what it will say
            scene.pass(7.9);
            assertEquals(List.of(), told);
            scene.pass(0.2);
            scene.pass(5);
        });
        assertEquals(List.of("Bot 3"), told);
    }

    @Test
    void whenOnlyAComputerIsLeftNobodyWaitsLong() throws Exception {
        open(left, computer);
        on(() -> {
            scene.computerWill(computer, 12_000, 1);
            scene.pass(2);
            press(0, false);
            scene.pass(1.4);
            assertEquals(List.of("Aya 0"), told);
            scene.pass(0.2);
        });
        assertEquals(List.of("Aya 0", "Bot 1"), told);
    }

    @Test
    void theRightAnswerIsShownOnlyAtTheEnd() throws Exception {
        open(left, right);
        on(() -> {
            BufferedImage asking = paint();
            boolean[] closed = {false};
            scene.finish(left, () -> closed[0] = true);
            assertEquals(DuelScene.Stage.SHOWN, scene.stage());
            assertTrue(green(paint()) > green(asking) + 2000, "the plate is green");
            scene.skip();
            assertTrue(closed[0]);
            assertFalse(scene.isOpen());
        });
    }

    private static int green(BufferedImage picture) {
        int count = 0;
        for (int y = 200; y < 600; y++) {
            for (int x = 400; x < 800; x++) {
                int p = picture.getRGB(x, y);
                count += (p >> 8 & 255) > (p >> 16 & 255) + 12 && (p >> 8 & 255) > (p & 255) + 8 ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void aGameThatIsLeftHearsNothingMore() throws Exception {
        open(left, right);
        on(() -> {
            scene.finish(null, () -> told.add("done"));
            scene.close();
            scene.skip();
        });
        assertEquals(List.of(), told);
    }
}
