package View.game;

import View.ui.Kept;
import Model.DiceRoll;
import Model.Game;
import Model.GameListener;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Power;
import Model.PowerUse;
import Model.Powers;
import Model.Question;
import Model.Surprise;
import Model.Trace;
import Model.TurnPhase;
import View.Screen;
import View.ui.Anim;
import View.ui.OldLook;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * The screen of a running game: the board on the left and a side panel on
 * the right. It listens to the game (Observer) and redraws when something
 * changes. It doesn't decide anything about the rules.
 */
public final class GameScreen extends Screen implements GameListener, Playable {

    /** What the screen asks the controller to do. */
    public interface Actions {
        void roll();

        /** A person rolls for "Who starts first". */
        void rollForStart();

        void pick(Piece piece);

        /** The answer to the open question: 0-3 for A-D, -1 if the time ran out. */
        void answer(int chosen);

        /** Esc or the Pause button (P-CTL-2). */
        void pause();

        void resume();

        /** Quit from the pause menu, after the second confirmation. */
        void quit();

        /** The player uses the power of the guardian. */
        default void usePower(PowerUse use) { }

        /** One of the two players of the last duel answers: 0-3 for A-D. */
        default void answerDuel(Player player, int chosen) { }

        /** Nobody was right in the last duel, and its time is over. */
        default void duelTimeUp() { }

        /** The time for this roll or choice ran out: the computer does it for the player. */
        default void timeUp() { }
    }

    private final Game game;
    private final BoardLight frame;
    private final Actions actions;
    private final Sequencer sequencer = new Sequencer();
    private final BoardView boardView;
    /** 1 on a person's turn; smaller (faster) on a computer's turn. */
    private double pace = 1;
    private final GameSide side;
    private final GameScenes scenes;
    private final GamePowers powers;
    private final PictureSaver saver;
    private final GameCards cards;
    private final GameStart start;
    private final PauseMenu pauseMenu;
    /** The close pictures of the film camera; null when it is turned off. */
    private final FilmLayer filmLayer;
    private final GameDice dice;
    private final GameHints hints;
    private final GameMoves moves;
    /** The x-ray, and the look of iteration 3. */
    private final GameLooks looks;
    /** The time for each roll and each choice in Blitz, whatever the option says. */
    private static final int BLITZ_SECONDS = 10;
    private final TurnTimer turnTimer;
    /** The last seconds of a turn in Blitz. */
    private final Countdown countdown;
    private final TipCard tips = new TipCard();
    private final GameMusic music;
    /** The player shown on the turn card. It changes only after the animations before it are done. */
    private Player shown;

    public GameScreen(Game game, BoardLight frame, Actions actions) {
        this.game = game;
        this.frame = frame;
        this.actions = actions;
        this.shown = game.currentPlayer();
        this.boardView = new BoardView(game);
        boardView.setWeather(Settings.weather());
        this.turnTimer = new TurnTimer(game.isBlitz() ? BLITZ_SECONDS : Settings.turnTime().seconds(),
                () -> System.nanoTime() / 1_000_000, this::timePassed, this::timeUp);
        this.countdown = new Countdown(boardView::wallIn);
        this.side = new GameSide(game, () -> shown, this::speedChanged);
        side.turnCard().setTimer(turnTimer);
        this.dice = new GameDice(this, game, boardView, side);
        this.hints = new GameHints(game);
        this.powers = new GamePowers(this, game, boardView, side, actions::usePower);
        this.music = new GameMusic(game);
        game.addListener(this);

        GameKeys keys = new GameKeys(this);
        JComponent panel = side.build(keys, actions::pause);
        filmLayer = Settings.on(Settings.Flag.FILM_CAMERA) ? new FilmLayer(boardView, panel, boardView::skipFilm) : null;
        if (filmLayer != null) {
            boardView.setFilm(filmLayer::moved);
        }
        GameStage stage = new GameStage(boardView, panel, filmLayer);
        cards = new GameCards(game, boardView, tips, actions::answer);
        moves = new GameMoves(this, game, side, music, filmLayer != null);
        looks = new GameLooks(this, side, dice, tips, filmLayer != null);
        scenes = new GameScenes(game, boardView, new DuelScene(duelAnswers(), this::isPaused), looks::isOld, side::isSilent);
        pauseMenu = new PauseMenu(game::isStarted, actions::resume, actions::quit);
        start = new GameStart(this, game, frame, pauseMenu, stage::paintGame);
        start.onRoll(actions::rollForStart);
        saver = new PictureSaver(this, game, boardView, pauseMenu);
        cards.addTo(stage, start);
        scenes.addTo(stage, stage::paintGame, stage::paintSeen);
        stage.addOnBoard(dice.layer(), countdown);
        stage.addOnTop(tips, pauseMenu, looks.layer());
        add(stage, BorderLayout.CENTER);

        side.dice().onRoll(this::onRollPressed);
        side.rollButton().onClick(this::onRollPressed);
        boardView.onPick(this::onPiecePicked);
        keys.bindAll();
    }

