package View;

import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/** The second half of a double click doesn't reach the new screen. */
class ClickGuardTest {

    @Test
    void itTakesTheClicksOnlyForAMoment() throws Exception {
        JLayeredPane window = new JLayeredPane();
        JButton button = new JButton();
        SwingUtilities.invokeAndWait(() -> {
            window.setSize(400, 300);
            button.setBounds(0, 0, 400, 300);
            window.add(button);
            ClickGuard.over(window);
            assertInstanceOf(ClickGuard.class, window.findComponentAt(50, 50));
        });
        Thread.sleep(ClickGuard.MILLIS + 300);
        SwingUtilities.invokeAndWait(() -> assertSame(button, window.findComponentAt(50, 50)));
    }
}
