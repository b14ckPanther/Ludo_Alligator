package Controller;

import Model.Game;
import Model.Player;
import Model.StartRoll;
import View.game.GameScreen;
import View.ui.Anim;

import java.util.Random;

/**
 * Runs "Who starts first" before a game: asks each player to roll, repeats
 * the roll for tied players, and starts the game with the winner.
 */
final class StartRollController {
    /** The board first comes in, then the card opens over it. */
    private static final int BOARD_INTRO = 1100;
    private static final int AFTER_FLIGHT = 250;
    private static final int COMPUTER_WAIT = 700;
    private static final int TIE_SHOWN = 1500;
    private static final int WINNER_SHOWN = 1900;

    private final Game game;
    private final GameScreen screen;
    private final Random random;
    private final StartRoll start;
    private boolean running;
    private boolean paused;
    /** The step that came due during a pause; it runs on Resume. */
    private Runnable held;

    StartRollController(Game game, GameScreen screen, Random random) {
        this.game = game;
        this.screen = screen;
        this.random = random;
        this.start = new StartRoll(game.players());
    }

    void begin() {
        running = true;
        if (!screen.start().flyIn(() -> open(AFTER_FLIGHT))) {
            open(BOARD_INTRO);
        }
    }

    private void open(int wait) {
        after(wait, () -> screen.start().presentTeams(() -> step(() -> {
            screen.start().open(start);
            nextPlayer();
        })));
    }

    /** True until the game itself starts. */
    boolean isRunning() {
        return running;
    }

    void roll() {
        Player player = start.current();
        if (!running || paused || player == null) {
            return;
        }
        int number = start.roll(random);
        screen.start().play(player, number, () -> step(this::rolled));
    }

    void pause(boolean on) {
        paused = on;
        screen.start().pause(on);
        if (!on && held != null) {
            Runnable next = held;
            held = null;
            next.run();
        }
    }

    /** The players left: nothing that is still waiting may run. */
    void stop() {
        running = false;
        held = null;
    }

    private void nextPlayer() {
        Player player = start.current();
        screen.start().await(player);
        if (player.isComputer()) {
            after((int) (COMPUTER_WAIT * screen.start().paceOf(player)), this::roll);
        }
    }

    private void rolled() {
        if (!start.roundDone()) {
            nextPlayer();
        } else if (start.winner() == null) {
            screen.start().showTie(start.leaders());
            after(TIE_SHOWN, () -> {
                start.rollAgain();
                nextPlayer();
            });
        } else {
            screen.start().showWinner(start.winner());
            after(WINNER_SHOWN, () -> screen.start().close(() -> step(() -> {
                running = false;
                game.startWith(start.winner());
                game.start();
            })));
        }
    }

    private void after(int millis, Runnable action) {
        Anim.delay(millis, () -> step(action));
    }

    /** Runs the next step now, or on Resume if the game is paused. */
    private void step(Runnable action) {
        if (!running) {
            return;
        }
        if (paused) {
            held = action;
        } else {
            action.run();
        }
    }
}
