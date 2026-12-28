package Controller;

import Model.ComputerPlayer;
import Model.Game;
import Model.GameListener;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PowerUse;
import Model.Trace;
import Model.TurnPhase;
import View.game.GameScreen;
import View.ui.Anim;

import javax.swing.SwingUtilities;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Controller for one running game. It passes the player's actions from the
 * screen to the model, and after the model changed it waits until the screen
 * has finished its animations before letting the player act again.
 */
public final class GameController implements GameScreen.Actions, GameListener {
    private final Game game;
    private final Runnable showHome;
    private final Consumer<Game> showResults;
    private GameScreen screen;
    private final ComputerPlayer computer;
    /** "Who starts first", before the game itself. */
    private StartRollController startRoll;
    private boolean showScheduled;
    /** True while a computer move is waiting to be played, so it is played once. */
    private boolean computerBusy;
    private boolean stopped;

    public GameController(Game game, ComputerPlayer computer, Runnable showHome, Consumer<Game> showResults) {
        this.game = game;
        this.showHome = showHome;
        this.showResults = showResults;
        this.computer = computer;
    }

    public void attach(GameScreen screen) {
        this.screen = screen;
        game.addListener(this);
    }

    /** The players roll for the first turn; the game starts with the winner. */
    public void start(Random random) {
        startRoll = new StartRollController(game, screen, random);
        startRoll.begin();
    }

    /** Nothing more is played in this game; what is on the screen may still finish. */
    void stop() {
        stopped = true;
        if (startRoll != null) {
            startRoll.stop();
        }
        game.removeListener(this);
    }

    /** A saved game goes on where it was left; nobody rolls for the start again. */
    public void goOn() {
        screen.showRecap();
        game.goOn();
    }

    private boolean isRollingForStart() {
        return startRoll != null && startRoll.isRunning();
    }

    // ------------------------------------------------------------------ from the screen

    @Override
    public void rollForStart() {
        startRoll.roll();
    }

    @Override
    public void roll() {
        // the model checks the phase too, this just avoids the exception
        if (!stopped && game.isStarted() && game.phase() == TurnPhase.ROLL && !isRollingForStart()) {
            Trace.begin();
            game.roll();
        }
    }

    /**
     * The player clicked a piece. If it has a legal move, play it. Castle
     * pieces are all the same, so any of them takes the enter move. After a
     * push-back surprise the click picks the opponent piece instead.
     */
    @Override
    public void pick(Piece piece) {
        if (!game.isStarted()) {
            return; // the screen still slides in
        }
        if (game.phase() == TurnPhase.CHOOSE_PUSH_TARGET && game.pushTargets().contains(piece)) {
            Trace.begin();
            game.pushBack(piece);
            return;
        }
        if (game.phase() != TurnPhase.CHOOSE_MOVE) {
            return;
        }
        for (Move move : game.legalMoves()) {
            if (move.piece() == piece) {
                Trace.begin();
                game.play(move);
                return;
            }
        }
    }

    /** The player answered the question on screen, or the time ran out (-1). */
    @Override
    public void answer(int chosen) {
        if (game.phase() == TurnPhase.ANSWER_QUESTION && !game.inDuel()) {
            Trace.begin();
            game.answer(chosen);
        }
    }

    /** One of the two players of the last duel answered. The faster one was first, so the other one may be too late. */
    @Override
    public void answerDuel(Player player, int chosen) {
        if (!stopped && !game.isPaused() && game.inDuel() && game.duel().canAnswer(player)) {
            game.answerDuel(player, chosen);
        }
    }

    @Override
    public void duelTimeUp() {
        if (!stopped && !game.isPaused() && game.inDuel()) {
            game.duelTimeUp();
        }
    }

    /** The player uses the power of the guardian. */
    @Override
    public void usePower(PowerUse use) {
        if (!stopped && game.powerUses().contains(use)) {
            Trace.begin();
            game.usePower(use);
        }
    }

