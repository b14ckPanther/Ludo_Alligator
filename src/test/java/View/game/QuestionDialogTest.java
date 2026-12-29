package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionLevel;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The question card: the 45 seconds and the right answer (P-QUE-3, P-QUE-4). */
class QuestionDialogTest {
    private static final Question QUESTION = new Question(1, QuestionLevel.MEDIUM, "Testing", "Which test comes first?",
            List.of("System", "Unit", "Acceptance", "Load"), 1);
    private final List<Integer> answers = new ArrayList<>();
    private QuestionDialog dialog;
    private Player player;
    private boolean effectsWereOn;

    @BeforeEach
    void ask() throws Exception {
        System.setProperty("java.awt.headless", "true");
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
        GameConfig config = GameConfig.builder().difficulty(Difficulty.MEDIUM)
                .seat("Aya", PlayerColor.RED).seat("Lama", PlayerColor.BLUE).build();
        player = new Game(config, BoardFactory.create(Difficulty.MEDIUM, new Random(1)), new Random(1)).players().get(0);
        SwingUtilities.invokeAndWait(() -> {
            dialog = new QuestionDialog(answers::add);
            dialog.ask(player, QUESTION);
        });
    }

    @AfterEach
    void close() throws Exception {
        SwingUtilities.invokeAndWait(dialog::close);
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    private static List<String> texts(Container in) {
        List<String> found = new ArrayList<>();
        for (Component c : in.getComponents()) {
            if (c instanceof JLabel label && c.isVisible()) {
                found.add(label.getText());
            } else if (c instanceof JTextComponent text && c.isVisible()) {
                found.add(text.getText());
            }
            if (c instanceof Container inside) {
                found.addAll(texts(inside));
            }
        }
        return found;
    }

    private long left() throws Exception {
        long[] seconds = new long[1];
        SwingUtilities.invokeAndWait(() -> seconds[0] = dialog.secondsLeft());
        return seconds[0];
    }

    @Test
    void theCountdownStartsAt45AndGoesDown() throws Exception {
        long first = left();
        assertTrue(first == 45 || first == 44, "starts at " + first);
        Thread.sleep(1200);
        assertTrue(left() < first, "it goes down");
        assertTrue(dialog.isAsking());
        assertEquals(List.of(), answers);
    }

    @Test
    void whenTheTimeIsUpItCountsAsNoAnswer() throws Exception {
        Field deadline = QuestionDialog.class.getDeclaredField("deadline");
        deadline.setAccessible(true);
        SwingUtilities.invokeAndWait(() -> {
            try {
                deadline.setLong(dialog, System.currentTimeMillis() - 1); // as if 45 seconds went by
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
        });
        long end = System.currentTimeMillis() + 5000;
        while (dialog.isAsking() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        SwingUtilities.invokeAndWait(() -> dialog.choose(1)); // too late
        assertEquals(List.of(-1), answers);
        SwingUtilities.invokeAndWait(() -> dialog.showResult(QUESTION, -1, false, () -> { }));
        assertTrue(texts(dialog).contains("Time is up."), texts(dialog).toString());
    }

    @Test
    void afterAWrongAnswerTheRightOneIsShown() throws Exception {
        assertFalse(String.join(" ", texts(dialog)).contains("right answer is"), "not before the answer");
        SwingUtilities.invokeAndWait(() -> {
            dialog.choose(2);
            dialog.showResult(QUESTION, 2, false, () -> { });
        });
        assertEquals(List.of(2), answers);
        List<String> texts = texts(dialog);
        assertTrue(texts.contains("Wrong answer."), texts.toString());
        assertTrue(texts.stream().anyMatch(t -> t.startsWith("The right answer is B: Unit.")), texts.toString());
    }

    @Test
    void aRightAnswerSaysSo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            dialog.choose(1);
            dialog.showResult(QUESTION, 1, true, () -> { });
        });
        assertTrue(texts(dialog).contains("Right answer!"), texts(dialog).toString());
    }

    @Test
    void aClickOnAnAnswerChoosesIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextComponent unit = answerText(dialog, "Unit");
            unit.dispatchEvent(new MouseEvent(unit, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 2, 2, 1, false,
                    MouseEvent.BUTTON1));
        });
        assertEquals(List.of(1), answers);
        assertFalse(dialog.isAsking());
    }

    private static JTextComponent answerText(Container in, String answer) {
        for (Component c : in.getComponents()) {
            if (c instanceof JTextComponent text && text.getText().equals(answer)) {
                return text;
            }
            JTextComponent inside = c instanceof Container more ? answerText(more, answer) : null;
            if (inside != null) {
                return inside;
            }
        }
        return null;
    }

    /** The letters of the question itself. */
    private float letters(String question, String answer) throws Exception {
        float[] size = new float[1];
        SwingUtilities.invokeAndWait(() -> {
            dialog.setSize(1120, 670);
            dialog.ask(player, new Question(2, QuestionLevel.HARD, "Testing", question,
                    List.of(answer + "a", answer + "b", answer + "c", answer + "d"), 0));
            size[0] = fontOf(dialog, question);
        });
        return size[0];
    }

    private static float fontOf(Container in, String text) {
        for (Component c : in.getComponents()) {
            float inside = c instanceof JTextComponent t && t.getText().equals(text) ? c.getFont().getSize2D()
                    : c instanceof Container more ? fontOf(more, text) : 0;
            if (inside > 0) {
                return inside;
            }
        }
        return 0;
    }

    @Test
    void theLongestQuestionGetsSmallerLettersSoContinueStaysInTheWindow() throws Exception {
        float normal = letters("Which test comes first?", "Unit test ");
        float longest = letters("W".repeat(160), "M".repeat(79));
        assertTrue(longest < normal, longest + " / " + normal);
        assertEquals(normal, letters("Which test comes first?", "Unit test "), "the next question is big again");
    }
}
