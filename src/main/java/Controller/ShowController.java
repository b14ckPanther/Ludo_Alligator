package Controller;

import Model.ComputerPlayer;
import Model.Game;
import Model.Hunt;
import Model.HuntPhase;
import Model.PlayerColor;
import Model.Power;
import Model.Question;
import Model.QuestionDeck;
import Model.ThreeMinutes;
import Model.TurnPhase;
import View.Screen;
import View.ShowMenu.Extra;
import View.ShowMenu.Moment;
import View.game.BoardLight;
import View.game.GameScreen;
import View.game.HuntScreen;
import View.game.Playable;
import View.screens.MangaScreen;
import View.screens.ThousandScreen;

import javax.swing.Timer;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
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
    /** A power, the clock and the old look wait this long, so that whoever presents can say what comes. */
    private static final int ACT = 2200;
    /** This long the game goes on by itself under the x-ray. */
    private static final int XRAY = 20_000;
    /** Every time the betrayal is shown it is the next one of them. */
    private static final List<PlayerColor> TRAITORS = List.of(PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED,
            PlayerColor.GREEN);
    /** And every time the powers are shown it is another guardian. */
    private static final List<Power> POWERS = List.of(Power.BITE, Power.REBIRTH, Power.TRICK, Power.SHIELD);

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
    private int powers;
    /** What else this moment does, besides playing one turn. */
    private List<Act> acts = List.of();
    /** Before this time the game goes on also after the first turn. */
    private long until;
    private double pace = 1;
    /** The moment is over when the die shows its number. */
    private boolean onlyRoll;
    /** Grows with every jump, so a screen that arrives late knows that it isn't wanted any more. */
    private int jump;

    /** Something the show does when the screen rests: as soon as it is {@code due}, and nobody else did it for a while. */
    private record Act(BooleanSupplier due, int after, Runnable action) { }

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
            case THOUSAND -> put(() -> open(moment), new ThousandScreen(this::goHome), () -> { });
        }
    }

    void open(Extra extra) {
        stop();
        Runnable again = () -> open(extra);
        switch (extra) {
            case DUEL -> duel(again);
            case POWERS -> power(again);
            case TEAMS -> {
                Game next = ThreeMinutes.teams(decks.get());
                play(again, next, s -> s.start().presentTeams(() -> begin(next, s)));
            }
            case TURN_BACK -> turnBack(again);
            case FLIGHT -> play(again, ThreeMinutes.game(decks.get()), s -> s.playFlight(() -> goHomeAfter(LAST_LOOK)));
            case WEATHER -> weather(again);
            case XRAY -> xray(again);
            case OLD_LOOK -> oldLook(again);
            case THROW -> throwDice(again);
            case MANGA -> {
                ThreeMinutes.Played played = ThreeMinutes.played(decks.get());
                put(again, new MangaScreen(played.story(), AppController.places(played.game()), played.seconds(), false,
                        again, this::goHome), () -> { });
            }
        }
    }

    private void duel(Runnable again) {
        Game next = ThreeMinutes.duel(decks.get());
        play(again, next, s -> {
            acts = List.of(new Act(next::inDuel, QUESTION, this::winDuel));
            begin(next, s);
        });
    }

    private void power(Runnable again) {
        Game next = ThreeMinutes.power(decks.get(), POWERS.get(powers++ % POWERS.size()));
        play(again, next, s -> {
            acts = List.of(new Act(() -> !next.powerUses().isEmpty(), ACT, s::pressPower));
            begin(next, s);
        });
    }

    private void weather(Runnable again) {
        Game next = ThreeMinutes.game(decks.get());
        play(again, next, s -> {
            s.showWeather();
            next.goOn();
            goHomeAfter(GameScreen.WEATHER_MILLIS); // nobody plays, so nothing lies over the sky
        });
    }

    private void xray(Runnable again) {
        Game next = ThreeMinutes.game(decks.get());
        play(again, next, s -> {
            begin(next, s);
            s.pressXray();
            goOnFor(XRAY);
        });
    }

    private void oldLook(Runnable again) {
        Game next = ThreeMinutes.game(decks.get());
        play(again, next, s -> {
            acts = List.of(new Act(() -> !begun && !s.isOldLook(), ACT, s::pressOldLook),
                    new Act(() -> begun && next.phase() == TurnPhase.ROLL && s.isOldLook(), ACT, s::pressOldLook));
            begin(next, s);
        });
    }

    private void throwDice(Runnable again) {
        Game next = ThreeMinutes.game(decks.get());
        play(again, next, s -> {
            // once: if the hand misses the board, the dice roll as always
            acts = List.of(new Act(() -> !begun && next.phase() == TurnPhase.ROLL, STEP, () -> {
                acts = List.of();
                s.throwDice();
            }));
            begin(next, s);
        });
    }

    /** A wrong answer brings the bite, and then the team takes it back. */
    private void turnBack(Runnable again) {
        Hunt next = ThreeMinutes.turningBack(decks.get());
        HuntController controller = new HuntController(next, computer, this::goHome, again);
        HuntScreen huntScreen = new HuntScreen(next, window, controller);
        controller.attach(huntScreen);
        huntScreen.asTour("Show again");
        leave = controller::leave;
        put(again, huntScreen, () -> {
            acts = List.of(new Act(next::canTurnBack, ACT, huntScreen::pressClock),
                    new Act(() -> next.hasClock() && next.phase() == HuntPhase.ANSWER, QUESTION,
                            () -> huntScreen.pressAnswer((next.question().correctIndex() + 1) % Question.ANSWERS)));
            hunt = next;
            next.start();
            watch(huntScreen, false);
        });
    }

    /** The left player of the duel knows it, if nobody at the keyboard was faster. */
    private void winDuel() {
        game.duel().players().stream().filter(game.duel()::canAnswer).findFirst()
                .ifPresent(p -> game.answerDuel(p, game.duel().question().correctIndex()));
    }

    private void goOnFor(int millis) {
        until = System.nanoTime() + (long) (pace * millis * 1_000_000);
    }

    /** A clock of its own: reduced motion makes the waits of {@code Anim} short, and then nobody would see it. */
    private void goHomeAfter(int millis) {
        int mine = jump;
        Timer wait = new Timer((int) (pace * millis), e -> {
            if (jump == mine) {
                goHome();
            }
        });
        wait.setRepeats(false);
        wait.start();
    }

    /** Every wait takes this part of its time; the tests don't have all day. */
    void hurry(double part) {
        pace = part;
    }

    /** The game that is shown now, or null. */
    Game game() {
        return game;
    }

    Hunt hunt() {
        return hunt;
    }

    void stop() {
        jump++;
        leave.run();
        leave = () -> { };
        look.stop();
        onlyRoll = false;
        acts = List.of();
        until = System.nanoTime();
        screen = null;
        game = null;
        hunt = null;
    }

    private void game(Moment moment, PlayerColor turn) {
        Game next = ThreeMinutes.game(decks.get(), turn);
        play(() -> open(moment), next, s -> {
            switch (moment) {
                case WIN_FILM -> s.playFinal(this::goHome);
                case GUARDIANS -> s.playGuardians(this::goHome);
                default -> begin(next, s);
            }
        });
    }

    /** Puts this prepared game in the window. {@code arrived} runs once it is there. */
    private void play(Runnable again, Game next, Consumer<GameScreen> arrived) {
        GameController controller = new GameController(next, computer, this::goHome, g -> goHome());
        GameScreen gameScreen = new GameScreen(next, window, controller);
        controller.attach(gameScreen);
        gameScreen.asMoment();
        leave = controller::stop;
        put(again, gameScreen, () -> arrived.accept(gameScreen));
    }

    private void begin(Game next, GameScreen gameScreen) {
        game = next;
        next.goOn();
        watch(gameScreen, false);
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
        put(() -> open(moment), huntScreen, () -> {
            hunt = next;
            next.start();
            watch(huntScreen, moment != Moment.HUNT && moment != Moment.DIE); // the others begin in the middle of a turn
        });
    }

    private void put(Runnable again, Screen next, Runnable arrived) {
        int mine = jump;
        next.whenReset(again);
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
        boolean rests = !card && screen.isResting();
        begun |= rests && isInTurn();
        Act act = rests ? acts.stream().filter(a -> a.due().getAsBoolean()).findFirst().orElse(null) : null;
        Object now = card ? "card" : act != null ? act : rests ? phase() : null;
        if (now == null || !now.equals(waitsFor)) {
            waitsFor = now;
            since = System.nanoTime();
            return;
        }
        int wait = card ? CARD : act != null ? act.after() : patience();
        if ((System.nanoTime() - since) / 1_000_000.0 < pace * wait) {
            return;
        }
        waitsFor = null;
        if (card) {
            screen.closeCard();
        } else if (act != null) {
            act.action().run();
        } else {
            playOn();
        }
    }

    /** Somebody rolled, maybe at the keyboard. After a duel its extra roll still comes. */
    private boolean isInTurn() {
        return phase() != TurnPhase.ROLL && phase() != HuntPhase.ROLL && (game == null || !game.inDuel());
    }

    private void playOn() {
        if (isOver()) {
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
                || begun && System.nanoTime() >= until && (phase == HuntPhase.ROLL || phase == TurnPhase.ROLL);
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
