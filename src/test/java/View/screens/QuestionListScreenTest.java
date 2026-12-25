package View.screens;

import Model.Question;
import Model.QuestionLevel;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The question bank screen (A-QM-1, 2, 5, 6): counts, search, and the delete that asks twice. */
class QuestionListScreenTest {
    private static boolean effectsWereOn;
    private final List<Integer> deleted = new ArrayList<>();
    private final List<Question> edited = new ArrayList<>();
    private int added;
    private int back;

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

    /** A bank of {@code size} questions: the levels take turns, and question 5 is the only one about zebras. */
    private static List<Question> bank(int size) {
        List<Question> list = new ArrayList<>();
        QuestionLevel[] levels = QuestionLevel.values();
        for (int i = 1; i <= size; i++) {
            String text = i == 5 ? "How many stripes has a zebra?" : "Question number " + i + "?";
            list.add(new Question(i, levels[i % 3], i % 2 == 0 ? "Even" : "Odd", text,
                    List.of("a" + i, "b" + i, "c" + i, "d" + i), i % 4));
        }
        return list;
    }

    private QuestionListScreen screen(List<Question> questions) {
        return new QuestionListScreen(questions, () -> added++, edited::add, id -> {
            deleted.add(id);
            return null;
        }, () -> back++);
    }

    private static int rows(QuestionListScreen screen) {
        return Find.namesOf(screen, ".QuestionRow").size();
    }

    private static String status(QuestionListScreen screen) {
        return Find.namesOf(screen, ".QuestionStatus").get(0);
    }

    @Test
    void showsEveryQuestionAndTheCountOfEachLevel() {
        QuestionListScreen screen = screen(bank(33));
        assertEquals(33, rows(screen));
        assertEquals("Showing all 33 questions", status(screen));
        assertEquals(List.of("All questions: 33", "Easy: 11", "Medium: 11", "Hard: 11"),
                Find.namesOf(screen, ".QuestionCount"));
        assertEquals("Medium question: Question number 1?", Find.namesOf(screen, ".QuestionRow").get(0));
    }

    @Test
    void theSearchLeavesOnlyTheRowsThatMatch() {
        QuestionListScreen screen = screen(bank(33));
        Find.field(screen, "Search questions").setText("zebra");
        assertEquals(1, rows(screen));
        assertEquals("Showing 1 of 33 questions", status(screen));
        // the counts are of the whole bank, not of what is shown
        assertEquals("All questions: 33", Find.namesOf(screen, ".QuestionCount").get(0));
    }

    @Test
    void aSearchWithoutAMatchSaysSoAndCanBeCleared() {
        QuestionListScreen screen = screen(bank(33));
        Find.field(screen, "Search questions").setText("giraffe");
        assertEquals(0, rows(screen));
        assertEquals(List.of("No question matches. Try other words or another level."),
                Find.namesOf(screen, ".NoQuestions"));
        Find.press(screen, "Clear the search");
        assertEquals(33, rows(screen));
        assertEquals("", Find.field(screen, "Search questions").getText());
    }

    @Test
    void deleteAsksAgainInsideTheRowBeforeAnythingIsDeleted() {
        QuestionListScreen screen = screen(bank(33));
        Find.press(screen, "Delete", 4);
        assertTrue(deleted.isEmpty());
        assertTrue(Find.buttons(screen).contains("Yes, delete"));
        assertTrue(Find.buttons(screen).contains("Keep it"));
        Find.press(screen, "Yes, delete");
        assertEquals(List.of(5), deleted);
        assertEquals(32, rows(screen));
        assertEquals("Showing all 32 questions   \u00b7   Question #5 deleted", status(screen));
        assertEquals("Hard: 10", Find.namesOf(screen, ".QuestionCount").get(3));
        assertFalse(Find.buttons(screen).contains("Yes, delete"));
    }

    @Test
    void keepItAndEscBothTakeTheQuestionBack() {
        QuestionListScreen screen = screen(bank(33));
        Find.press(screen, "Delete", 0);
        Find.press(screen, "Keep it");
        assertFalse(Find.buttons(screen).contains("Yes, delete"));
        Find.press(screen, "Delete", 0);
        Find.act(screen, "back");
        assertFalse(Find.buttons(screen).contains("Yes, delete"));
        assertEquals(0, back);
        assertTrue(deleted.isEmpty());
        assertEquals(33, rows(screen));
        // with no row asking, Esc goes back
        Find.act(screen, "back");
        assertEquals(1, back);
    }

    @Test
    void onlyOneRowAsksAtATime() {
        QuestionListScreen screen = screen(bank(33));
        Find.press(screen, "Delete", 0);
        Find.press(screen, "Delete", 0); // the first row has no Delete button now: this is the second row
        assertEquals(1, Find.buttons(screen).stream().filter("Yes, delete"::equals).count());
        Find.press(screen, "Yes, delete");
        assertEquals(List.of(2), deleted);
    }

    @Test
    void aBankAtItsMinimumRefusesWithoutAsking() {
        QuestionListScreen screen = screen(bank(30));
        Find.press(screen, "Delete", 0);
        assertFalse(Find.buttons(screen).contains("Yes, delete"));
        assertTrue(deleted.isEmpty());
        assertEquals(30, rows(screen));
    }

    @Test
    void editNewQuestionAndBackCallTheController() {
        List<Question> bank = bank(33);
        QuestionListScreen screen = screen(bank);
        Find.press(screen, "Edit", 2);
        assertEquals(List.of(bank.get(2)), edited);
        Find.press(screen, "New question");
        assertEquals(1, added);
        Find.press(screen, "Back");
        assertEquals(1, back);
    }

    @Test
    void theNoticeStandsNextToTheCountOnce() {
        QuestionListScreen screen = screen(bank(33)).withNotice("Question #34 added");
        assertEquals("Showing all 33 questions   \u00b7   Question #34 added", status(screen));
        Find.field(screen, "Search questions").setText("zebra");
        assertEquals("Showing 1 of 33 questions", status(screen));
    }
}
