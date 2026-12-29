package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;

/** What the game says when something typed is refused, in Hebrew and Arabic. */
class ProblemWordsTest {
    private static final List<String> PROBLEMS = List.of("Every player needs a name", "The alligator needs a name",
            "A name can only have letters", "This doesn't look like a name", "A name can have at most 16 characters",
            "Two players can't have the same name", "The password can have at most 64 characters", "The question needs a topic",
            "The topic needs letters", "The topic can have at most 40 characters", "The question text can't be empty",
            "The question can have at most 160 characters", "Write a whole question", "Question #7 already asks this",
            "The bank is full: 1000 questions", "The bank needs at least 30 questions. Add a question before deleting one.",
            "Easy needs at least 10 questions. Add one to it first.", "Medium needs at least 10 questions. Add one to it first.",
            "Hard needs at least 10 questions. Add one to it first.", "Answer B can't be empty", "Answer B is the same as another answer",
            "Answer B can have at most 80 characters", "Answer B needs letters or numbers", "At the minimum of 10",
            "Needs 3 more");
    private final Settings.Language before = Settings.language();

    @AfterEach
    void languageBack() {
        Settings.setLanguage(before);
    }

    @ParameterizedTest
    @EnumSource(value = Settings.Language.class, names = {"HEBREW", "ARABIC"})
    void everyProblemIsTranslated(Settings.Language language) {
        Settings.setLanguage(language);
        for (String problem : PROBLEMS) {
            assertFalse(Words.say(problem).matches(".*[A-Za-z]{2,}.*"), problem + " -> " + Words.say(problem));
        }
    }
}
