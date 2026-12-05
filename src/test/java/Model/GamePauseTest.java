package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pausing and resuming a game (P-CTL-1, P-CTL-2). */
class GamePauseTest {
    private Game game;
    private final List<Boolean> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Nour", PlayerColor.RED).seat("Aya", PlayerColor.YELLOW).build();
        Random random = new Random(11);
        game = new Game(config, BoardFactory.create(Difficulty.EASY, random), random);
        game.addListener(new GameListener() {
            @Override
            public void pauseChanged(boolean paused) {
                events.add(paused);
            }
        });
    }

    @Test
    void cantPauseBeforeTheStart() {
        game.pause();
        assertFalse(game.isPaused());
        assertTrue(events.isEmpty());
    }

    @Test
    void pauseAndResumeTellTheListeners() {
        game.start();
        game.pause();
        game.pause(); // already paused: nothing new
        assertTrue(game.isPaused());
        game.resume();
        assertFalse(game.isPaused());
        assertEquals(List.of(true, false), events);
    }

    @Test
    void noRollWhilePaused() {
        game.start();
        game.pause();
        assertThrows(IllegalStateException.class, game::roll);
        game.resume();
        game.roll();
    }

    @Test
    void clockStopsWhilePaused() throws InterruptedException {
        game.start();
        game.pause();
        long before = game.clock().elapsedMillis();
        Thread.sleep(120);
        assertEquals(before, game.clock().elapsedMillis());
        game.resume();
        Thread.sleep(30);
        assertTrue(game.clock().elapsedMillis() > before);
    }
}