    private DuelScene.Answers duelAnswers() {
        return new DuelScene.Answers() {
            @Override
            public void answer(Player player, int chosen) {
                actions.answerDuel(player, chosen);
            }

            @Override
            public void timeUp() {
                actions.duelTimeUp();
            }
        };
    }

    void savePicture(File chosen, BufferedImage board) {
        saver.save(chosen, board);
    }

    PauseMenu pauseMenu() {
        return pauseMenu;
    }

    public BoardView boardView() {
        return boardView;
    }

    public Sequencer sequencer() {
        return sequencer;
    }

    @Override
    public void paint(Graphics g) {
        if (looks.isOld()) {
            OldLook.paint(() -> super.paint(g));
        } else {
            super.paint(g);
        }
    }

    /** Space or Enter: skips the open scene, closes the open card, or rolls the dice. */
    void rollOrGoOn() {
        if (isPaused() || scenes.skip()) {
            return;
        }
        if (filmLayer != null && boardView.film().isClose()) {
            boardView.skipFilm();
        } else if (start.isOpen()) {
            start.roll();
        } else if (!cards.goOn()) {
            pickOrRoll();
        }
    }

    private void pickOrRoll() {
        if (boardView.chosen() != null) {
            onPiecePicked(boardView.chosen());
        } else {
            onRollPressed();
        }
    }

    void choosePiece(int step) {
        if (!game.isPaused() && sequencer.isIdle()) {
            boardView.chooseNext(step);
        }
    }

    void pickOrAnswer(int number) {
        if (game.isPaused()) {
            return;
        }
        if (scenes.isDuel()) {
            scenes.pressDuel(number, false);
        } else if (cards.isAsking()) {
            cards.choose(number);
        } else if (number < game.piecesEach()) {
            onPiecePicked(game.movedBy(game.currentPlayer()).pieces().get(number));
        }
    }

    /** A-D: only an answer, never a piece. */
    void answer(int number) {
        if (!game.isPaused()) {
            cards.choose(number);
        }
    }

    /** Esc pauses, and in the pause menu it resumes or leaves the quit question (P-CTL-2). */
    void pauseOrGoBack() {
        if (scenes.skipLong()) {
            return;
        }
        if (!isPaused()) {
            actions.pause();
        } else if (pauseMenu.isConfirmingQuit()) {
            pauseMenu.confirm(false);
        } else {
            actions.resume();
        }
    }

    /** The look goes over to iteration 3 or back: no key does anything now. */
    boolean isChangingLook() {
        return looks.isBusy();
    }

    void closeTips() {
        tips.close();
    }

    GameScenes scenes() {
        return scenes;
    }

    /** The guardian was clicked, or P. */
    void onPower() {
        powers.press();
    }

    private void onPiecePicked(Piece piece) {
        if (powers.isAiming()) {
            if (!isPaused()) {
                powers.aimAt(piece);
            }
            return;
        }
        // a piece that can't move is ignored, the highlights stay; after a push-back
        // surprise the glowing opponent pieces can be picked
        boolean choosing = game.phase() == TurnPhase.CHOOSE_MOVE || game.phase() == TurnPhase.CHOOSE_PUSH_TARGET;
        if (!game.isPaused() && !game.currentPlayer().isComputer() && choosing
                && sequencer.isIdle() && boardView.isMovable(piece)) {
            boardView.clearMovable();
            actions.pick(piece);
        } else if (choosing && !game.isPaused() && sequencer.isIdle() && !game.currentPlayer().isComputer()) {
            Sfx.get().play(Sfx.Sound.BLOCKED); // this piece can't move
        }
    }

