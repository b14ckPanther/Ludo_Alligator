package Controller;

import Model.Game;
import Model.GameListener;
import Model.Player;
import Model.SavedGame;
import Model.SavedGameStore;
import Model.Trace;
import Model.TurnPhase;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Saves the running game every time it waits for a player, so it can go on after the window was closed or the
 * computer went off. A roll is saved before the player sees it, so closing the game doesn't take a bad roll back.
 *
 * <p>The state is copied on the event thread and written on a thread of its own, so the disk never holds up the
 * animations. Only the newest state is written: on a slow disk the older ones are skipped instead of piling up.
 */
final class AutoSave implements GameListener {
    private static final long PATIENCE_MS = 5000;

    private final SavedGameStore store;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "auto-save");
        t.setDaemon(true);
        return t;
    });
    /** The newest state that isn't on the disk yet, or null. */
    private final AtomicReference<SavedGame> waiting = new AtomicReference<>();
    private Game game;
    private Future<?> last;

    AutoSave(SavedGameStore store) {
        this.store = store;
    }

    /** From now on this game is the one that is saved. */
    void follow(Game next) {
        leave();
        game = next;
        next.addListener(this);
    }

    /** The player leaves the game in the middle: saves it once more, with the time played until now. */
    void leave() {
        if (game != null) {
            game.removeListener(this);
            if (game.isStarted() && game.phase() != TurnPhase.GAME_OVER) {
                save();
            }
            game = null;
        }
        finish();
    }

    @Override
    public void phaseChanged(TurnPhase phase) {
        Trace.here();
        if (phase != TurnPhase.GAME_OVER) {
            save();
        }
    }

    @Override
    public void gameOver(List<Player> ranking) {
        waiting.set(null);
        last = writer.submit(store::delete);
        game.removeListener(this);
        game = null;
    }

    private void save() {
        if (waiting.getAndSet(game.snapshot()) == null) {
            last = writer.submit(this::writeNewest);
        }
    }

    private void writeNewest() {
        SavedGame newest = waiting.getAndSet(null);
        if (newest != null) {
            store.save(newest);
        }
    }

    /** Waits until the last save is on the disk, but never holds the game up for long. */
    private void finish() {
        if (last == null) {
            return;
        }
        try {
            last.get(PATIENCE_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            // a full or read-only disk: the game goes on, only without a saved game
            System.err.println("The game couldn't be saved: " + e);
        }
        last = null;
    }
}
