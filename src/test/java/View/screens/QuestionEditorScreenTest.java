package View.screens;

import Model.Question;
import Model.QuestionLevel;
import View.ui.IconField;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JTextField;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The question form (A-QM-3, A-QM-4): what is saved, and what happens when a field is not valid. */
class QuestionEditorScreenTest {
    private static boolean effectsWereOn;
    private final List<Question> saved = new ArrayList<>();
    private int back;
    private String refusal;

    @BeforeAll
    static void quiet() {
        System.setProperty("java.awt.headless", "true");
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
    }

    @AfterAll
    static void soundBack() {
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    private QuestionEditorScreen screen(Question question) {
        return new QuestionEditorScreen(question, q -> {
            if (refusal == null) {
                saved.add(q);
            }
            return refusal;
        }, () -> back++);
    }

    private static void fill(QuestionEditorScreen screen, String topic, String text, String... answers) {
        Find.field(screen, "Topic").setText(topic);
        Find.field(screen, "Question text").setText(text);
        for (int i = 0; i < answers.length; i++) {
            Find.field(screen, "Answer " + Question.letter(i)).setText(answers[i]);
        }
    }

    private static String message(QuestionEditorScreen screen) {
        return Find.all(screen, Note.class).get(0).text();
    }

    /** The box around a field, which carries the red border. */
    private static IconField box(QuestionEditorScreen screen, String name) {
        return (IconField) Find.field(screen, name).getParent();
    }

    private static JComponent pick(QuestionEditorScreen screen, char letter) {
        for (JComponent c : Find.all(screen, JComponent.class)) {
            String name = Find.nameOf(c);
            if (name != null && name.startsWith("Right answer: " + letter)) {
                return c;
            }
        }
        throw new AssertionError("no button for answer " + letter);
    }

    @Test
    void anEmptyFormIsNotSavedAndNamesTheFirstProblem() {
        QuestionEditorScreen screen = screen(null);
        Find.press(screen, "Add question");
        assertTrue(saved.isEmpty());
        assertEquals("The question needs a topic", message(screen));
        assertTrue(box(screen, "Topic").hasError());
        assertFalse(box(screen, "Answer A").hasError());
    }

    @Test
    void theEmptyAnswerIsMarkedAndTheRestStaysTyped() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Product Owner", "", "Tester", "Customer");
        Find.press(screen, "Add question");
        assertTrue(saved.isEmpty());
        assertEquals("Answer B can't be empty", message(screen));
        assertTrue(box(screen, "Answer B").hasError());
        assertFalse(box(screen, "Answer A").hasError());
        assertFalse(box(screen, "Topic").hasError());
        assertEquals("Scrum", Find.field(screen, "Topic").getText());
        assertEquals("Who owns the backlog?", Find.field(screen, "Question text").getText());
        assertEquals("Product Owner", Find.field(screen, "Answer A").getText());
        assertEquals("Customer", Find.field(screen, "Answer D").getText());
    }

