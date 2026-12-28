package View.game;

import Model.Difficulty;
import View.ui.Settings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.geom.Rectangle2D;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The opening flight: every board has one, it is shown once on each, and the game always goes on after it. */
class FlightTest {
    private static final Rectangle2D.Double BOARD = new Rectangle2D.Double(0, 20, 1200, 750);
    private final AtomicInteger done = new AtomicInteger();
    private final Flight flight = new Flight((w, h) -> BOARD);

    @BeforeEach
    void asJustOpened() {
        Flight.again();
        Settings.set(Settings.Flag.FLIGHT, true);
        Settings.set(Settings.Flag.SCENES, true);
    }

    @AfterEach
    void backOn() {
        flight.close();
        asJustOpened();
    }

    private boolean play() {
        return flight.play(Settings.Board.COURTYARD, 15, done::incrementAndGet);
    }

    @Test
    void everyTableHasAFlightForEveryLevel() throws IOException {
        for (Settings.Board look : Settings.Board.values()) {
            for (Difficulty level : Difficulty.values()) {
                String path = Flight.path(look, level.gridSize());
                try (var file = getClass().getResourceAsStream(path)) {
                    assertNotNull(file, path);
                    DataInputStream in = new DataInputStream(file);
                    double seconds = 1.0 / in.readInt() * in.readInt();
                    assertEquals(4.5, seconds, 0.1, path);
                }
            }
        }
    }

    @Test
    void itsSoundIsThere() {
        assertNotNull(getClass().getResource("/sounds/" + Flight.CLIP + ".wav"));
    }

    @Test
    void theSameBoardShowsItOnlyOnce() {
        assertTrue(play());
        flight.skip();
        assertFalse(play());
        assertEquals(1, done.get());
    }

    @Test
    void anotherTableOrLevelHasItsOwnFlight() {
        for (Settings.Board look : Settings.Board.values()) {
            for (Difficulty level : Difficulty.values()) {
                assertTrue(flight.play(look, level.gridSize(), done::incrementAndGet), look + " " + level);
                flight.skip();
            }
        }
        assertEquals(9, done.get());
        assertFalse(play(), "the first one again");
    }

    @Test
    void skippingGoesOnWithTheGameOnce() {
        play();
        assertTrue(flight.isOpen());
        flight.skip();
        flight.skip();
        assertEquals(1, done.get());
        assertFalse(flight.isOpen());
        assertFalse(flight.isVisible());
    }

    @Test
    void leavingTheGameForgetsWhatComesAfterIt() {
        play();
        flight.close();
        flight.skip();
        assertEquals(0, done.get());
    }

    @Test
    void theOptionsTurnItOff() {
        Settings.set(Settings.Flag.FLIGHT, false);
        assertFalse(play());
        Settings.set(Settings.Flag.FLIGHT, true);
        Settings.set(Settings.Flag.SCENES, false);
        assertFalse(play());
        assertFalse(flight.isOpen());
        Settings.set(Settings.Flag.SCENES, true);
        assertTrue(play()); // it was not used up
    }

    @Test
    void itFillsTheWindowAndEndsOnTheBoard() {
        assertEquals(new Rectangle2D.Double(0, 0, 1600, 1000), Flight.lies(0, BOARD, 1600, 1000));
        assertEquals(new Rectangle2D.Double(-160, 0, 1920, 1200), Flight.lies(0.3, BOARD, 1600, 1200));
        assertEquals(BOARD, Flight.lies(1, BOARD, 1600, 1000));
    }

    @Test
    void theRealBoardShowsThroughOnlyAtTheEnd() {
        assertEquals(1, Flight.seen(0.9));
        assertEquals(0.5, Flight.seen(0.96), 1e-9);
        assertEquals(0, Flight.seen(1));
    }
}
