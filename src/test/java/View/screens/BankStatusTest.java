package View.screens;

import Model.QuestionRepository;
import Model.QuestionLevel;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers on the admin area's level tiles and on the bank's bar. */
class BankStatusTest {

    private static BankStatus bank(int easy, int medium, int hard) {
        Map<QuestionLevel, Integer> counts = new EnumMap<>(QuestionLevel.class);
        counts.put(QuestionLevel.EASY, easy);
        counts.put(QuestionLevel.MEDIUM, medium);
        counts.put(QuestionLevel.HARD, hard);
        return BankStatus.of(counts);
    }

    @Test
    void usesTheMinimumOfTheQuestionFile() {
        assertEquals(QuestionRepository.MIN_QUESTIONS, bank(13, 14, 13).minimum());
    }

    @Test
    void theStartingBankIsTenAboveTheMinimum() {
        BankStatus bank = bank(13, 14, 13);
        assertEquals(40, bank.total());
        assertEquals(10, bank.spare());
        assertEquals("10 above the minimum of 30", bank.totalNote());
        assertEquals(1.0, bank.filled(), 1e-9);
        assertEquals(0.75, bank.minimumMark(), 1e-9);
    }

    @Test
    void atTheMinimumTheNoteSaysToAddFirst() {
        BankStatus bank = bank(10, 10, 10);
        assertEquals(0, bank.spare());
        assertTrue(bank.totalNote().startsWith("At the minimum of 30"), bank.totalNote());
        assertEquals(1.0, bank.filled(), 1e-9);
        assertEquals(1.0, bank.minimumMark(), 1e-9);
    }

    @Test
    void belowTheMinimumTheBarIsNotFull() {
        BankStatus bank = bank(5, 5, 5);
        assertEquals(-15, bank.spare());
        assertEquals("15 short of the minimum of 30", bank.totalNote());
        assertEquals(0.5, bank.filled(), 1e-9);
        assertEquals(1.0, bank.minimumMark(), 1e-9);
    }

    @Test
    void thePercentsAddUpToAHundred() {
        BankStatus bank = bank(13, 14, 13);
        // 32.5, 35 and 32.5: the percent left over goes to the easier of the two halves
        assertEquals(33, bank.percent(QuestionLevel.EASY));
        assertEquals(35, bank.percent(QuestionLevel.MEDIUM));
        assertEquals(32, bank.percent(QuestionLevel.HARD));
        for (int[] c : new int[][]{{1, 1, 1}, {7, 22, 1}, {10, 20, 3}, {31, 1, 1}, {2, 3, 1}}) {
            BankStatus b = bank(c[0], c[1], c[2]);
            int sum = 0;
            for (QuestionLevel level : QuestionLevel.values()) {
                sum += b.percent(level);
            }
            assertEquals(100, sum, c[0] + ", " + c[1] + ", " + c[2]);
        }
    }

    @Test
    void sharesAreTheLevelsPartOfTheBank() {
        BankStatus bank = bank(10, 20, 10);
        assertEquals(0.25, bank.share(QuestionLevel.EASY), 1e-9);
        assertEquals(0.5, bank.share(QuestionLevel.MEDIUM), 1e-9);
        assertEquals(50, bank.percent(QuestionLevel.MEDIUM));
        assertEquals("50% of the bank", bank.levelNote(QuestionLevel.MEDIUM));
    }

    @Test
    void aLevelWithTooFewQuestionsIsPointedOut() {
        BankStatus bank = bank(20, 19, 1);
        assertEquals(BankStatus.LevelState.LOW, bank.state(QuestionLevel.HARD));
        assertEquals("Needs 9 more", bank.levelNote(QuestionLevel.HARD));
        assertEquals(BankStatus.LevelState.FINE, bank.state(QuestionLevel.EASY));
        assertEquals("At the minimum of 10", bank(20, 10, 11).levelNote(QuestionLevel.MEDIUM));
    }

    @Test
    void anEmptyBankDoesNotDivideByZero() {
        BankStatus bank = bank(0, 0, 0);
        assertEquals(0, bank.total());
        assertEquals(0, bank.percent(QuestionLevel.EASY));
        assertEquals(0.0, bank.share(QuestionLevel.HARD), 1e-9);
        assertEquals(0.0, bank.filled(), 1e-9);
        assertEquals(BankStatus.LevelState.EMPTY, bank.state(QuestionLevel.MEDIUM));
        assertEquals("Empty. Add a question.", bank.levelNote(QuestionLevel.MEDIUM));
    }

    @Test
    void aLevelThatIsMissingCountsAsEmpty() {
        BankStatus bank = BankStatus.of(Map.of(QuestionLevel.EASY, 31));
        assertEquals(31, bank.total());
        assertEquals(0, bank.count(QuestionLevel.HARD));
        assertEquals(100, bank.percent(QuestionLevel.EASY));
    }
}