    @Test
    void typingInTheMarkedFieldTakesTheRedBorderAway() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Product Owner", "", "Tester", "Customer");
        Find.press(screen, "Add question");
        Find.field(screen, "Answer B").setText("Scrum Master");
        assertFalse(box(screen, "Answer B").hasError());
        Find.press(screen, "Add question");
        assertEquals(1, saved.size());
    }

    @Test
    void aNewQuestionIsSavedWithoutAnIdAndWithTheFirstAnswerRight() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Product Owner", "Scrum Master", "Tester", "Customer");
        Find.press(screen, "Add question");
        assertEquals(1, saved.size());
        Question q = saved.get(0);
        assertEquals(0, q.id());
        assertEquals(QuestionLevel.EASY, q.level());
        assertEquals("Scrum", q.topic());
        assertEquals(List.of("Product Owner", "Scrum Master", "Tester", "Customer"), q.answers());
        assertEquals(0, q.correctIndex());
    }

    @Test
    void theRoundButtonPicksTheRightAnswer() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Tester", "Customer", "Product Owner", "Scrum Master");
        Find.act(pick(screen, 'C'), "SPACE");
        assertTrue(pick(screen, 'C').getAccessibleContext().getAccessibleName().endsWith(", selected"));
        assertTrue(pick(screen, 'A').getAccessibleContext().getAccessibleName().endsWith("not selected"));
        Find.press(screen, "Add question");
        assertEquals(2, saved.get(0).correctIndex());
    }

    @Test
    void theArrowKeysMoveTheRightAnswerAndStopAtTheEnds() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Tester", "Product Owner", "Customer", "Scrum Master");
        Find.act(pick(screen, 'A'), "UP");
        assertTrue(pick(screen, 'A').getAccessibleContext().getAccessibleName().endsWith(", selected"));
        Find.act(pick(screen, 'A'), "DOWN");
        assertTrue(pick(screen, 'B').getAccessibleContext().getAccessibleName().endsWith(", selected"));
        Find.act(pick(screen, 'D'), "DOWN");
        assertTrue(pick(screen, 'D').getAccessibleContext().getAccessibleName().endsWith(", selected"));
        Find.act(pick(screen, 'D'), "UP");
        Find.act(pick(screen, 'C'), "UP");
        Find.press(screen, "Add question");
        assertEquals(1, saved.get(0).correctIndex());
    }

    @Test
    void editingShowsTheQuestionAndKeepsItsId() {
        Question old = new Question(17, QuestionLevel.HARD, "UML", "What is an actor?",
                List.of("A class", "A user role", "A package", "A note"), 1);
        QuestionEditorScreen screen = screen(old);
        assertEquals("UML", Find.field(screen, "Topic").getText());
        assertEquals("What is an actor?", Find.field(screen, "Question text").getText());
        assertEquals("A user role", Find.field(screen, "Answer B").getText());
        assertTrue(pick(screen, 'B').getAccessibleContext().getAccessibleName().endsWith(", selected"));
        Find.field(screen, "Answer D").setText("A comment");
        Find.press(screen, "Save changes");
        Question q = saved.get(0);
        assertEquals(17, q.id());
        assertEquals(QuestionLevel.HARD, q.level());
        assertEquals(1, q.correctIndex());
        assertEquals("A comment", q.answers().get(3));
    }

    @Test
    void enterInTheLastAnswerAndTheSaveKeyBothSave() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Product Owner", "Scrum Master", "Tester", "Customer");
        ((JTextField) Find.field(screen, "Answer D")).postActionEvent();
        assertEquals(1, saved.size());
        Find.act(screen, "save");
        assertEquals(2, saved.size());
    }

    @Test
    void whatTheBankSaysWhenItRefusesIsShown() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Product Owner", "Scrum Master", "Tester", "Customer");
        refusal = "Your admin session has ended. Please sign in again.";
        Find.press(screen, "Add question");
        assertTrue(saved.isEmpty());
        assertEquals(refusal, message(screen));
        assertEquals("Product Owner", Find.field(screen, "Answer A").getText());
    }

    @Test
    void cancelBackAndEscAllGoBackWithoutSaving() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "Scrum", "Who owns the backlog?", "Product Owner", "Scrum Master", "Tester", "Customer");
        Find.press(screen, "Cancel");
        Find.press(screen, "Back");
        Find.act(screen, "back");
        assertEquals(3, back);
        assertTrue(saved.isEmpty());
    }

    @Test
    void everyFieldStopsAtItsLongestLengthAndSaysSo() {
        QuestionEditorScreen screen = screen(null);
        fill(screen, "t".repeat(99), "q".repeat(999), "a".repeat(99), "b", "c", "d");
        assertEquals(40, Find.field(screen, "Topic").getText().length());
        assertEquals(160, Find.field(screen, "Question text").getText().length());
        assertEquals(80, Find.field(screen, "Answer A").getText().length());
        assertEquals("Answer A can have at most 80 characters", message(screen));
        assertTrue(box(screen, "Answer A").hasError());
    }
}
