package View.game;

import Model.Game;
import Model.Player;
import Model.StartRoll;

import javax.swing.JComponent;
import java.awt.Graphics2D;
import java.util.List;
import java.util.function.Consumer;

/** Everything before the first turn: the flight over the board, the teams and "Who starts first". */
public final class GameStart {
    private final Game game;
    private final BoardLight frame;
    private final BoardView boardView;
    private final GameScreen screen;
    private final PauseMenu pauseMenu;
    private final StartRollCard card = new StartRollCard();
    /** True while "Who starts first" is paused; the game itself has not started yet then. */
    private boolean paused;

    /** @param under the picture of the board fills the whole window, so the backdrop is not painted under the card */
    GameStart(GameScreen screen, Game game, BoardLight frame, PauseMenu pauseMenu, Consumer<Graphics2D> under) {
        this.screen = screen;
        this.game = game;
        this.frame = frame;
        this.boardView = screen.boardView();
        this.pauseMenu = pauseMenu;
        card.behind(under);
    }

    void onRoll(Runnable action) {
        card.onRoll(action);
    }

    JComponent card() {
        return card;
    }

    boolean isOpen() {
        return card.isOpen();
    }

    boolean isPaused() {
        return paused;
    }

    void roll() {
        card.roll();
    }

    void drop() {
        card.drop();
    }

    /** The first new game on a board begins with a flight over it. False if there is none. */
    public boolean flyIn(Runnable done) {
        return screen.scenes().flyIn(done);
    }

    /** With teams the four men face each other first, two against two; else {@code done} runs at once. */
    public void presentTeams(Runnable done) {
        screen.scenes().presentTeams(done);
    }

    /** Opens "Who starts first" over the board. */
    public void open(StartRoll start) {
        screen.setRollEnabled(false);
        // the board rests behind the card: it is painted once, as a picture
        boardView.setAmbient(false);
        card.open(start, game.players());
        frame.updateBackdrop();
    }

    public void await(Player player) {
        card.await(player);
    }

    public void play(Player player, int number, Runnable done) {
        card.play(player, number, paceOf(player), done);
    }

    /** Computer players roll for the start at the chosen computer speed too. */
    public double paceOf(Player player) {
        return screen.paceOf(player);
    }

    public void showTie(List<Player> tied) {
        card.showTie(tied);
    }

    public void showWinner(Player winner) {
        card.showWinner(winner);
    }

    public void close(Runnable done) {
        card.close(() -> {
            boardView.setAmbient(true);
            frame.updateBackdrop();
            done.run();
        });
    }

    /** Opens or closes the pause menu before the game has started. */
    public void pause(boolean on) {
        paused = on;
        screen.scenes().skipStart();
        if (on) {
            pauseMenu.open();
        } else {
            pauseMenu.close();
        }
    }
}
