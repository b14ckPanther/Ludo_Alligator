package View.screens;

import Model.MultiplierDie;
import Model.QuestionLevel;
import Model.Surprise;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The guide says the same as the rules the game plays by (US-16). */
class GuideChapterTest {

    @Test
    void eightChaptersInTheOrderTheyAreRead() {
        List<String> titles = List.of(GuideChapter.values()).stream().map(GuideChapter::title).toList();
        assertEquals(List.of("The goal", "Your turn", "Capture and safe squares", "Double Blocks", "The levels",
                "Question squares", "Surprise squares", "Help while playing"), titles);
        assertEquals(1, GuideChapter.GOAL.number());
        assertEquals(8, GuideChapter.HELP.number());
    }

    @Test
    void everyChapterHasAHeadlineAndThreeShortSteps() {
        for (GuideChapter chapter : GuideChapter.values()) {
            assertFalse(chapter.headline().isBlank(), chapter + " headline");
            assertFalse(chapter.lead().isBlank(), chapter + " lead");
            assertTrue(chapter.shortTitle().length() <= 10, chapter + " label fits under its square");
            assertEquals(3, chapter.steps().size(), chapter + " steps");
            for (GuideChapter.Step step : chapter.steps()) {
                assertFalse(step.title().isBlank());
                assertTrue(step.text().length() <= 110, "a step is one or two lines: " + step.text());
            }
        }
    }

    @Test
    void spokenTextHasEveryStep() {
        for (GuideChapter chapter : GuideChapter.values()) {
            String spoken = chapter.spoken();
            assertTrue(spoken.startsWith(chapter.headline()));
            for (GuideChapter.Step step : chapter.steps()) {
                assertTrue(spoken.contains(step.title() + ": " + step.text()));
            }
        }
    }

    @Test
    void diceOfTheLevelsAreTheOnesOfTheModel() {
        String levels = GuideChapter.LEVELS.spoken();
        assertTrue(levels.contains(MultiplierDie.BOOST.label() + " die (1-" + MultiplierDie.BOOST.faces() + ")"));
        assertTrue(levels.contains(MultiplierDie.ULTRA_BOOST.label() + " die (1-" + MultiplierDie.ULTRA_BOOST.faces() + ")"));
        assertTrue(levels.contains("step x (second die - 1)"));
    }

    @Test
    void questionStepsAreTheOnesOfTheModel() {
        String questions = GuideChapter.QUESTIONS.spoken();
        assertTrue(questions.contains(QuestionLevel.EASY.steps() + ", " + QuestionLevel.MEDIUM.steps() + " or "
                + QuestionLevel.HARD.steps() + " squares forward"));
        assertTrue(questions.contains("45 seconds"));
    }

    @Test
    void allSixSurprisesAreNamed() {
        String surprises = GuideChapter.SURPRISES.spoken().toLowerCase();
        assertEquals(6, Surprise.values().length);
        assertTrue(surprises.contains("straight to the finish"));
        assertTrue(surprises.contains("push an opponent back"));
        assertTrue(surprises.contains("back to the castle"));
        assertTrue(surprises.contains(Surprise.BACK_STEPS + " squares back"));
        assertTrue(surprises.contains("lose your next turn"));
        assertTrue(surprises.contains("extra ultraboost roll"));
    }
}