    private void onRollPressed() {
        if (!powers.isAiming() && !game.isPaused() && !game.currentPlayer().isComputer() && game.phase() == TurnPhase.ROLL
                && sequencer.isIdle()) {
            setRollEnabled(false);
            actions.roll();
        }
    }

    /** A saved game goes on: first what happened last. Nobody starts now, so the opening line stays out. */
    public void showRecap() {
        scenes.leaveOutOpening();
        if (!game.recentLog().isEmpty()) {
            sequencer.add(done -> cards.openRecap(done));
        }
    }

    /**
     * Called by the controller when the animations are done and the player
     * can act. Turns on the controls that fit the current phase.
     */
    public void showPhase() {
        powers.stopAiming();
        powers.show(shown, !game.isPaused() && !game.currentPlayer().isComputer());
        if (game.isPaused()) {
            stopControls(); // they come back on Resume
        } else if (game.inDuel()) {
            // both players answer on the scene; it is nobody's turn
            stopControls();
            setHint("Last duel");
        } else if (game.currentPlayer().isComputer() && game.phase() != TurnPhase.GAME_OVER) {
            // US-19: the controller plays this turn; the person waits and watches
            stopControls();
            setHint(game.currentPlayer().name() + " (computer) is playing...");
            repaintPlayers();
        } else {
            showTurn();
        }
    }

    private void stopControls() {
        setRollEnabled(false);
        boardView.clearMovable();
    }

    private void repaintPlayers() {
        side.turnCard().repaint();
        side.players().repaint();
    }

    /** A person can act: the button, the glowing pieces, the hint and the time. */
    private void showTurn() {
        TurnPhase phase = game.phase();
        if (phase == TurnPhase.ROLL) {
            side.dice().setMultiplier(dice.nextMultiplier());
        }
        setRollEnabled(phase == TurnPhase.ROLL);
        if (phase == TurnPhase.ROLL && game.currentPlayer() == shown && game.lastRoll() != null
                && game.lastRoll().isSix() && !game.nextRollIsBonus()) {
            // the six was used: say what it gives now instead of keeping "Six! ... or bring a piece out"
            side.showResult("You rolled a six: roll again", Theme.GOLD);
        }
        if (phase == TurnPhase.CHOOSE_MOVE) {
            boardView.setMovable(game.legalMoves());
        } else if (phase == TurnPhase.CHOOSE_PUSH_TARGET) {
            // the opponent pieces that can be pushed back glow; the click picks one
            boardView.setMovable(game.pushTargets().stream()
                    .map(p -> new Move(p, p.position(), p.position())).toList());
        } else {
            boardView.clearMovable();
        }
        setHint(hints.text());
        if (phase != TurnPhase.ANSWER_QUESTION && phase != TurnPhase.GAME_OVER) {
            turnTimer.go();
        }
        tips.first(powers.isReady() ? TipCard.Tip.POWER : hints.tip());
        repaintPlayers();
    }

    /** The game waits for something new, so the player gets the whole time again. */
    @Override
    public void phaseChanged(TurnPhase phase) {
        turnTimer.renew();
        timePassed();
        tips.close();
    }

    private void timePassed() {
        side.turnCard().repaint();
        countdown.show(game.isBlitz() && turnTimer.isRunning() ? (int) turnTimer.secondsLeft() : 0);
    }

    private void timeUp() {
        powers.stopAiming();
        setRollEnabled(false);
        boardView.clearMovable();
        side.log("Time is up, the computer plays for " + game.currentPlayer().name());
        actions.timeUp();
    }

    void setRollEnabled(boolean enabled) {
        dice.setEnabled(enabled);
    }

    boolean isPaused() {
        return game.isPaused() || start.isPaused();
    }

    // ------------------------------------------------------------------ who starts first

    /** "Who starts first" lies over everything with its own picture of the board. */
    @Override
    public boolean coversBackdrop() {
        return true;
    }

    /** How fast this player's rolls and turns are shown: computers at the chosen computer speed. */
    double paceOf(Player player) {
        return side.paceOf(player);
    }

    /** Everything before the first turn. */
    public GameStart start() {
        return start;
    }

    // ------------------------------------------------------------------ the three-minute tour

    /** How long {@link #showWeather} takes. */
    public static final int WEATHER_MILLIS = (int) (WeatherLayer.showSeconds() * 1000);

