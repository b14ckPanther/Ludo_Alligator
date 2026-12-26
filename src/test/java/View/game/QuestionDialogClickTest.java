package View.game;

import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionLevel;
import org.junit.jupiter.api.Test;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** An answer counts when the button goes down, also if the mouse slides before it goes up again. */
class QuestionDialogClickTest {
    private static Component answer(Container in, String text) {
        for (Component c : in.getComponents()) {
            if (c instanceof JTextArea area && area.getText().equals(text)) {
                return c;
            }
            Component deeper = c instanceof Container box ? answer(box, text) : null;
            if (deeper != null) {
                return deeper;
            }
        }
        return null;
    }

    @Test
    void pressingIsEnoughAndCountsOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Integer> answers = new ArrayList<>();
            QuestionDialog dialog = new QuestionDialog(answers::add);
            dialog.ask(new Player("Nour", PlayerColor.RED, false), new Question(1, QuestionLevel.EASY, "Testing",
                    "Which?", List.of("one", "two", "three", "four"), 0));
            Component row = answer(dialog, "three");
            for (int i = 0; i < 2; i++) {
                row.dispatchEvent(new MouseEvent(row, MouseEvent.MOUSE_PRESSED, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
            }
            assertEquals(List.of(2), answers);
            dialog.close();
        });
    }
}