    @Override
    public void pause() {
        if (isRollingForStart()) {
            startRoll.pause(true);
        } else {
            game.pause();
        }
    }

    @Override
    public void resume() {
        if (isRollingForStart()) {
            startRoll.pause(false);
        } else {
            game.resume();
        }
    }

    /** Quit from the pause menu: the game doesn't go to the history (P-CTL-2), but it can be continued from Home. */
    @Override
    public void quit() {
        game.removeListener(this);
        if (startRoll != null) {
            startRoll.stop();
        }
        showHome.run();
    }

    // ------------------------------------------------------------------ from the model

    @Override
    public void phaseChanged(TurnPhase phase) {
        scheduleShow();
    }

    /** After Resume a computer player goes on with its turn. */
    @Override
    public void pauseChanged(boolean paused) {
        if (!paused) {
            scheduleShow();
        }
    }

    /** When the game is over, let the last move finish on screen, wait a moment, then show the last film and the results. */
    @Override
    public void gameOver(List<Player> ranking) {
        game.removeListener(this);
        screen.sequencer().whenIdle(() -> Anim.delay(900, () -> screen.playFinal(() -> showResults.accept(game))));
    }

    /**
     * One roll can change the phase several times in a row (roll, no move,
     * next player). We wait until the model is done and the screen has played
     * everything, then show the controls once.
     */
    private void scheduleShow() {
        if (showScheduled || screen == null) {
            return;
        }
        showScheduled = true;
        SwingUtilities.invokeLater(() -> screen.sequencer().whenIdle(() -> {
            showScheduled = false;
            screen.showPhase();
            playComputerTurn();
        }));
    }

    /**
     * US-19: if the current player is a computer, it acts after a short wait,
     * so the people can follow what it does. The move goes through the same
     * Game methods as a person's, so the same rules apply.
     */
    private void playComputerTurn() {
        if (game.inDuel()) {
            playComputersInDuel();
            return;
        }
        if (computerBusy || game.isPaused() || game.phase() == TurnPhase.GAME_OVER
                || !game.currentPlayer().isComputer()) {
            return;
        }
        computerBusy = true;
        TurnPhase phase = game.phase();
        // a short pause so people can follow; shorter at a higher computer speed
        int wait = (int) ((phase == TurnPhase.ANSWER_QUESTION ? 1500 : 450) * screen.pace());
        Anim.delay(wait, () -> {
            computerBusy = false;
            if (game.isPaused() || game.phase() != phase || game.inDuel() || !game.currentPlayer().isComputer()
                    || !screen.sequencer().isIdle()) {
                scheduleShow();
                return;
            }
            if (phase == TurnPhase.ANSWER_QUESTION) {
                screen.computerAnswer(computer.answer(game.currentQuestion(), game.currentPlayer().style()));
            } else {
                computer.choosePower(game).ifPresentOrElse(game::usePower, this::rollOrChoose);
            }
        });
    }

    /** The computers in the last duel think for some seconds. They can be wrong, like on a question square. */
    private void playComputersInDuel() {
        List<Player> both = game.duel().players();
        boolean againstPerson = both.stream().anyMatch(p -> !p.isComputer());
        for (Player player : both) {
            if (player.isComputer() && game.duel().canAnswer(player)) {
                int millis = computer.duelMillis(againstPerson);
                screen.computerInDuel(player, againstPerson ? millis : (int) (millis * screen.pace()),
                        computer.answer(game.duel().question(), player.style()));
            }
        }
    }

    /** The computer's roll or choice, on its own turn or for a person whose time ran out. */
    private void rollOrChoose() {
        Trace.begin();
        switch (game.phase()) {
            case ROLL -> game.roll();
            case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
            case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
            default -> { }
        }
    }

    /** The turn timer ran out: the computer does this one roll or choice, then the player goes on. */
    @Override
    public void timeUp() {
        if (!game.isStarted()) {
            return;
        }
        if (!game.isPaused() && !game.currentPlayer().isComputer()) {
            rollOrChoose();
        }
    }
}