    private boolean tour;
    /** The show turns the old look on, which the tour doesn't have. */
    private boolean showsOldLook;

    /** This is the tour: no tips, and nothing is said about saving. */
    public void asTour() {
        tour = true;
        tips.silence();
        pauseMenu.whenQuit("This game is not kept. Y quits, Esc keeps playing.");
    }

    /** One moment of the talk: like the tour, and the lines at the start of a game stay out. */
    public void asMoment() {
        asTour();
        scenes.leaveOutStart();
    }

    @Override
    public boolean isResting() {
        return !isPaused() && sequencer.isIdle() && !looks.isBusy() && !dice.isHeld();
    }

    @Override
    public boolean cardWaits() {
        return !isPaused() && cards.waits();
    }

    @Override
    public void closeCard() {
        cards.closeByItself();
    }

    @Override
    public void pressRoll() {
        onRollPressed();
    }

    @Override
    public void pressPiece(Piece piece) {
        onPiecePicked(piece);
    }

    @Override
    public void pressAnswer(int answer) {
        cards.choose(answer);
    }

    /** Uses the power of the player, like P and a click on the first piece it can be used on. */
    public void pressPower() {
        if (!powers.isAiming()) {
            onPower();
        }
        if (powers.isAiming()) {
            onPiecePicked(game.powerUses().get(0).piece());
        }
    }

    /** Turns the x-ray on or off, like X. */
    public void pressXray() {
        if (!isPaused() && !scenes.isFlying() && !start.isOpen()) {
            looks.turnXray();
        }
    }

    /** Goes to the look of iteration 3 or back, like L. The show may do it, though it is a tour. */
    public void pressOldLook() {
        showsOldLook = true;
        onOldLook();
    }

    /** L: the lecturer is coming. */
    void onOldLook() {
        // powers, teams, the duel and the tour are newer than that, so they have no old look
        boolean known = !powers.areOn() && !game.teams().areOn() && (!tour || showsOldLook);
        if (known && game.isStarted() && !isPaused() && !scenes.isFlying() && !start.isOpen()
                && !cards.isRecapOpen() && !scenes.isDuel()) {
            looks.turnOld();
        }
    }

    public boolean isOldLook() {
        return looks.isOld();
    }

    /** The flight over this board, also if it was seen before. {@code done} runs after it. */
    public void playFlight(Runnable done) {
        scenes.fly(done);
    }

    /** One weather after the other, each for a few seconds, whatever is chosen in the options. */
    public void showWeather() {
        boardView.showWeather();
    }

    /** The mouse takes the dice, shakes them and throws them on the board. */
    public void throwDice() {
        dice.throwByItself();
    }

    /** Somebody reads the controls: like the pause, but a film that runs goes on. */
    @Override
    public Runnable takeBreak() {
        if (isPaused() || scenes.isPlaying() || looks.isBusy()) {
            return () -> { };
        }
        actions.pause();
        return () -> {
            if (isPaused()) {
                actions.resume();
            }
        };
    }

    /** A game that is still being played is not kept if the window closes (like Quit, P-CTL-2). */
    @Override
    public String leaveWarning() {
        if (game.phase() == Model.TurnPhase.GAME_OVER || tour) {
            return null;
        }
        return game.isStarted() ? "This game is kept: Continue on Home goes on with it." : "This game didn't start yet.";
    }

    @Override
    public void ahead(Graphics2D g) {
        DamascusArt.preload();
        for (Player p : game.players()) {
            // the faces of the side panel
            DamascusArt.medallion(g, p.color(), 40, 40, 34);
        }
        boardView.paintRoom(g, getWidth(), getHeight());
        boardView.ahead(g);
        StartRollCard.ahead(g, game.players(), getWidth(), getHeight());
    }

    @Override
    public void onShow() {
        Kept.letGo("gate/"); // Home makes its scene again behind the light
        boardView.playIntro();
        boardView.setTurn(game.currentPlayer().color());
        boardView.setAmbient(!game.isPaused());
        side.runClock(true);
        music.begin();
        frame.focusBackdrop(game.currentPlayer().color());
    }

