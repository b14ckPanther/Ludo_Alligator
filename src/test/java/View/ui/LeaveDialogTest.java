package View.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When "Leave Ludo?" is asked and what it says. */
class LeaveDialogTest {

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
}
