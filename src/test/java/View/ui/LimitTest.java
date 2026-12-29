package View.ui;

import Model.PlayerName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What a field takes while it is typed or pasted. */
class LimitTest {
    private final JTextField field = new JTextField();
    private final List<Boolean> refused = new ArrayList<>();

    @BeforeEach
    void name() {
        Limit.put(field, PlayerName.MAX_LENGTH, PlayerName::takes, refused::add);
    }

    private void type(String keys) {
        // on the thread of the window, because only there the cursor goes along
        try {
            SwingUtilities.invokeAndWait(() -> {
                for (char c : keys.toCharArray()) {
                    field.replaceSelection(String.valueOf(c));
                }
            });
        } catch (InterruptedException | java.lang.reflect.InvocationTargetException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void lettersStopAtSixteen() {
        type("abcdefghijklmnopqrst");
        assertEquals("abcdefghijklmnop", field.getText());
        assertEquals(List.of(true, true, true, true), refused);
    }

    @Test
    void signsAndDigitsAreLeftOut() {
        type("Ay;1a");
        assertEquals("Aya", field.getText());
        assertEquals(List.of(false, false), refused);
    }

    @Test
    void aPasteKeepsWhatFits() {
        field.replaceSelection("  12Nour;;  Alden 99 and a very long rest");
        assertEquals("Nour Alden and a", field.getText());
        assertEquals(List.of(true), refused);
    }

    @Test
    void aHugePasteIsAnsweredAtOnce() {
        field.replaceSelection(";".repeat(2_000_000));
        assertEquals("", field.getText());
    }

    @Test
    void theNumberOfAPlayerCanBeChanged() {
        field.setText("Player 1");
        field.select(7, 8);
        type("3");
        assertEquals("Player 3", field.getText());
        assertEquals(List.of(), refused);
    }

    @Test
    void aFullFieldStillTakesWhatReplacesTheSelection() {
        type("abcdefghijklmnop");
        field.select(0, 3);
        type("xyz");
        assertEquals("xyzdefghijklmnop", field.getText());
        assertEquals(List.of(), refused);
    }

    @Test
    void plainTextHasNoInvisibleSigns() {
        JTextField plain = new JTextField();
        Limit.put(plain, 5, Limit::plain, refused::add);
        plain.setText("a\u202Eb\u0000c");
        assertEquals("abc", plain.getText());
        plain.setText("1234\uD83D\uDC0A");
        assertEquals("1234", plain.getText(), "no half of a sign");
    }
}