    @Override
    public void onHide() {
        side.runClock(false);
        Sfx.get().score(null);
        looks.closeXray();
        turnTimer.renew();
        boardView.setAmbient(false);
        cards.drop();
        start.drop();
        tips.close();
        scenes.close();
        boardView.hold(false);
        if (filmLayer != null) {
            boardView.rest();
        }
        pauseMenu.close();
        side.dice().arm(false, Theme.CHALK);
        dice.putBack();
        looks.close();
        game.removeListener(this);
        sequencer.clear();
        frame.focusBackdrop(null);
    }

    // ------------------------------------------------------------------ game events (Observer)
    // Each event is queued, so the player sees them in the order they happened.

    @Override
    public void turnStarted(Player player) {
        sequencer.add(done -> {
            shown = player;
            scenes.turnStarted();
            // a computer's turn is shown faster, so people don't wait long (US-19)
            pace = side.paceOf(player);
            boardView.setPace(pace);
            side.clearResult();
            boardView.hideTip();
            frame.focusBackdrop(player.color());
            boardView.setTurn(player.color());
            powers.show(shown, false);
            side.turnCard().flash();
            Sfx.get().play(Sfx.Sound.TURN, 0.6f, 1f + player.color().ordinal() * 0.06f);
            setRollEnabled(false);
            side.players().repaint();
            boardView.repaint();
            LineCutIn.Line line = scenes.lineAtTurn(player);
            if (line != null) {
                Anim.delay(260, () -> scenes.speak(player, line, done));
            } else {
                Anim.delay((int) (260 * pace), done);
            }
        });
    }

    @Override
    public void rolled(Player player, DiceRoll roll) {
        Trace.here();
        PlayerColor castle = game.movedBy(player).color();
        boolean gift = powers.areOn() && roll.isSix() && game.powers().stateOf(player.color()) == Powers.State.WAITING;
        sequencer.add(done -> {
            setRollEnabled(false);
            side.clearResult();
            dice.play(roll, pace, () -> {
                side.showResult(roll);
                if (roll.isSix()) {
                    boardView.lookAtCastle(castle);
                }
                moves.showRolled(player, roll, gift, powers.areOn(), done);
            });
        });
    }

    /** A roll with no move: say so before the next player's turn starts (usability test). */
    @Override
    public void noMove(Player player, String reason) {
        sequencer.add(done -> {
            side.showResult(reason.contains("third six") ? "Third six: the roll is cancelled" : "No move: the turn passes", Theme.GOLD);
            setHint(player.isComputer() ? player.name() + " can't move" : "No move this time");
            side.turnCard().repaint();
            Anim.delay((int) (1300 * pace), done);
        });
    }

    @Override
    public void pieceMoved(Piece piece, int from, int to) {
        Trace.here();
        boolean safe = to >= 0 && to < game.board().finishIndex() && game.squareOf(piece).isProtected();
        if (powers.takesThrow(piece)) {
            sequencer.add(powers.throwBack(piece, to));
        } else {
            sequencer.add(done -> moves.move(piece, from, to, safe, done));
        }
    }

    /** The first six of a player: the guardian comes and brings the power. */
    @Override
    public void powerGained(Player player, Power power) {
        sequencer.add(done -> scenes.playPower(player, power, () -> {
            powers.gained(player, power, player == shown);
            done.run();
        }));
    }

    @Override
    public void powerUsed(Player player, Power power, Piece piece) {
        Trace.here();
        powers.expectThrow(power, piece);
        sequencer.add(done -> powers.play(power, piece, player == shown, done));
    }

    @Override
    public void shieldEnded(Piece piece) {
        sequencer.add(done -> {
            powers.dropShield();
            done.run();
        });
    }

    /** All four guardians, one after the other, for the show; {@code done} runs after them. */
    public void playGuardians(Runnable done) {
        scenes.playGuardians(done);
    }

    @Override
    public void playerFinished(Player player, int rank) {
        Trace.here();
        sequencer.add(done -> {
            side.players().repaint();
            side.turnCard().flash();
            boardView.toast(player.name() + " finished in place " + rank, Theme.GOLD);
            Anim.delay((int) (600 * Math.max(0.5, pace)),
                    rank == 1 ? () -> scenes.speak(player, LineCutIn.Line.WIN, done) : done);
        });
    }

    /** With teams: this player is home and plays for the partner from now on. */
    @Override
    public void helpStarted(Player player, Player partner) {
        sequencer.add(done -> {
            side.players().repaint();
            side.turnCard().flash();
            boardView.toast(player.name() + " plays for " + partner.name() + " now", Theme.GOLD);
            Anim.delay((int) (900 * Math.max(0.5, pace)), done);
        });
    }

