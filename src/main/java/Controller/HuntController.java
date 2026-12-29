package Controller;

import Model.AlligatorMove;
import Model.ComputerPlayer;
import Model.Hunt;
import Model.HuntListener;
import Model.HuntPhase;
import Model.Piece;
import Model.Player;
import View.game.HuntScreen;
import View.ui.Anim;

import javax.swing.SwingUtilities;

/** Connects The Hunt with its screen, and plays the turns of the computer players. */
public final class HuntController implements HuntScreen.Actions, HuntListener {
    /** So long a computer waits with its roll after a bite, so that the team can turn back time. */
    private static final int TIME_TO_TURN_BACK = 4000;

    private final Hunt hunt;
    private final ComputerPlayer computer;
    private final Runnable home;
    private final Runnable again;
    private HuntScreen screen;
    private boolean paused;
    private boolean showScheduled;
    private boolean computerBusy;

    HuntController(Hunt hunt, ComputerPlayer computer, Runnable home, Runnable again) {
        this.hunt = hunt;
        this.computer = computer;
        this.home = home;
        this.again = again;
    }

    void attach(HuntScreen huntScreen) {
        screen = huntScreen;
        hunt.addListener(this);
    }

    /** The screen is there: first the film, then the first turn. */
    void begin() {
        begin(() -> { });
    }

    /** @param before runs after the film, right before the first turn */
    void begin(Runnable before) {
        screen.playOpening(() -> {
            before.run();
            hunt.start();
        });
    }

    @Override
    public void roll() {
        if (canPlay(HuntPhase.ROLL)) {
            hunt.roll();
        }
    }

    @Override
    public void pick(Piece piece) {
        if (canPlay(HuntPhase.MOVE) && hunt.movable().contains(piece)) {
            hunt.move(piece);
        }
    }

    @Override
    public void answer(int chosen) {
        if (canPlay(HuntPhase.ANSWER)) {
            hunt.answer(chosen);
        }
    }

    @Override
    public void betray(Piece friend) {
        if (canPlay(HuntPhase.BETRAY) && hunt.betrayable().contains(friend)) {
            hunt.betray(friend);
        }
    }

    @Override
    public void takeBite() {
        if (canPlay(HuntPhase.BETRAY)) {
            hunt.takeBite();
        }
    }

    @Override
    public void turnBack() {
        if (!paused && hunt.canTurnBack()) {
            hunt.turnBack();
        }
    }

    @Override
    public void acceptLoss() {
        if (canPlay(HuntPhase.LAST_CHANCE)) {
            hunt.acceptLoss();
        }
    }

    @Override
    public void alligator(AlligatorMove move) {
        if (canPlay(HuntPhase.ALLIGATOR) && hunt.alligatorMoves().contains(move)) {
            play(move);
        }
    }

    @Override
    public void bite(Piece piece) {
        if (canPlay(HuntPhase.ALLIGATOR) && hunt.biteable().contains(piece)) {
            hunt.bitePiece(piece);
        }
    }

    @Override
    public void comeUp(int side) {
        if (canPlay(HuntPhase.ALLIGATOR) && hunt.isUnder()) {
            hunt.comeUp(side);
        }
    }

    private void play(AlligatorMove move) {
        switch (move) {
            case BITE -> hunt.bitePiece(computer.chooseBite(hunt));
            case WALK_ON -> hunt.walkOneSide(true);
            case WALK_BACK -> hunt.walkOneSide(false);
            case DIVE -> hunt.dive();
            case STAY -> hunt.stay();
        }
    }

    /** Nobody plays for the owner of a bitten piece, or for the team at its clock. */
    private boolean computerPlays(HuntPhase phase) {
        return switch (phase) {
            case ALLIGATOR -> hunt.alligator().computer();
            case ROLL, MOVE, ANSWER -> hunt.currentPlayer().isComputer();
            case BETRAY, LAST_CHANCE, OVER -> false;
        };
    }

    private boolean canPlay(HuntPhase phase) {
        return hunt.isStarted() && !paused && hunt.phase() == phase;
    }

    @Override
    public void pause() {
        if (!paused && hunt.isStarted() && hunt.phase() != HuntPhase.OVER) {
            paused = true;
            screen.pauseChanged(true);
        }
    }

    @Override
    public void resume() {
        if (paused) {
            paused = false;
            screen.pauseChanged(false);
            scheduleShow();
        }
    }

    @Override
    public void quit() {
        leave();
        home.run();
    }

    @Override
    public void again() {
        leave();
        again.run();
    }

    void leave() {
        hunt.removeListener(this);
    }

    @Override
    public void phaseChanged(HuntPhase phase) {
        scheduleShow();
    }

    private void scheduleShow() {
        if (showScheduled) {
            return;
        }
        showScheduled = true;
        SwingUtilities.invokeLater(() -> screen.sequencer().whenIdle(() -> {
            showScheduled = false;
            screen.showPhase();
            playComputerTurn();
        }));
    }

    private void playComputerTurn() {
        HuntPhase phase = hunt.phase();
        if (computerBusy || paused || !computerPlays(phase)) {
            return;
        }
        computerBusy = true;
        Player player = hunt.currentPlayer();
        int time = phase == HuntPhase.ANSWER ? 1500 : phase == HuntPhase.ALLIGATOR ? 800 : 450;
        Anim.delay(hunt.canTurnBack() ? TIME_TO_TURN_BACK : (int) (time * screen.pace()), () -> {
            computerBusy = false;
            if (paused || hunt.phase() != phase || hunt.currentPlayer() != player || !screen.sequencer().isIdle()) {
                scheduleShow();
            } else {
                playFor(phase);
            }
        });
    }

    private void playFor(HuntPhase phase) {
        switch (phase) {
            case ROLL -> hunt.roll();
            case MOVE -> hunt.move(computer.choosePiece(hunt));
            case ANSWER -> screen.computerAnswer(computer.answer(hunt.question()));
            case ALLIGATOR -> {
                if (hunt.isUnder()) {
                    hunt.comeUp(computer.chooseSide(hunt));
                } else {
                    play(computer.chooseAlligatorMove(hunt));
                }
            }
            case BETRAY, LAST_CHANCE, OVER -> { }
        }
    }
}
