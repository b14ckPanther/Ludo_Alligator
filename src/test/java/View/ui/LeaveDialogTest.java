package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When "Leave Ludo?" is asked and what it says. */
class LeaveDialogTest {
    private static final String NODE = "/ludo-test-leave";
    private String before;

    @BeforeEach
    void freshPlace() throws Exception {
        before = System.getProperty("ludo.prefs");
        System.setProperty("ludo.prefs", NODE);
        Preferences.userRoot().node(NODE).clear();
        Settings.reload();
        Words.forget();
    }

    @AfterEach
    void cleanUp() throws Exception {
        Preferences.userRoot().node(NODE).removeNode();
        if (before == null) {
            System.clearProperty("ludo.prefs");
        } else {
            System.setProperty("ludo.prefs", before);
        }
        Settings.reload();
        Words.forget();
    }

    @Test
    void itAsksUnlessTurnedOff() {
        assertTrue(LeaveDialog.asks(null));
        assertTrue(LeaveDialog.asks("true"));
        assertTrue(LeaveDialog.asks("yes"));
        assertFalse(LeaveDialog.asks("false"));
        assertFalse(LeaveDialog.asks(" FALSE "));
    }

    @Test
    void theTestsNeverWaitForAnAnswer() {
        // set in the pom, so closing a window in a test is never held up
        assertFalse(LeaveDialog.asks());
    }

    @Test
    void outsideAGameItOnlySaysTheGameCloses() {
        assertEquals("The game will close.", LeaveDialog.message(null));
        assertEquals("The game will close.", LeaveDialog.message("  "));
    }

    @Test
    void duringAGameItSaysTheGameIsNotSaved() {
        String text = LeaveDialog.message("This game is not finished and will not be saved.");
        assertTrue(text.startsWith("The game will close."));
        assertTrue(text.contains("will not be saved"));
    }

    @Test
    void itSpeaksTheLanguageThatIsChosenNow() {
        Settings.Language before = Settings.language();
        try {
            Settings.setLanguage(Settings.Language.ARABIC);
            LeaveDialog dialog = new LeaveDialog();
            String arabic = dialog.leaveButton().getText();
            Settings.setLanguage(Settings.Language.ENGLISH);
            dialog.open(null, () -> { });
            assertEquals("Leave", dialog.leaveButton().getText());
            assertEquals("Stay", dialog.stayButton().getText());
            assertEquals("Leave Ludo?", dialog.getAccessibleContext().getAccessibleName());
            assertEquals(1, dialog.getComponentCount());
            dialog.close();
            Settings.setLanguage(Settings.Language.ARABIC);
            dialog.open(null, () -> { });
            assertEquals(arabic, dialog.leaveButton().getText());
        } finally {
            Settings.setLanguage(before);
        }
    }

    @Test
    void theButtonsStillWorkAfterTheLanguageChanged() {
        Settings.Language before = Settings.language();
        try {
            LeaveDialog dialog = new LeaveDialog();
            Settings.setLanguage(Settings.Language.HEBREW);
            boolean[] left = {false};
            dialog.open(null, () -> left[0] = true);
            dialog.stayButton().press();
            assertFalse(dialog.isOpen());
            assertFalse(left[0]);
            dialog.open(null, () -> left[0] = true);
            dialog.leaveButton().press();
            assertTrue(left[0]);
        } finally {
            Settings.setLanguage(before);
        }
    }
}
