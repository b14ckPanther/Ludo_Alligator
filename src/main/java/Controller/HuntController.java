package Controller;

import Model.ComputerPlayer;
import Model.Hunt;
import Model.HuntListener;
import Model.HuntPhase;
import Model.Piece;
import View.game.HuntScreen;
import View.ui.Anim;

import javax.swing.SwingUtilities;

/** Connects The Hunt with its screen, and plays the turns of the computer players. */
public final class HuntController implements HuntScreen.Actions, HuntListener {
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
        if (computerBusy || paused || phase == HuntPhase.OVER || phase == HuntPhase.BETRAY
                || !hunt.currentPlayer().isComputer()) {
            return;
        }
        computerBusy = true;
        Anim.delay((int) ((phase == HuntPhase.ANSWER ? 1500 : 450) * screen.pace()), () -> {
            computerBusy = false;
            if (paused || hunt.phase() != phase || !screen.sequencer().isIdle()) {
                scheduleShow();
                return;
            }
            switch (phase) {
                case ROLL -> hunt.roll();
                case MOVE -> hunt.move(computer.choosePiece(hunt));
                case ANSWER -> screen.computerAnswer(computer.answer(hunt.question()));
                case BETRAY, OVER -> { }
            }
        });
    }
}