    @Override
    public void teamWon(Player first, Player second) {
        sequencer.add(done -> {
            side.players().repaint();
            scenes.playTeamWon(first, second, done);
        });
    }

    @Override
    public void captured(Piece attacker, Piece victim) {
        Trace.here();
        moves.capture(attacker, victim);
    }

    /** Opens the question card once the move onto the question square was shown (P-QUE-3). */
    @Override
    public void questionAsked(Player player, Piece piece, Question question) {
        Trace.here();
        sequencer.add(done -> {
            cards.ask(player, question);
            done.run();
        });
    }

    /** Shows the surprise card once the move onto the surprise square was shown (P-SUR-1). */
    @Override
    public void surpriseOpened(Player player, Piece piece, Surprise surprise) {
        Trace.here();
        sequencer.add(done -> cards.open(player, surprise, pace, done));
        if (scenes.takesHunt(surprise)) {
            sequencer.add(done -> scenes.playFilm(FilmScene.Film.PURSUIT, done));
        }
    }

    /** The four heroes beat the alligator; {@code done} runs after it. */
    public void playFinal(Runnable done) {
        // the winners are seen in the look of today
        looks.today(() -> {
            music.won();
            scenes.playFilm(FilmScene.Film.FINAL, done);
        });
    }

    /** The step die of a push-back surprise: shown under the dice like a roll. */
    @Override
    public void pushBackRolled(Player player, Piece target, int die, int steps) {
        sequencer.add(done -> {
            side.showResult("Push back: rolled " + die + ", " + target + " goes back " + steps, Theme.GOLD);
            Anim.delay((int) (500 * pace), done);
        });
    }

    /** Shows or hides the pause menu right away, not after the queued animations (P-CTL-2). */
    @Override
    public void pauseChanged(boolean paused) {
        boardView.setAmbient(!paused);
        if (paused) {
            turnTimer.hold();
            countdown.show(0);
            cards.pause();
            pauseMenu.open();
            setRollEnabled(false);
            boardView.clearMovable();
            setHint("Paused (Esc to resume)");
        } else {
            pauseMenu.close();
            cards.resume();
            sequencer.whenIdle(this::showPhase);
        }
    }

    /**
     * Shows the result and the right answer (P-QUE-4). The question move is
     * played only after the player pressed Continue.
     */
    @Override
    public void questionAnswered(Player player, Question question, int chosen, boolean correct) {
        Trace.here();
        sequencer.add(done -> cards.showResult(player, question, chosen, correct, pace, done));
    }

    /** A computer player's answer, shown on the question card (US-19). */
    public void computerAnswer(int chosen) {
        cards.computerChoose(chosen);
    }

    /** The last duel begins: the board stands still until it is decided. */
    @Override
    public void duelStarted(Player left, Player right, Question question) {
        sequencer.add(looks::today); // the duel is newer than the old look
        sequencer.add(done -> scenes.openDuel(left, right, question, done));
    }

    @Override
    public void duelAnswered(Player player, Question question, int chosen, boolean correct) {
        sequencer.add(done -> {
            scenes.answerDuel(player, chosen, correct);
            done.run();
        });
    }

    @Override
    public void duelEnded(Player winner, Question question) {
        sequencer.add(done -> scenes.finishDuel(winner, done));
    }

    /** What a computer will answer in the last duel, and after how much time. */
    public void computerInDuel(Player player, int millis, int chosen) {
        scenes.computerInDuel(player, millis, chosen);
    }

    @Override
    public void log(String message) {
        sequencer.add(done -> {
            side.log(message);
            Anim.delay((int) (350 * pace), done);
        });
    }

    /** Short help text under the current player's name. */
    public void setHint(String text) {
        side.setHint(text);
    }

    /** How fast the current turn is shown: 1 = normal, smaller = faster. */
    public double pace() {
        return looks.paceWithXray(pace);
    }

    /** The same without the X-ray, which only makes the computers wait longer. */
    double turnPace() {
        return pace;
    }

    /** Another computer speed was chosen, maybe in the middle of a computer's turn. */
    private void speedChanged() {
        if (shown != null && shown.isComputer()) {
            pace = side.paceOf(shown);
            boardView.setPace(pace);
        }
    }
}
