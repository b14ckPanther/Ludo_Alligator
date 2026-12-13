package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drawing questions in a game (P-QUE-1, P-QUE-2, A-QM-7). */
class QuestionDeckTest {

    private static Question question(int id, QuestionLevel level) {
        return new Question(id, level, "Topic", "Question number " + id + "?",
                List.of("A" + id, "B" + id, "C" + id, "D" + id), 0);
    }

    @Test
    void drawsOnlyTheAskedLevel() {
        QuestionDeck deck = new QuestionDeck(DefaultQuestions::all, new Random(1));
        for (int i = 0; i < 40; i++) {
            assertEquals(QuestionLevel.HARD, deck.draw(QuestionLevel.HARD).orElseThrow().level());
        }
    }

    @Test
    void noRepeatUntilTheLevelIsUsedUp() {
        QuestionDeck deck = new QuestionDeck(DefaultQuestions::all, new Random(3));
        Set<Integer> seen = new HashSet<>();
        int easy = (int) DefaultQuestions.all().stream().filter(q -> q.level() == QuestionLevel.EASY).count();
        for (int i = 0; i < easy; i++) {
            assertTrue(seen.add(deck.draw(QuestionLevel.EASY).orElseThrow().id()), "repeated before all were asked");
        }
        assertEquals(easy, deck.askedCount(QuestionLevel.EASY));
        // the next draw starts the level over
        deck.draw(QuestionLevel.EASY);
        assertEquals(1, deck.askedCount(QuestionLevel.EASY));
    }

    @Test
    void levelsAreCountedApart() {
        QuestionDeck deck = new QuestionDeck(DefaultQuestions::all, new Random(3));
        deck.draw(QuestionLevel.EASY);
        deck.draw(QuestionLevel.EASY);
        deck.draw(QuestionLevel.MEDIUM);
        assertEquals(2, deck.askedCount(QuestionLevel.EASY));
        assertEquals(1, deck.askedCount(QuestionLevel.MEDIUM));
        assertEquals(0, deck.askedCount(QuestionLevel.HARD));
    }

    @Test
    void emptyLevelGivesNothing() {
        QuestionDeck deck = new QuestionDeck(() -> List.of(question(1, QuestionLevel.EASY)), new Random(1));
        assertTrue(deck.draw(QuestionLevel.HARD).isEmpty());
    }

    @Test
    void readsTheBankAgainOnEveryDraw() {
        List<Question> bank = new ArrayList<>(List.of(question(1, QuestionLevel.MEDIUM)));
        QuestionDeck deck = new QuestionDeck(() -> bank, new Random(1));
        assertEquals(1, deck.draw(QuestionLevel.MEDIUM).orElseThrow().id());
        // the admin edits question 1 between two draws
        bank.set(0, new Question(1, QuestionLevel.MEDIUM, "Topic", "Changed text?", List.of("w", "x", "y", "z"), 2));
        assertEquals("Changed text?", deck.draw(QuestionLevel.MEDIUM).orElseThrow().text());
    }
}
