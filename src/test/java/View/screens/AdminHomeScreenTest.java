package View.screens;

import Model.QuestionLevel;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The admin area: its greeting, the session time under the card, and where its buttons and the Q key lead. */
class AdminHomeScreenTest {
    private static boolean effectsWereOn;
    private int questions;
    private int password;
    private int signOut;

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

    private AdminHomeScreen screen(long millisLeft) {
        return new AdminHomeScreen("lama", Map.of(QuestionLevel.EASY, 14, QuestionLevel.MEDIUM, 13,
                QuestionLevel.HARD, 13), () -> millisLeft, () -> questions++, () -> password++, () -> signOut++);
    }

    @Test
    void theGreetingFollowsTheHour() {
        assertEquals("Good evening", AdminHomeScreen.greeting(0));
        assertEquals("Good evening", AdminHomeScreen.greeting(4));
        assertEquals("Good morning", AdminHomeScreen.greeting(5));
        assertEquals("Good morning", AdminHomeScreen.greeting(11));
        assertEquals("Good afternoon", AdminHomeScreen.greeting(12));
        assertEquals("Good afternoon", AdminHomeScreen.greeting(17));
        assertEquals("Good evening", AdminHomeScreen.greeting(18));
        assertEquals("Good evening", AdminHomeScreen.greeting(23));
    }

    @Test
    void theSessionTimeIsRoundedUpToWholeSeconds() {
        assertEquals("10:00", AdminHomeScreen.timeLeft(600_000));
        assertEquals("10:00", AdminHomeScreen.timeLeft(599_001));
        assertEquals("09:59", AdminHomeScreen.timeLeft(599_000));
        assertEquals("00:01", AdminHomeScreen.timeLeft(1));
        assertEquals("00:00", AdminHomeScreen.timeLeft(0));
        assertEquals("00:00", AdminHomeScreen.timeLeft(-50));
    }

    @Test
    void theLineUnderTheCardShowsTheTimeTheSessionHasLeft() {
        String hint = Find.all(screen(125_000), HintPill.class).get(0).getAccessibleContext().getAccessibleName();
        assertTrue(hint.contains("02:05"), hint);
    }

    @Test
    void theTilesTellTheCountsAndTheBankItsMinimum() {
        AdminHomeScreen screen = screen(600_000);
        assertEquals("Easy: 14 questions. 35% of the bank", Find.namesOf(screen, "$LevelTile").get(0));
        assertEquals("Question bank: 40 questions. 10 above the minimum of 30",
                Find.namesOf(screen, "$BankBar").get(0));
    }

    @Test
    void theButtonsAndTheQKeyLeadWhereTheySay() {
        AdminHomeScreen screen = screen(600_000);
        Find.press(screen, "Questions");
        Find.act(screen, "questions");
        assertEquals(2, questions);
        Find.press(screen, "Change password");
        assertEquals(1, password);
        assertEquals(0, signOut);
    }

    @Test
    void signOutIsThereTwiceAndEscDoesNotSignOut() {
        AdminHomeScreen screen = screen(600_000);
        assertEquals(2, Find.buttons(screen).stream().filter("Sign out"::equals).count());
        Find.press(screen, "Sign out", 0);
        Find.press(screen, "Sign out", 1);
        assertEquals(2, signOut);
        assertNull(screen.getActionMap().get("back"));
    }

    @Test
    void anAdminScreenKeepsItsPlaceOnlyAfterAnotherOne() {
        AdminHomeScreen screen = screen(600_000);
        assertTrue(screen.keepsPlaceAfter(screen(600_000)));
        assertTrue(screen.coversBackdrop());
        assertFalse(screen.keepsPlaceAfter(new HowToPlayScreen(() -> { }, () -> { })));
    }
}
