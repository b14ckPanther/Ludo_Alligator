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
import View.screens.ThousandScreen;

import javax.swing.Timer;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Shows one moment of the game during the talk and then goes back to Home by itself. Whoever presents can answer or
 * pick a piece; when nobody does, the show goes on alone. Nothing of it is saved.
 */
final class ShowController {
    private static final int LOOK_MS = 100;
    /** How long it waits, in milliseconds, before it does the next thing itself. */
    private static final int STEP = 400;
    private static final int QUESTION = 7000;
    private static final int CARD = 3200;
    private static final int BETRAY = 3500;
    private static final int LAST_LOOK = 1500;
    /** Every time the betrayal is shown it is the next one of them. */
    private static final List<PlayerColor> TRAITORS = List.of(PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED,
            PlayerColor.GREEN);

    private final BoardLight window;
    private final BiConsumer<Screen, Runnable> show;
    private final Supplier<QuestionDeck> decks;
    private final Runnable home;
    private final ComputerPlayer computer = new ComputerPlayer(new Random());
    private Runnable leave = () -> { };
    private final Timer look = new Timer(LOOK_MS, e -> look());
    private Playable screen;
    private Game game;
    private Hunt hunt;
    /** The turn that is shown has begun. When the next roll is due, the moment is over. */
    private boolean begun;
    /** What the show waits for, and since when. */
    private Object waitsFor;
    private long since;
    private int betrayals;
    /** The moment is over when the die shows its number. */
    private boolean onlyRoll;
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
            case BETRAYAL -> hunt(moment, ThreeMinutes.betrayal(decks.get(), TRAITORS.get(betrayals++ % TRAITORS.size())));
            case GUARDIANS -> game(moment, PlayerColor.RED);
            case DIE -> hunt(moment, ThreeMinutes.hunt(decks.get()));
            case THOUSAND -> put(moment, new ThousandScreen(this::goHome), () -> { });
        }
    }

    void stop() {
        jump++;
        leave.run();
        leave = () -> { };
        look.stop();
        onlyRoll = false;
        screen = null;
        game = null;
        hunt = null;
    }

    private void game(Moment moment, PlayerColor turn) {
        Game next = ThreeMinutes.game(decks.get(), turn);
        GameController controller = new GameController(next, computer, this::goHome, g -> goHome());
        GameScreen gameScreen = new GameScreen(next, window, controller);
        controller.attach(gameScreen);
        gameScreen.asMoment();
        leave = controller::stop;
        put(moment, gameScreen, () -> {
            if (moment == Moment.WIN_FILM) {
                gameScreen.playFinal(this::goHome);
                return;
            }
            if (moment == Moment.GUARDIANS) {
                gameScreen.playGuardians(this::goHome);
                return;
            }
            game = next;
            next.goOn();
            watch(gameScreen, false);
        });
    }

    private void hunt(Moment moment, Hunt next) {
        HuntController controller = new HuntController(next, computer, this::goHome, () -> open(moment));
        HuntScreen huntScreen = new HuntScreen(next, window, controller);
        controller.attach(huntScreen);
        huntScreen.asTour("Show again");
        leave = controller::leave;
        onlyRoll = moment == Moment.DIE;
        if (onlyRoll) {
            huntScreen.escapeNext();
        }
        put(moment, huntScreen, () -> {
            hunt = next;
            next.start();
            watch(huntScreen, moment != Moment.HUNT && moment != Moment.DIE); // the others begin in the middle of a turn
        });
    }

    private void put(Moment moment, Screen next, Runnable arrived) {
        int mine = jump;
        next.whenReset(() -> open(moment));
        show.accept(next, () -> {
            if (jump == mine) {
                arrived.run();
            }
        });
    }

    private void watch(Playable next, boolean inTheMiddle) {
        screen = next;
        begun = inTheMiddle;
        waitsFor = null;
        look.start();
    }

    /** Does the next step when the screen has shown the one before and nobody else did it. */
    private void look() {
        boolean card = screen.cardWaits();
        Object now = card ? "card" : screen.isResting() ? phase() : null;
        if (now == null || !now.equals(waitsFor)) {
            waitsFor = now;
            since = System.nanoTime();
            return;
        }
        if ((System.nanoTime() - since) / 1_000_000 < (card ? CARD : patience())) {
            return;
        }
        waitsFor = null;
        if (card) {
            screen.closeCard();
        } else if (isOver()) {
            goHome();
        } else if (hunt != null) {
            playHunt();
        } else {
            playGame();
        }
    }

    private Object phase() {
        return hunt != null ? hunt.phase() : game.phase();
    }

    private boolean isOver() {
        Object phase = phase();
        return phase == HuntPhase.OVER || phase == TurnPhase.GAME_OVER || onlyRoll && phase == HuntPhase.MOVE
                || begun && (phase == HuntPhase.ROLL || phase == TurnPhase.ROLL);
    }

    private int patience() {
        Object phase = phase();
        if (isOver()) {
            return LAST_LOOK;
        }
        if (phase == HuntPhase.BETRAY) {
            return BETRAY;
        }
        return phase == HuntPhase.ANSWER || phase == TurnPhase.ANSWER_QUESTION ? QUESTION : STEP;
    }

    private void playGame() {
        switch (game.phase()) {
            case ROLL -> {
                screen.pressRoll();
                begun = game.phase() != TurnPhase.ROLL;
            }
            case CHOOSE_MOVE -> screen.pressPiece(computer.chooseMove(game, game.legalMoves()).piece());
            case CHOOSE_PUSH_TARGET -> screen.pressPiece(computer.choosePushTarget(game.pushTargets()));
            case ANSWER_QUESTION -> screen.pressAnswer(game.currentQuestion().correctIndex());
            default -> { }
        }
    }

    private void playHunt() {
        switch (hunt.phase()) {
            case ROLL -> {
                screen.pressRoll();
                begun = hunt.phase() != HuntPhase.ROLL;
            }
            case MOVE -> screen.pressPiece(computer.choosePiece(hunt));
            case ANSWER -> screen.pressAnswer(hunt.question().correctIndex());
            case BETRAY -> screen.pressPiece(hunt.betrayable().get(0));
            case OVER -> { }
        }
    }

    private void goHome() {
        stop();
        home.run();
    }
}
