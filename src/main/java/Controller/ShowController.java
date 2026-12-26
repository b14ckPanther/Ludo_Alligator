package Controller;

import Model.ComputerPlayer;
import Model.Game;
import Model.Hunt;
import Model.HuntPhase;
import Model.PlayerColor;
import Model.QuestionDeck;
import Model.ThreeMinutes;
import Model.TurnPhase;
import View.Screen;
import View.ShowMenu.Moment;
import View.game.BoardLight;
import View.game.GameScreen;
import View.game.HuntScreen;
import View.game.Playable;

import javax.swing.Timer;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Jumps to one moment of the game during the talk. The roll and the move before it are played by themselves; after
 * that the players go on as they like. Nothing of it is saved.
 */
final class ShowController {
    private static final int STEP_MS = 450;

    private final BoardLight window;
    private final BiConsumer<Screen, Runnable> show;
    private final Supplier<QuestionDeck> decks;
    private final Runnable home;
    private final ComputerPlayer computer = new ComputerPlayer(new Random());
    private Runnable leave = () -> { };
    private Timer steps;
    /** Grows with every jump, so a screen that arrives late knows that it isn't wanted any more. */
    private int jump;

    /** @param show puts a screen in the window and runs the second part once it is there */
    ShowController(BoardLight window, BiConsumer<Screen, Runnable> show, Supplier<QuestionDeck> decks, Runnable home) {
        this.window = window;
        this.show = show;
        this.decks = decks;
        this.home = home;
    }

    void open(Moment moment) {
        stop();
        switch (moment) {
            case CAPTURE -> game(moment, PlayerColor.RED);
            case QUESTION -> game(moment, PlayerColor.GREEN);
            case SURPRISE -> game(moment, PlayerColor.YELLOW);
            case HUNT -> hunt(moment, ThreeMinutes.hunt(decks.get()));
            case BREAK_OUT -> hunt(moment, ThreeMinutes.fury(decks.get()));
            case WIN_FILM -> game(moment, PlayerColor.RED);
        }
    }

    void stop() {
        jump++;
        leave.run();
        leave = () -> { };
        if (steps != null) {
            steps.stop();
        }
    }

    private void game(Moment moment, PlayerColor turn) {
        Game game = ThreeMinutes.game(decks.get(), turn);
        GameController controller = new GameController(game, computer, this::goHome, g -> open(moment));
        GameScreen screen = new GameScreen(game, window, controller);
        controller.attach(screen);
        screen.asMoment();
        leave = controller::stop;
        put(moment, screen, () -> {
            if (moment == Moment.WIN_FILM) {
                screen.playFinal(game::goOn);
                return;
            }
            game.goOn();
            play(screen, () -> {
                if (game.phase() == TurnPhase.ROLL) {
                    screen.pressRoll();
                } else if (game.phase() == TurnPhase.CHOOSE_MOVE) {
                    screen.pressPiece(computer.chooseMove(game, game.legalMoves()).piece());
                    steps.stop();
                }
            });
        });
    }

    private void hunt(Moment moment, Hunt hunt) {
        HuntController controller = new HuntController(hunt, computer, this::goHome, () -> open(moment));
        HuntScreen screen = new HuntScreen(hunt, window, controller);
        controller.attach(screen);
        screen.asTour("Show again");
        leave = controller::leave;
        put(moment, screen, () -> {
            hunt.start();
            if (moment == Moment.BREAK_OUT) {
                return; // it comes by itself
            }
            play(screen, () -> {
                if (hunt.phase() == HuntPhase.ROLL) {
                    screen.pressRoll();
                } else if (hunt.phase() == HuntPhase.MOVE) {
                    screen.pressPiece(computer.choosePiece(hunt));
                    steps.stop();
                }
            });
        });
    }

    private void put(Moment moment, Screen screen, Runnable arrived) {
        int mine = jump;
        screen.whenReset(() -> open(moment));
        show.accept(screen, () -> {
            if (jump == mine) {
                arrived.run();
            }
        });
    }

    /** Does the next step whenever the screen has shown the one before. */
    private void play(Playable screen, Runnable step) {
        steps = new Timer(STEP_MS, e -> {
            if (screen.isResting()) {
                step.run();
            }
        });
        steps.start();
    }

    private void goHome() {
        stop();
        home.run();
    }
}
