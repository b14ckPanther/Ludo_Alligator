package Controller;

import Model.ComputerPlayer;
import Model.Game;
import Model.GameListener;
import Model.Hunt;
import Model.HuntPhase;
import Model.Player;
import Model.Question;
import Model.QuestionDeck;
import Model.ThreeMinutes;
import Model.TurnPhase;
import View.Screen;
import View.game.BoardLight;
import View.game.GameScreen;
import View.game.HuntScreen;
import View.game.Playable;
import View.screens.TourScreen;

import javax.swing.Timer;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * The three-minute tour: the end of a Hard game and then a short Hunt. It plays by itself, or somebody plays it and
 * gets help when nothing happens for a while. Nothing of it is saved.
 */
final class TourController {
    /** How long the tour waits before it does the next thing itself. */
    enum Wait {
        WATCH(900, 3600, 2600), PLAY(8000, 20_000, 8000);

        private final int step;
        private final int question;
        private final int card;

        Wait(int step, int question, int card) {
            this.step = step;
            this.question = question;
            this.card = card;
        }
    }

    private static final int LOOK_MS = 100;
    private static final int LAST_LOOK_MS = 1200;

    private final BoardLight window;
    private final BiConsumer<Screen, Runnable> show;
    private final Supplier<QuestionDeck> decks;
    private final Runnable home;
    private final ComputerPlayer computer = new ComputerPlayer(new Random());
    private final Timer look = new Timer(LOOK_MS, e -> look());
    private Wait wait = Wait.WATCH;
    private Playable screen;
    private Game game;
    private Hunt hunt;
    /** Leaves the game or the hunt that is on the screen now. */
    private Runnable leave = () -> { };
    /** What the tour waits for, and since when. */
    private Object waitsFor;
    private long since;
    private int answered;
    /** The first part is over once this was shown. */
    private boolean somebodyIsHome;

    /** @param show puts a screen in the window and runs the second part once it is there */
    TourController(BoardLight window, BiConsumer<Screen, Runnable> show, Supplier<QuestionDeck> decks, Runnable home) {
        this.window = window;
        this.show = show;
        this.decks = decks;
        this.home = home;
    }

    /** The first card. Also what the reset key does, from everywhere in the tour. */
    void open() {
        stop();
        put(new TourScreen(() -> start(Wait.PLAY), () -> start(Wait.WATCH), this::goHome), () -> { });
    }

    void start(Wait how) {
        stop();
        wait = how;
        answered = 0;
        somebodyIsHome = false;
        Game next = ThreeMinutes.game(decks.get());
        GameController controller = new GameController(next, computer, this::goHome, g -> { });
        GameScreen gameScreen = new GameScreen(next, window, controller);
        controller.attach(gameScreen);
        gameScreen.asTour();
        next.addListener(new GameListener() {
            @Override
            public void playerFinished(Player player, int rank) {
                controller.stop();
                somebodyIsHome = true;
            }
        });
        game = next;
        leave = controller::stop;
        put(gameScreen, () -> {
            if (game == next) {
                next.goOn();
                watch(gameScreen);
            }
        });
    }

    private void startHunt() {
        stop();
        Hunt next = ThreeMinutes.hunt(decks.get());
        HuntController controller = new HuntController(next, computer, this::goHome, this::open);
        HuntScreen huntScreen = new HuntScreen(next, window, controller);
        controller.attach(huntScreen);
        huntScreen.asTour("Tour again");
        hunt = next;
        leave = controller::leave;
        put(huntScreen, () -> {
            if (hunt == next) {
                controller.begin();
                watch(huntScreen);
            }
        });
    }

    private void put(Screen next, Runnable arrived) {
        next.whenReset(this::open);
        show.accept(next, arrived);
    }

    private void goHome() {
        stop();
        home.run();
    }

    void stop() {
        look.stop();
        leave.run();
        leave = () -> { };
        screen = null;
        game = null;
        hunt = null;
    }

    private void watch(Playable next) {
        screen = next;
        waitsFor = null;
        look.start();
    }

    private void look() {
        boolean card = screen.cardWaits();
        Object now = card ? "card" : screen.isResting() ? resting() : null;
        if (now == null || !now.equals(waitsFor)) {
            waitsFor = now;
            since = System.nanoTime();
            return;
        }
        boolean question = question() != null;
        boolean next = hunt == null && somebodyIsHome;
        int patience = card ? wait.card : question ? wait.question : next ? LAST_LOOK_MS : wait.step;
        if ((System.nanoTime() - since) / 1_000_000 < patience) {
            return;
        }
        waitsFor = null;
        if (card) {
            screen.closeCard();
        } else if (question) {
            screen.pressAnswer(answer(question()));
        } else if (next) {
            startHunt();
        } else if (hunt != null) {
            playHunt();
        } else {
            playGame();
        }
    }

    /** What the player has to do now, or null when there is nothing. */
    private Object resting() {
        if (hunt != null) {
            return hunt.isStarted() && hunt.phase() != HuntPhase.OVER ? hunt.phase() : null;
        }
        return game.phase() == TurnPhase.GAME_OVER ? null : game.phase();
    }

    private Question question() {
        if (hunt != null) {
            return hunt.phase() == HuntPhase.ANSWER ? hunt.question() : null;
        }
        return game.phase() == TurnPhase.ANSWER_QUESTION ? game.currentQuestion() : null;
    }

    /** Right, only the first answer of The Hunt is wrong, so that the bite is seen too. */
    private int answer(Question question) {
        boolean wrong = hunt != null && answered++ == 0;
        return wrong ? (question.correctIndex() + 1) % question.answers().size() : question.correctIndex();
    }

    private void playGame() {
        switch (game.phase()) {
            case ROLL -> screen.pressRoll();
            case CHOOSE_MOVE -> screen.pressPiece(computer.chooseMove(game, game.legalMoves()).piece());
            case CHOOSE_PUSH_TARGET -> screen.pressPiece(computer.choosePushTarget(game.pushTargets()));
            default -> { }
        }
    }

    private void playHunt() {
        if (hunt.phase() == HuntPhase.ROLL) {
            screen.pressRoll();
        } else {
            screen.pressPiece(computer.choosePiece(hunt));
        }
    }
}
