package View;

import org.junit.jupiter.api.Test;

import javax.swing.JPanel;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The film and the skip hint on it. */
class FilmScreenTest {
    private int repaints;

    @Test
    void whenTheHintChangesTheWholeFilmIsDrawnAgain() {
        SkipHint hint = new SkipHint(0);
        FilmScreen screen = new FilmScreen(new JPanel(), hint) {
            @Override
            public void repaint() {
                repaints++;
            }
        };
        screen.setSize(1920, 1080);
        repaints = 0;
        hint.tick(16_000_000L); // the hint starts to show
        assertTrue(repaints > 0, "only the hint's own place would show the next frame of the film");
    }
}
