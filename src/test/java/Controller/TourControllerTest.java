package Controller;

import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import View.Screen;
import View.game.BoardLight;
import View.game.GameScreen;
import View.screens.TourScreen;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The tour can be started over at any moment, also while the next screen is still on its way. */
class TourControllerTest {
    private static final BoardLight LIGHT = new BoardLight() {
        @Override
        public void updateBackdrop() { }

        @Override
        public void focusBackdrop(PlayerColor color) { }
    };
    private final List<Screen> shown = new ArrayList<>();
    private final List<Runnable> arrived = new ArrayList<>();
    private final int[] homes = {0};
    private final TourController tour = new TourController(LIGHT, (screen, there) -> {
        shown.add(screen);
        arrived.add(there);
    }, () -> new QuestionDeck(() -> List.of(new Question(1, QuestionLevel.HARD, "Testing", "?",
            List.of("a", "b", "c", "d"), 2)), new Random(1)), () -> homes[0]++);

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    void theCardComesFirstAndThenTheGame() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            tour.open();
            tour.start(TourController.Wait.WATCH);
        });
        assertInstanceOf(TourScreen.class, shown.get(0));
        assertInstanceOf(GameScreen.class, shown.get(1));
        assertNull(shown.get(1).leaveWarning(), "nothing of the tour is kept, so nothing is said about it");
        assertEquals(0, homes[0]);
    }

    @Test
    void aScreenThatArrivesAfterTheResetStartsNothing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            tour.start(TourController.Wait.WATCH);
            tour.open();
            arrived.get(0).run();
            tour.start(TourController.Wait.PLAY);
        });
        assertEquals(3, shown.size());
        assertNotSame(shown.get(0), shown.get(2));
    }
}
