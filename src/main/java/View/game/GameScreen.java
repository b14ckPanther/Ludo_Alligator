package View.game;

import View.ui.Kept;
import Model.DiceRoll;
import Model.Game;
import Model.GameListener;
import Model.Move;
import Model.MultiplierDie;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Power;
import Model.PowerUse;
import Model.Powers;
import Model.Question;
import Model.Surprise;
import Model.StartRoll;
import Model.Trace;
import Model.TurnPhase;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.OldLook;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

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
    private final DiceView.Hand hand;
    private final GameSide side;
    private final GameScenes scenes;
    private final GamePowers powers;
    private final PictureSaver saver;
    private final QuestionDialog questionDialog;
    private final SurpriseCard surpriseCard = new SurpriseCard();
    private final StartRollCard startRollCard = new StartRollCard();
    private final RecapCard recapCard = new RecapCard();
    /** True while "Who starts first" is paused; the game itself has not started yet then. */
    private boolean startRollPaused;
    private final PauseMenu pauseMenu;
    /** The close pictures of the film camera; null when it is turned off. */
    private final FilmLayer filmLayer;
    /** The dice while they are in the hand of the player or fly over the board. */
    private final ThrowLayer throwLayer;
    /** The key L: the look of iteration 3, and back. */
    private final LookSwitch looks = new LookSwitch(this, new OldStage());
    /** The time for each roll and each choice in Blitz, whatever the option says. */
    private static final int BLITZ_SECONDS = 10;
    private final TurnTimer turnTimer;
    /** The last seconds of a turn in Blitz. */
    private final Countdown countdown;
    private final TipCard tips = new TipCard();
    /** With the X-ray the computers wait longer, so what they did can be read. */
    private static final double XRAY_PACE = 3;
    private final GameMusic music;
    private Xray xray;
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
        this.powers = new GamePowers(this, game, boardView, side, actions::usePower);
        this.music = new GameMusic(game);
        game.addListener(this);

        GameKeys keys = new GameKeys(this);
        JComponent panel = side.build(keys, actions::pause);
        JPanel base = basePanel(panel);
        filmLayer = Settings.on(Settings.Flag.FILM_CAMERA) ? new FilmLayer(boardView, panel, boardView::skipFilm) : null;
        if (filmLayer != null) {
            boardView.setFilm(filmLayer::moved);
        }
        questionDialog = new QuestionDialog(actions::answer);
        startRollCard.onRoll(actions::rollForStart);
        // the picture of the board fills the whole window, so the backdrop is not painted under it
        startRollCard.behind(base::paint);
        scenes = new GameScenes(game, boardView, new DuelScene(duelAnswers(), this::isPaused), looks::isOld, side::isSilent);
        throwLayer = new ThrowLayer(boardView);
        pauseMenu = new PauseMenu(game::isStarted, actions::resume, actions::quit);
        saver = new PictureSaver(this, game, boardView, pauseMenu);
        add(layers(base), BorderLayout.CENTER);

        hand = new ThrowingHand();
        side.dice().onRoll(this::onRollPressed);
        side.dice().canBeThrown(hand);
        side.dice().setMultiplier(game.difficulty().diceStrategy().multiplier());
        side.rollButton().onClick(this::onRollPressed);
        boardView.onPick(this::onPiecePicked);
        keys.bindAll();
    }

    /** The room with the board and the side panel. */
    private JPanel basePanel(JComponent panel) {
        JPanel base = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D room = (Graphics2D) g.create();
                boardView.paintRoom(room, getWidth(), getHeight());
                room.dispose();
            }
        };
        base.setOpaque(false);
        // the board goes to the edges of the window; only the side panel keeps its distance
        base.setBorder(BorderFactory.createEmptyBorder());
        base.add(boardView, BorderLayout.CENTER);
        panel.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 10, 0, 18, 18));
        base.add(panel, BorderLayout.EAST);
        return base;
    }

    /** Everything that lies over the board and the side panel, the pause menu over all of it. */
    private JLayeredPane layers(JPanel base) {
        JLayeredPane layers = new JLayeredPane() {
            @Override
            public void doLayout() {
                for (Component c : getComponents()) {
                    c.setBounds(0, 0, getWidth(), getHeight());
                }
            }
        };
        layers.add(base, JLayeredPane.DEFAULT_LAYER);
        layers.add(questionDialog, JLayeredPane.MODAL_LAYER);
        layers.add(surpriseCard, JLayeredPane.MODAL_LAYER);
        layers.add(startRollCard, JLayeredPane.MODAL_LAYER);
        layers.add(recapCard, JLayeredPane.MODAL_LAYER);
        scenes.addTo(layers, base::paint, g -> {
            if (filmLayer != null && filmLayer.isVisible()) {
                filmLayer.paintNow(g);
            } else {
                base.paint(g);
            }
        });
        if (filmLayer != null) {
            layers.add(filmLayer, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 1));
        }
        layers.add(throwLayer, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 2));
        layers.add(countdown, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 1));
        layers.add(tips, Integer.valueOf(JLayeredPane.MODAL_LAYER + 1));
        layers.add(pauseMenu, JLayeredPane.POPUP_LAYER);
        layers.add(looks, JLayeredPane.DRAG_LAYER);
        return layers;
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

    /** The mouse takes the dice from the side panel and throws them on the board. */
    private final class ThrowingHand implements DiceView.Hand {
        @Override
        public void grab(Point at, double size) {
            tips.close();
            throwLayer.take(over(at), size, game.nextRollIsBonus() ? MultiplierDie.ULTRA_BOOST
                    : game.difficulty().diceStrategy().multiplier());
        }

        @Override
        public void drag(Point at) {
            throwLayer.move(over(at));
        }

        @Override
        public void release(Point at) {
            letGo(over(at));
        }

        private Point over(Point at) {
            return SwingUtilities.convertPoint(side.dice(), at, throwLayer);
        }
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

    /** X: the board turns to glass and shows the classes that run. X again turns it back. */
    private void onXray() {
        if (isPaused() || scenes.isFlying() || startRollCard.isOpen() || looks.isOld()) {
            return;
        }
        if (xray == null) {
            xray = new Xray(boardView::wake);
            XrayList list = new XrayList(xray);
            side.addXray(list);
            boardView.setXray(xray, list::update);
        }
        xray.turn(!xray.isOn());
        side.showInfo(xray.isOn());
        Sfx.get().play(Sfx.Sound.SAFE, 0.6f, xray.isOn() ? 0.75f : 0.6f);
        boardView.repaint();
    }

    /** L: the lecturer is coming. The same game with the look of iteration 3, and L again brings today's back. */
    void onOldLook() {
        // powers, teams, the duel and the tour are newer than that, so they have no old look
        boolean known = !powers.areOn() && !game.teams().areOn() && (!tour || showsOldLook);
        if (known && game.isStarted() && !isPaused() && !scenes.isFlying() && !startRollCard.isOpen()
                && !recapCard.isOpen() && !scenes.isDuel()) {
            looks.turn();
        }
    }

    private final class OldStage implements LookSwitch.Stage {
        @Override
        public Runnable ahead(double scale) {
            return boardView.oldAhead(getWidth(), getHeight(), scale);
        }

        @Override
        public void look(boolean old) {
            if (old && xray != null && xray.isOn()) {
                xray.turn(false);
                side.showInfo(false);
            }
            if (!throwLayer.isThrown()) {
                putDiceBack();
            }
            side.dice().canBeThrown(old ? null : hand);
            tips.rest(old);
            boardView.hideToast();
            boardView.setOld(old);
            OldLook.fonts(GameScreen.this, old);
        }

        /** A scene is skipped first, and dice in the air land first. */
        @Override
        public boolean isFree() {
            boolean scene = scenes.isInGame();
            if (scene) {
                rollOrGoOn();
            }
            boolean close = filmLayer != null && !boardView.film().atRest();
            if (close) {
                boardView.skipFilm();
            }
            return !scene && !close && !throwLayer.isThrown() && !throwLayer.isFlying();
        }
    }

    @Override
    public void paint(Graphics g) {
        if (looks.isOld()) {
            OldLook.paint(() -> super.paint(g));
        } else {
            super.paint(g);
        }
    }

    /** Space or Enter: skips the open scene, closes the open card, or rolls the side.dice(). */
    void rollOrGoOn() {
        if (isPaused() || scenes.skip()) {
            return;
        }
        if (filmLayer != null && boardView.film().isClose()) {
            boardView.skipFilm();
        } else if (startRollCard.isOpen()) {
            startRollCard.roll();
        } else if (recapCard.isOpen()) {
            recapCard.close();
        } else if (questionDialog.isShowingResult()) {
            questionDialog.pressContinue();
        } else if (surpriseCard.isOpen()) {
            surpriseCard.close();
        } else if (boardView.chosen() != null) {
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
        } else if (questionDialog.isAsking()) {
            questionDialog.choose(number);
        } else if (number < game.piecesEach()) {
            onPiecePicked(game.movedBy(game.currentPlayer()).pieces().get(number));
        }
    }

    /** A-D: only an answer, never a piece. */
    void answer(int number) {
        if (!game.isPaused()) {
            questionDialog.choose(number);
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

    /** The hand let go of the dice: over the side panel they go back to their place, else it is a roll. */
    private void letGo(Point at) {
        if (!throwLayer.isHolding()) {
            return;
        }
        if (at.x >= boardView.getX() && at.x < boardView.getX() + boardView.getWidth()) {
            throwLayer.letGo(at);
            onRollPressed();
        }
        if (!throwLayer.isFlying()) {
            putDiceBack(); // nobody can roll now
        }
    }

    private void putDiceBack() {
        throwLayer.drop();
        side.dice().putBack();
    }

    /** A saved game goes on: first what happened last. Nobody starts now, so the opening line stays out. */
    public void showRecap() {
        scenes.leaveOutOpening();
        if (!game.recentLog().isEmpty()) {
            sequencer.add(done -> recapCard.open(game, done));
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
            // the controls come back on Resume
            setRollEnabled(false);
            boardView.clearMovable();
            return;
        }
        if (game.inDuel()) {
            // both players answer on the scene; it is nobody's turn
            setRollEnabled(false);
            boardView.clearMovable();
            setHint("Last duel");
            return;
        }
        if (game.currentPlayer().isComputer() && game.phase() != TurnPhase.GAME_OVER) {
            // US-19: the controller plays this turn; the person waits and watches
            setRollEnabled(false);
            boardView.clearMovable();
            setHint(game.currentPlayer().name() + " (computer) is playing...");
            side.turnCard().repaint();
            side.players().repaint();
            return;
        }
        boolean canRoll = game.phase() == TurnPhase.ROLL;
        if (canRoll) {
            // the surprise extra roll uses the UltraBoost die on every level
            side.dice().setMultiplier(game.nextRollIsBonus() ? MultiplierDie.ULTRA_BOOST
                    : game.difficulty().diceStrategy().multiplier());
        }
        setRollEnabled(canRoll);
        if (canRoll && game.currentPlayer() == shown && game.lastRoll() != null && game.lastRoll().isSix()
                && !game.nextRollIsBonus()) {
            // the six was used: say what it gives now instead of keeping "Six! ... or bring a piece out"
            side.showResult("You rolled a six: roll again", Theme.GOLD);
        }
        if (game.phase() == TurnPhase.CHOOSE_MOVE) {
            boardView.setMovable(game.legalMoves());
        } else if (game.phase() == TurnPhase.CHOOSE_PUSH_TARGET) {
            // the opponent pieces that can be pushed back glow; the click picks one
            boardView.setMovable(game.pushTargets().stream()
                    .map(p -> new Move(p, p.position(), p.position())).toList());
        } else {
            boardView.clearMovable();
        }
        // with teams a player with all pieces home plays for the partner
        String partner = game.isHelping(game.currentPlayer()) ? game.movedBy(game.currentPlayer()).name() : null;
        setHint(switch (game.phase()) {
            case ROLL -> game.nextRollIsBonus() ? "Surprise: roll the UltraBoost dice (Space)" : partner != null
                    ? "Roll for " + partner + " (Space)" : "Roll the dice (Space)";
            case CHOOSE_MOVE -> partner != null ? "Pick a glowing piece of " + partner : game.isBlitz() ? "Pick a glowing piece (1-2 or arrows)" : "Pick a glowing piece (1-4 or arrows)";
            case ANSWER_QUESTION -> "Answer the question (1-4 or A-D)";
            case CHOOSE_PUSH_TARGET -> "Pick a piece to push back (arrows, Enter)";
            case GAME_OVER -> "Game over";
        });
        if (game.phase() != TurnPhase.ANSWER_QUESTION && game.phase() != TurnPhase.GAME_OVER) {
            turnTimer.go();
        }
        tips.first(powers.isReady() ? TipCard.Tip.POWER : switch (game.phase()) {
            case ROLL -> game.nextRollIsBonus() ? null : TipCard.Tip.ROLL;
            case CHOOSE_MOVE -> TipCard.Tip.MOVE;
            case ANSWER_QUESTION -> TipCard.Tip.QUESTION;
            case CHOOSE_PUSH_TARGET -> TipCard.Tip.PUSH;
            case GAME_OVER -> null;
        });
        side.turnCard().repaint();
        side.players().repaint();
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
        if (!enabled && throwLayer.isHolding()) {
            putDiceBack(); // the time is up, or somebody paused
        }
        side.rollButton().setEnabled(enabled);
        side.rollButton().accent(Theme.player(shown.color()));
        side.dice().arm(enabled, Theme.player(shown.color()));
    }

    boolean isPaused() {
        return game.isPaused() || startRollPaused;
    }

    // ------------------------------------------------------------------ who starts first

    /** The first new game on a board begins with a flight over it. False if there is none. */
    public boolean flyIn(Runnable done) {
        return scenes.flyIn(done);
    }

    /** With teams the four men face each other first, two against two; else {@code done} runs at once. */
    public void presentTeams(Runnable done) {
        scenes.presentTeams(done);
    }

    /** Opens "Who starts first" over the board. */
    public void openStartRoll(StartRoll start) {
        setRollEnabled(false);
        // the board rests behind the card: it is painted once, as a picture
        boardView.setAmbient(false);
        startRollCard.open(start, game.players());
        frame.updateBackdrop();
    }

    public void awaitStartRoll(Player player) {
        startRollCard.await(player);
    }

    public void playStartRoll(Player player, int number, Runnable done) {
        startRollCard.play(player, number, startPace(player), done);
    }

    public void showStartTie(List<Player> tied) {
        startRollCard.showTie(tied);
    }

    public void showStarter(Player winner) {
        startRollCard.showWinner(winner);
    }

    public void closeStartRoll(Runnable done) {
        startRollCard.close(() -> {
            boardView.setAmbient(true);
            frame.updateBackdrop();
            done.run();
        });
    }

    /** "Who starts first" lies over everything with its own picture of the board. */
    @Override
    public boolean coversBackdrop() {
        return true;
    }

    /** Opens or closes the pause menu before the game has started. */
    public void pauseStartRoll(boolean paused) {
        startRollPaused = paused;
        scenes.skipStart();
        if (paused) {
            pauseMenu.open();
        } else {
            pauseMenu.close();
        }
    }

    /** Computer players roll for the start at the chosen computer speed too. */
    public double startPace(Player player) {
        return side.paceOf(player);
    }

    // ------------------------------------------------------------------ the three-minute tour

    private static final int THROW_MILLIS = 1200;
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
        return !isPaused() && sequencer.isIdle() && !looks.isBusy() && !throwLayer.isHolding();
    }

    @Override
    public boolean cardWaits() {
        return !isPaused() && (questionDialog.isShowingResult() || surpriseCard.isOpen());
    }

    @Override
    public void closeCard() {
        if (questionDialog.isShowingResult()) {
            questionDialog.pressContinue();
        } else {
            surpriseCard.closeByItself();
        }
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
        questionDialog.choose(answer);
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
        onXray();
    }

    /** Goes to the look of iteration 3 or back, like L. The show may do it, though it is a tour. */
    public void pressOldLook() {
        showsOldLook = true;
        onOldLook();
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

    /** The mouse takes the dice, shakes them and throws them on the board, with the events of a real one. */
    public void throwDice() {
        Point from = new Point(side.dice().getWidth() / 2, side.dice().getHeight() / 2);
        Point to = SwingUtilities.convertPoint(boardView, boardView.getWidth() / 2, boardView.getHeight() / 2, side.dice());
        mouse(MouseEvent.MOUSE_PRESSED, from);
        Anim.run(THROW_MILLIS, Anim.Ease.LINEAR, t -> mouse(MouseEvent.MOUSE_DRAGGED, HandPath.at(from, to, t)),
                () -> mouse(MouseEvent.MOUSE_RELEASED, HandPath.at(from, to, 1)));
    }

    private void mouse(int what, Point at) {
        side.dice().dispatchEvent(new MouseEvent(side.dice(), what, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, at.x, at.y,
                1, false, MouseEvent.BUTTON1));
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
        if (xray != null) {
            xray.close();
        }
        turnTimer.renew();
        boardView.setAmbient(false);
        questionDialog.close();
        surpriseCard.setVisible(false);
        startRollCard.drop();
        recapCard.drop();
        tips.close();
        scenes.close();
        boardView.hold(false);
        if (filmLayer != null) {
            boardView.rest();
        }
        pauseMenu.close();
        side.dice().arm(false, Theme.CHALK);
        putDiceBack();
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
            side.dice().setMultiplier(roll.kind());
            Runnable rolled = () -> showRolled(player, roll, castle, gift, done);
            if (throwLayer.isThrown()) {
                throwLayer.fly(roll, () -> {
                    side.dice().show(roll);
                    rolled.run();
                });
            } else {
                side.dice().play(roll, pace, rolled);
            }
        });
    }

    /** The dice lie still: what they mean, and the scene of a six. One scene is enough for one six. */
    private void showRolled(Player player, DiceRoll roll, PlayerColor castle, boolean gift, Runnable done) {
        side.showResult(roll);
        if (roll.isSix()) {
            boardView.lookAtCastle(castle);
        }
        // with powers a guardian comes when it brings one, and at no other six
        boolean firstSix = !gift && scenes.takesFirstSix(player, roll.isSix());
        boolean guarded = !powers.areOn() && roll.isSix() && !firstSix && scenes.guardianComes(player);
        Anim.delay((int) ((roll.isSix() ? 380 : 220) * pace), firstSix ? () -> scenes.speak(player, LineCutIn.Line.SIX, done)
                : guarded ? () -> scenes.playGuardian(player.color(), done) : done);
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
            return;
        }
        sequencer.add(done -> walk(piece, from, to, () -> {
            side.players().repaint();
            if (to == game.board().finishIndex()) {
                boardView.toast(nameOf(piece.color()) + " brought a piece home", Theme.player(piece.color()));
                music.pieceHome();
            }
            if (safe && Guardian.on()) {
                boardView.guard(piece, to);
            }
            done.run();
        }));
    }

    /** With the film camera a move ends when the whole board is seen again, but before a capture it stays close. */
    private void walk(Piece piece, int from, int to, Runnable done) {
        if (filmLayer == null) {
            boardView.animateMove(piece, from, to, done);
            return;
        }
        // later: whether a capture follows is only known after this event
        SwingUtilities.invokeLater(() -> boardView.animateMove(piece, from, to, () -> {
            if (boardView.film().isClose()) {
                done.run();
            } else {
                boardView.whenStill(done);
            }
        }));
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
        boolean scene = scenes.hasCapture(attacker.color());
        boolean slow = scene && scenes.isNextCaptureSlow();
        if (filmLayer != null && !slow) {
            boardView.expectCapture(attacker);
        }
        if (scene) {
            scenes.countCapture(attacker.color());
            sequencer.add(done -> scenes.playCapture(attacker.color(), victim.color(), slow, done));
        }
        sequencer.add(done -> {
            music.captured();
            boardView.toast(nameOf(attacker.color()) + " captured " + nameOf(victim.color()) + "!",
                    Theme.player(attacker.color()));
            boardView.animateCapture(attacker, victim, done);
        });
    }

    private String nameOf(PlayerColor color) {
        for (Player p : game.players()) {
            if (p.color() == color) {
                return p.name();
            }
        }
        return color.displayName();
    }

    /** Opens the question card once the move onto the question square was shown (P-QUE-3). */
    @Override
    public void questionAsked(Player player, Piece piece, Question question) {
        Trace.here();
        sequencer.add(done -> {
            boardView.hideTip();
            questionDialog.ask(player, question);
            if (game.isPaused()) {
                questionDialog.pause(); // paused during the move animation: the 45 s wait for Resume
            }
            done.run();
        });
    }

    /** Shows the surprise card once the move onto the surprise square was shown (P-SUR-1). */
    @Override
    public void surpriseOpened(Player player, Piece piece, Surprise surprise) {
        Trace.here();
        sequencer.add(done -> {
            boardView.hideTip();
            surpriseCard.open(player, surprise, pace, () -> {
                tips.close();
                done.run();
            });
            if (!player.isComputer()) {
                tips.first(TipCard.Tip.SURPRISE);
            }
            if (player.isComputer()) {
                whenPlaying((int) (2600 * pace), surpriseCard::closeByItself);
            }
        });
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
            questionDialog.pause();
            pauseMenu.open();
            setRollEnabled(false);
            boardView.clearMovable();
            setHint("Paused (Esc to resume)");
        } else {
            pauseMenu.close();
            questionDialog.resume();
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
        sequencer.add(done -> {
            questionDialog.showResult(question, chosen, correct, done);
            if (player.isComputer()) {
                whenPlaying((int) (1800 * pace), questionDialog::pressContinue);
            }
        });
    }

    /** A computer player's answer, shown on the question card (US-19). */
    public void computerAnswer(int chosen) {
        questionDialog.computerChoose(chosen);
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

    /** Runs the action after the delay, but waits while the game is paused. */
    private void whenPlaying(int millis, Runnable action) {
        Anim.delay(millis, () -> {
            if (game.isPaused()) {
                whenPlaying(300, action);
            } else {
                action.run();
            }
        });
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
        return xray != null && xray.isOn() ? Math.max(pace, XRAY_PACE) : pace;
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
