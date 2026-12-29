package View.ui;

import View.ui.ArrowKeys.Way;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The arrow keys go to the button that lies in their direction. */
class ArrowKeysTest {
    /** Two rows: a wide bar on top, two buttons side by side under it, one more far below. */
    private static final Rectangle BAR = new Rectangle(0, 0, 300, 40);
    private static final Rectangle LEFT = new Rectangle(0, 60, 140, 40);
    private static final Rectangle RIGHT = new Rectangle(160, 60, 140, 40);
    private static final Rectangle BELOW = new Rectangle(0, 200, 140, 40);
    private static final List<Rectangle> PLACES = List.of(BAR, LEFT, RIGHT, BELOW);

    private static int from(Rectangle place, Way way) {
        return ArrowKeys.nearest(place, PLACES, way);
    }

    @Test
    void theyGoToTheNeighbour() {
        assertEquals(2, from(LEFT, Way.RIGHT));
        assertEquals(1, from(RIGHT, Way.LEFT));
        assertEquals(0, from(RIGHT, Way.UP));
        assertEquals(3, from(LEFT, Way.DOWN));
    }

    @Test
    void theyStopAtTheEdge() {
        assertEquals(-1, from(BAR, Way.UP));
        assertEquals(-1, from(LEFT, Way.LEFT));
        assertEquals(-1, from(RIGHT, Way.RIGHT));
        assertEquals(-1, from(BELOW, Way.DOWN));
    }

    @Test
    void straightAheadComesBeforeTheSide() {
        List<Rectangle> menu = List.of(new Rectangle(0, 0, 100, 40), new Rectangle(400, 50, 100, 40), new Rectangle(0, 120, 100, 40));
        assertEquals(2, ArrowKeys.nearest(menu.get(0), menu, Way.DOWN));
    }

    @Test
    void aTextFieldKeepsTheArrowsThatMoveItsCursor() throws Exception {
        // the look the game sets when it starts; on a Mac the fields of the system take the arrow down for themselves
        javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getCrossPlatformLookAndFeelClassName());
        assertTrue(ArrowKeys.keeps(new JTextField(), Way.LEFT));
        assertFalse(ArrowKeys.keeps(new JTextField(), Way.DOWN));
        assertTrue(ArrowKeys.keeps(new JTextArea(), Way.DOWN));
    }

    @Test
    void aVolumeBarIsChangedSidewaysAndLeftUpwards() {
        VolumeSlider bar = new VolumeSlider(Icons.Icon.SOUND, "Effects", 0.5f, v -> { });
        assertTrue(ArrowKeys.keeps(bar, Way.RIGHT));
        assertFalse(ArrowKeys.keeps(bar, Way.UP));
    }

    @Test
    void aScreenKeepsItsOwnArrowsButNotUnderAnOpenCard() {
        JPanel screen = new JPanel();
        screen.getInputMap(JPanel.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("LEFT"), "before");
        JPanel card = new JPanel();
        GameButton button = new GameButton("Resume", GameButton.Variant.PRIMARY);
        card.add(button);
        screen.add(card);
        assertTrue(ArrowKeys.keeps(button, Way.LEFT));
        card.setFocusCycleRoot(true);
        assertFalse(ArrowKeys.keeps(button, Way.LEFT));
    }

    @Test
    void otherKeysAreNotArrows() {
        assertNull(Way.of(KeyEvent.VK_SPACE));
    }
}
