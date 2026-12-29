package View.game;

import View.ui.Kept;
import View.ui.Turned;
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
import Model.SavedGame;
import Model.StartRoll;
import Model.Trace;
import Model.TurnPhase;
import View.GamePicture;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Surface;
import View.ui.Text;
import View.ui.Segmented;
import View.ui.OldLook;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
    /** How fast computer turns are shown: Normal, Fast and Turbo. */
    private static final double[] COMPUTER_PACE = {0.6, 0.3, 0.1};
    private static final String[] SPEED_NAMES = {"Normal", "Fast", "Turbo"};
    /** The room between "Computer" and the choice of its speed. */
    private static final int SPEED_GAP = 12;
    /** The chosen computer speed; it is kept for the next game. -1 = not chosen yet. */
    private static int chosenSpeed = -1;
    private int computerSpeed;
    private final DiceView dice = new DiceView();
    private final DiceView.Hand hand;
    /** The number of the scene pictures of this game. */
    private final int pictures;
    private final GameButton rollButton = new GameButton("Roll the dice", Icon.DICE, GameButton.Variant.ACCENT);
    private final JLabel rollResult = Text.label(" ", Theme.ui(600, 14f), Theme.CHALK);
    private final JLabel clockLabel = Text.label("00:00", Theme.mono(600, 20f), Theme.CHALK);
    private final Timer clockTimer;
    private final TurnCard turnCard;
    private final PlayerList players;
    private final GameLog feed = new GameLog();
    /** The side panel. It takes the width of the scroll area, so nothing is cut off on the right. */
    private final JPanel side = new SidePanel();
    private final CardLayout infoCards = new CardLayout();
    private final JPanel info = new JPanel(infoCards);
    private final QuestionDialog questionDialog;
    private final SurpriseCard surpriseCard = new SurpriseCard();
    private final StartRollCard startRollCard = new StartRollCard();
    private final RecapCard recapCard = new RecapCard();
    /** The anime scene of a capture, only on the Damascus board. */
    private final CaptureCutIn cutIn = new CaptureCutIn();
    private final FilmScene film = new FilmScene();
    private final Flight flight;
    private final DuelScene duel;
    /** Only seen in a game with teams. */
    private final TeamScene teamScene = new TeamScene();
    private final LineCutIn lineCutIn = new LineCutIn();
    private final Guardian guardian = new Guardian();
    private final GuardianWatch watch = new GuardianWatch();
    /** The lines said in this game: opening, turn and six are said once, by one player. */
    private final Set<LineCutIn.Line> said = EnumSet.noneOf(LineCutIn.Line.class);
    /** Whose capture scene was shown in this game. */
    private final Set<PlayerColor> captureShown = EnumSet.noneOf(PlayerColor.class);
    /** The hunt is shown for the first bad surprise of a game only. */
    private boolean huntShown;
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
    /** Only in a game with powers; null in a normal game. */
    private final PowerLayer powerLayer;
    private final PowerButton powerButton = new PowerButton(this::onPower);
    /** True while the player chooses the piece for the power. */
    private boolean aiming;
    /** The piece the phoenix or the shark throws; its next move is one high jump. */
    private Piece thrown;
    /** With the X-ray the computers wait longer, so what they did can be read. */
    private static final double XRAY_PACE = 3;
    private final GameMusic music;
    private Xray xray;
    private boolean showingKey;
    /** The player shown on the turn card. It changes only after the animations before it are done. */
    private Player shown;

    public GameScreen(Game game, BoardLight frame, Actions actions) {
        this.game = game;
        this.frame = frame;
        this.actions = actions;
        this.boardView = new BoardView(game);
        boardView.setWeather(Settings.weather());
        this.turnTimer = new TurnTimer(game.isBlitz() ? BLITZ_SECONDS : Settings.turnTime().seconds(),
                () -> System.nanoTime() / 1_000_000, this::timePassed, this::timeUp);
        this.countdown = new Countdown(boardView::wallIn);
        this.turnCard = new TurnCard(() -> shown);
        turnCard.setTimer(turnTimer);
        powerLayer = game.powers().areOn() ? new PowerLayer(boardView) : null;
        if (powerLayer != null) {
            boardView.setLayer(powerLayer);
            powerLayer.shield(game.powers().shielded());
            turnCard.setPower(powerButton);
        }
        this.players = new PlayerList(game, () -> shown);
        this.shown = game.currentPlayer();
        this.music = new GameMusic(game);
        game.addListener(this);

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
        JComponent panel = buildSide();
        panel.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 10, 0, 18, 18));
        base.add(panel, BorderLayout.EAST);
        filmLayer = Settings.on(Settings.Flag.FILM_CAMERA) ? new FilmLayer(boardView, panel, boardView::skipFilm) : null;
        if (filmLayer != null) {
            boardView.setFilm(filmLayer::moved);
        }
        // the question card lies over the board and the side panel
        questionDialog = new QuestionDialog(actions::answer);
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
        layers.add(cutIn, JLayeredPane.MODAL_LAYER);
        layers.add(lineCutIn, JLayeredPane.MODAL_LAYER);
        layers.add(guardian, JLayeredPane.MODAL_LAYER);
        layers.add(film, JLayeredPane.MODAL_LAYER);
        duel = new DuelScene(new DuelScene.Answers() {
            @Override
            public void answer(Player player, int chosen) {
                actions.answerDuel(player, chosen);
            }

            @Override
            public void timeUp() {
                actions.duelTimeUp();
            }
        }, this::isPaused);
        layers.add(duel, JLayeredPane.MODAL_LAYER);
        layers.add(teamScene, JLayeredPane.MODAL_LAYER);
        flight = new Flight(boardView::pictureIn);
        boardView.weatherWaitsFor(flight::isOpen);
        layers.add(flight, JLayeredPane.MODAL_LAYER);
        pictures = CaptureCutIn.prepare(game.players().stream().map(Player::color).toList());
        startRollCard.onRoll(actions::rollForStart);
        // the picture of the board fills the whole window, so the backdrop is not painted under it
        startRollCard.behind(base::paint);
        cutIn.behind(g -> {
            if (filmLayer != null && filmLayer.isVisible()) {
                filmLayer.paintNow(g);
            } else {
                base.paint(g);
            }
        });
        if (filmLayer != null) {
            layers.add(filmLayer, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 1));
        }
        lineCutIn.behind(base::paint);
        guardian.behind(base::paint);
        duel.behind(base::paint);
        teamScene.behind(base::paint);
        throwLayer = new ThrowLayer(boardView);
        layers.add(throwLayer, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 2));
        layers.add(countdown, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 1));
        layers.add(tips, Integer.valueOf(JLayeredPane.MODAL_LAYER + 1));
        // the pause menu lies over everything, the question card included
        pauseMenu = new PauseMenu(game::isStarted, actions::resume, actions::quit);
        layers.add(pauseMenu, JLayeredPane.POPUP_LAYER);
        pauseMenu.offerPicture(this::canBePicture, this::savePicture);
        layers.add(looks, JLayeredPane.DRAG_LAYER);
        add(layers, BorderLayout.CENTER);

        dice.onRoll(this::onRollPressed);
        hand = new DiceView.Hand() {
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
                return SwingUtilities.convertPoint(dice, at, throwLayer);
            }
        };
        dice.canBeThrown(hand);
        dice.setMultiplier(game.difficulty().diceStrategy().multiplier());
        boardView.onPick(this::onPiecePicked);
        rollButton.onClick(this::onRollPressed);
        clockTimer = new Timer(250, e -> clockLabel.setText(Theme.formatDuration(game.clock().elapsedMillis() / 1000)));
        bindKeys();
    }

    /** An open question stays in the bank of this computer, so the picture waits until it is answered. */
    private boolean canBePicture() {
        return game.isStarted() && game.phase() != TurnPhase.GAME_OVER && game.phase() != TurnPhase.ANSWER_QUESTION;
    }

    /** The board as it is seen now, without the side panel. */
    BufferedImage boardPicture() {
        double k = 1520.0 / Math.max(1, boardView.getWidth());
        BufferedImage out = new BufferedImage(1520, Math.max(1, (int) Math.round(boardView.getHeight() * k)),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.scale(k, k);
        g.translate(-boardView.getX(), 0);
        boardView.paintRoom(g, getWidth(), getHeight());
        g.translate(boardView.getX(), 0);
        boardView.paintAll(g);
        g.dispose();
        return out;
    }

    private void savePicture() {
        FileDialog dialog = new FileDialog((Frame) SwingUtilities.getWindowAncestor(this),
                Words.say("Save as a picture"), FileDialog.SAVE);
        dialog.setFile("Ludo game " + LocalDate.now() + ".png");
        dialog.setVisible(true);
        if (dialog.getFile() != null) {
            savePicture(new File(dialog.getDirectory(), dialog.getFile()), boardPicture());
        }
    }

    /** Puts the game into a picture. The file is written on a side thread, the window doesn't wait for it. */
    void savePicture(File chosen, BufferedImage board) {
        File file = chosen.getName().toLowerCase(Locale.ROOT).endsWith(".png") ? chosen
                : new File(chosen.getParentFile(), chosen.getName() + ".png");
        SavedGame now = game.snapshot();
        pauseMenu.pictureButton().setEnabled(false);
        Thread writer = new Thread(() -> {
            boolean done;
            try {
                done = ImageIO.write(GamePicture.draw(board, now), "png", file);
            } catch (IOException e) {
                done = false; // a full disk or a folder that can't be written
            }
            boolean good = done;
            SwingUtilities.invokeLater(() -> {
                pauseMenu.pictureButton().setEnabled(true);
                pauseMenu.say(good ? "The picture is saved. Drop it on Home, here or on another computer, and the game goes on."
                        : "The picture couldn't be saved. Try another folder.");
            });
        }, "game-picture");
        writer.setDaemon(true);
        writer.start();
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

    private JComponent buildSide() {
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(0, Words.rightToLeft() ? 0 : 14, 0, Words.rightToLeft() ? 14 : 0));

        // top row: game time on the left, a button on the right that swaps the log and the board key
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel clockBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        clockBox.setOpaque(false);
        clockBox.add(new IconLabel(Icon.CLOCK));
        clockBox.add(clockLabel);
        top.add(clockBox, BorderLayout.WEST);
        GameButton keyButton = new GameButton("Board key", Icon.QUESTION, GameButton.Variant.SECONDARY).size(34, 13f);
        keyButton.setFocusable(false); // Space must roll the dice, not press this button
        keyButton.setToolTipText(Words.say("Board key or game log (K)"));
        bindKey("K", "boardKey", keyButton::press);
        keyButton.onClick(() -> {
            showingKey = !showingKey;
            infoCards.show(info, showingKey ? "key" : "log");
            keyButton.setText(showingKey ? "Game log" : "Board key");
        });
        GameButton pauseButton = new GameButton("", Icon.PAUSE, GameButton.Variant.SECONDARY).size(34, 13f);
        pauseButton.setFocusable(false);
        pauseButton.getAccessibleContext().setAccessibleName(Words.say("Pause"));
        pauseButton.setToolTipText(Words.say("Pause (Esc)"));
        pauseButton.onClick(actions::pause);
        JPanel keyBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        keyBox.setOpaque(false);
        keyBox.add(keyButton);
        keyBox.add(pauseButton);
        top.add(keyBox, BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        addToSide(top);
        // how fast the computer players play; only shown when a computer plays (US-19)
        computerSpeed = chosenSpeed >= 0 ? chosenSpeed : (allComputers() ? 1 : 0);
        if (game.players().stream().anyMatch(Player::isComputer)) {
            addToSide(speedRow());
        }
        addToSide(turnCard);
        addToSide(diceTray());
        addToSide(players);

        info.setOpaque(false);
        info.add(feed, "log");
        BoardKey key = new BoardKey(game.difficulty());
        int infoHeight = Math.max(200, key.getPreferredSize().height);
        info.add(key, "key");
        info.setPreferredSize(new Dimension(360, infoHeight));
        info.setMaximumSize(new Dimension(Integer.MAX_VALUE, infoHeight));
        addToSide(info);
        side.add(Box.createVerticalGlue());

        // on small windows the side panel can scroll
        Turned.round(side);
        JScrollPane scroll = Text.scroll(side);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(398, 10));
        return scroll;
    }

    private JComponent diceTray() {
        Surface tray = new Surface(new BorderLayout(), 24);
        tray.setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        String rule = switch (game.difficulty()) {
            case EASY -> "Easy: move the number on the die";
            case MEDIUM -> "<html>Medium: you move the step die times (Boost die - 1).<br>"
                    + "A Boost of 1 means no move. Home column: step die only.</html>";
            case HARD -> "<html>Hard: you move the step die times (UltraBoost die - 1).<br>"
                    + "An UltraBoost of 1 means no move. Home column: step die only.</html>";
        };
        tray.add(Hint.of(rule, Theme.ui(600, 12.5f), Theme.CHALK_FAINT), BorderLayout.NORTH);
        dice.setPreferredSize(new Dimension(300, 100));
        tray.add(dice, BorderLayout.CENTER);
        JPanel under = new JPanel();
        under.setOpaque(false);
        under.setLayout(new BoxLayout(under, BoxLayout.Y_AXIS));
        under.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        rollResult.setAlignmentX(Component.CENTER_ALIGNMENT);
        rollResult.setHorizontalAlignment(JLabel.CENTER);
        rollResult.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        under.add(rollResult);
        under.add(Box.createVerticalStrut(10));
        rollButton.size(50, 16f);
        rollButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        under.add(rollButton);
        tray.add(under, BorderLayout.SOUTH);
        tray.setMaximumSize(new Dimension(Integer.MAX_VALUE, tray.getPreferredSize().height));
        return tray;
    }

    /** The keys of the game (SRS 3.1.1). */
    private void bindKeys() {
        // Q in the pause menu asks, Y quits
        bindKey("Q", "quit", () -> {
            if (isPaused()) {
                pauseMenu.confirm(true);
            }
        });
        bindKey("Y", "quitYes", pauseMenu::quitIfAsked);
        bindKey("SPACE", "roll", this::rollOrGoOn);
        bindKey("ENTER", "roll", this::rollOrGoOn);
        // keys 1-4 pick the current player's piece with that number, or answer A-D
        // while a question is open; A-D answer too
        for (int i = 1; i <= 4; i++) {
            int number = i - 1;
            bindKey(String.valueOf(i), "piece" + i, () -> pickOrAnswer(number));
            String letter = String.valueOf(Question.letter(number));
            bindKey(letter, "answer" + letter, () -> {
                if (!game.isPaused()) {
                    questionDialog.choose(number);
                }
            });
        }
        // the keys of the right player in the last duel, also on the number pad
        for (int i = 0; i < DuelScene.RIGHT_KEYS.length; i++) {
            int number = i;
            Runnable answer = () -> {
                if (duel.isOpen()) {
                    duel.press(number, true);
                }
            };
            bindKey(DuelScene.RIGHT_KEYS[i], "duel" + i, answer);
            bindKey("NUMPAD" + DuelScene.RIGHT_KEYS[i], "duel" + i, answer);
        }
        // the arrows go through the pieces that can be picked, Space or Enter picks
        bindKey("RIGHT", "nextPiece", () -> choosePiece(1));
        bindKey("DOWN", "nextPiece", () -> choosePiece(1));
        bindKey("LEFT", "pieceBefore", () -> choosePiece(-1));
        bindKey("UP", "pieceBefore", () -> choosePiece(-1));
        bindKey("P", "power", this::onPower);
        bindKey("X", "xray", this::onXray);
        bindKey("L", "oldLook", this::onOldLook);
        bindKey("ESCAPE", "pause", this::pauseOrGoBack);
    }

    /** X: the board turns to glass and shows the classes that run. X again turns it back. */
    private void onXray() {
        if (isPaused() || flight.isOpen() || startRollCard.isOpen() || looks.isOld()) {
            return;
        }
        if (xray == null) {
            xray = new Xray(boardView::wake);
            XrayList list = new XrayList(xray);
            info.add(list, "xray");
            boardView.setXray(xray, list::update);
        }
        xray.turn(!xray.isOn());
        infoCards.show(info, xray.isOn() ? "xray" : showingKey ? "key" : "log");
        Sfx.get().play(Sfx.Sound.SAFE, 0.6f, xray.isOn() ? 0.75f : 0.6f);
        boardView.repaint();
    }

    /** L: the lecturer is coming. The same game with the look of iteration 3, and L again brings today's back. */
    private void onOldLook() {
        // powers, teams, the duel and the tour are newer than that, so they have no old look
        boolean known = powerLayer == null && !game.teams().areOn() && (!tour || showsOldLook);
        if (known && game.isStarted() && !isPaused() && !flight.isOpen() && !startRollCard.isOpen()
                && !recapCard.isOpen() && !duel.isOpen()) {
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
                infoCards.show(info, showingKey ? "key" : "log");
            }
            if (!throwLayer.isThrown()) {
                putDiceBack();
            }
            dice.canBeThrown(old ? null : hand);
            tips.rest(old);
            boardView.hideToast();
            boardView.setOld(old);
            OldLook.fonts(GameScreen.this, old);
        }

        /** A scene is skipped first, and dice in the air land first. */
        @Override
        public boolean isFree() {
            boolean scene = film.isOpen() || cutIn.isOpen() || lineCutIn.isOpen() || guardian.isOpen();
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

    /** Space or Enter: skips the open scene, closes the open card, or rolls the dice. */
    private void rollOrGoOn() {
        if (isPaused()) {
            return;
        }
        if (flight.isOpen()) {
            flight.skip();
        } else if (teamScene.isOpen()) {
            teamScene.skip();
        } else if (film.isOpen()) {
            film.skip();
        } else if (duel.isOpen()) {
            duel.skip();
        } else if (cutIn.isOpen()) {
            cutIn.skip();
        } else if (lineCutIn.isOpen()) {
            lineCutIn.skip();
        } else if (guardian.isOpen()) {
            guardian.skip();
        } else if (filmLayer != null && boardView.film().isClose()) {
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

    private void choosePiece(int step) {
        if (!game.isPaused() && sequencer.isIdle()) {
            boardView.chooseNext(step);
        }
    }

    private void pickOrAnswer(int number) {
        if (game.isPaused()) {
            return;
        }
        if (duel.isOpen()) {
            duel.press(number, false);
        } else if (questionDialog.isAsking()) {
            questionDialog.choose(number);
        } else if (number < game.piecesEach()) {
            onPiecePicked(game.movedBy(game.currentPlayer()).pieces().get(number));
        }
    }

    /** Esc pauses, and in the pause menu it resumes or leaves the quit question (P-CTL-2). */
    private void pauseOrGoBack() {
        if (flight.isOpen()) {
            flight.skip();
        } else if (teamScene.isOpen()) {
            teamScene.skip();
        } else if (film.isOpen()) {
            film.skip();
        } else if (!isPaused()) {
            actions.pause();
        } else if (pauseMenu.isConfirmingQuit()) {
            pauseMenu.confirm(false);
        } else {
            actions.resume();
        }
    }

    private void bindKey(String key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!looks.isBusy()) {
                    action.run();
                }
            }
        });
    }

    /** The guardian was clicked, or P: use the power, or first choose a piece for it. A second time takes it back. */
    private void onPower() {
        if (isPaused() || game.currentPlayer().isComputer() || !sequencer.isIdle()) {
            return;
        }
        if (aiming) {
            showPhase();
            return;
        }
        List<PowerUse> uses = game.powerUses();
        if (uses.isEmpty()) {
            if (powerButton.isVisible()) {
                Sfx.get().play(Sfx.Sound.BLOCKED);
            }
            return;
        }
        tips.close();
        if (uses.get(0).piece() == null) {
            setRollEnabled(false);
            boardView.clearMovable();
            actions.usePower(uses.get(0));
            return;
        }
        aiming = true;
        setRollEnabled(false);
        boardView.setMovable(uses.stream().map(u -> new Move(u.piece(), u.piece().position(), u.piece().position())).toList());
        setHint("Choose a piece (P goes back)");
        Sfx.get().play(Sfx.Sound.CLICK);
    }

    /** The piece for the power was chosen. */
    private void aimAt(Piece piece) {
        PowerUse use = game.powerUses().stream().filter(u -> u.piece() == piece).findFirst().orElse(null);
        if (use == null || !sequencer.isIdle()) {
            Sfx.get().play(Sfx.Sound.BLOCKED);
            return;
        }
        aiming = false;
        boardView.clearMovable();
        actions.usePower(use);
    }

    /** The guardian on the turn card: seen while the player still has the power, bright when it can be used now. */
    private void showPower(boolean usable) {
        if (powerLayer != null) {
            boolean has = game.powers().stateOf(shown.color()) == Powers.State.READY;
            powerButton.show(has ? Power.of(shown.color()) : null, has && usable && !game.powerUses().isEmpty());
            turnCard.repaint();
        }
    }

    private void onPiecePicked(Piece piece) {
        if (aiming) {
            if (!isPaused()) {
                aimAt(piece);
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
        if (!aiming && !game.isPaused() && !game.currentPlayer().isComputer() && game.phase() == TurnPhase.ROLL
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
        dice.putBack();
    }

    /** A saved game goes on: first what happened last. Nobody starts now, so the opening line stays out. */
    public void showRecap() {
        said.add(LineCutIn.Line.OPENING);
        if (!game.recentLog().isEmpty()) {
            sequencer.add(done -> recapCard.open(game, done));
        }
    }

    /**
     * Called by the controller when the animations are done and the player
     * can act. Turns on the controls that fit the current phase.
     */
    public void showPhase() {
        aiming = false;
        showPower(!game.isPaused() && !game.currentPlayer().isComputer());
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
            turnCard.repaint();
            players.repaint();
            return;
        }
        boolean canRoll = game.phase() == TurnPhase.ROLL;
        if (canRoll) {
            // the surprise extra roll uses the UltraBoost die on every level
            dice.setMultiplier(game.nextRollIsBonus() ? MultiplierDie.ULTRA_BOOST
                    : game.difficulty().diceStrategy().multiplier());
        }
        setRollEnabled(canRoll);
        if (canRoll && game.currentPlayer() == shown && game.lastRoll() != null && game.lastRoll().isSix()
                && !game.nextRollIsBonus()) {
            // the six was used: say what it gives now instead of keeping "Six! ... or bring a piece out"
            rollResult.setText("You rolled a six: roll again");
            rollResult.setForeground(Theme.GOLD);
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
        tips.first(powerButton.isReady() ? TipCard.Tip.POWER : switch (game.phase()) {
            case ROLL -> game.nextRollIsBonus() ? null : TipCard.Tip.ROLL;
            case CHOOSE_MOVE -> TipCard.Tip.MOVE;
            case ANSWER_QUESTION -> TipCard.Tip.QUESTION;
            case CHOOSE_PUSH_TARGET -> TipCard.Tip.PUSH;
            case GAME_OVER -> null;
        });
        turnCard.repaint();
        players.repaint();
    }

    /** The game waits for something new, so the player gets the whole time again. */
    @Override
    public void phaseChanged(TurnPhase phase) {
        turnTimer.renew();
        timePassed();
        tips.close();
    }

    private void timePassed() {
        turnCard.repaint();
        countdown.show(game.isBlitz() && turnTimer.isRunning() ? (int) turnTimer.secondsLeft() : 0);
    }

    private void timeUp() {
        aiming = false;
        setRollEnabled(false);
        boardView.clearMovable();
        feed.add("Time is up, the computer plays for " + game.currentPlayer().name());
        actions.timeUp();
    }

    private void setRollEnabled(boolean enabled) {
        if (!enabled && throwLayer.isHolding()) {
            putDiceBack(); // the time is up, or somebody paused
        }
        rollButton.setEnabled(enabled);
        rollButton.accent(Theme.player(shown.color()));
        dice.arm(enabled, Theme.player(shown.color()));
    }

    private boolean isPaused() {
        return game.isPaused() || startRollPaused;
    }

    // ------------------------------------------------------------------ who starts first

    /** The first new game on a board begins with a flight over it. False if there is none. */
    public boolean flyIn(Runnable done) {
        return flight.play(Settings.board(), game.board().size(), done);
    }

    /** With teams the four men face each other first, two against two; else {@code done} runs at once. */
    public void presentTeams(Runnable done) {
        List<Player> all = game.players();
        if (!game.teams().areOn()) {
            done.run();
            return;
        }
        boardView.setAmbient(false);
        teamScene.face(List.of(all.get(0), all.get(2), all.get(1), all.get(3)), () -> {
            boardView.setAmbient(true);
            done.run();
        });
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
        flight.skip(); // nobody misses it behind the menu
        teamScene.skip();
        if (paused) {
            pauseMenu.open();
        } else {
            pauseMenu.close();
        }
    }

    /** Computer players roll for the start at the chosen computer speed too. */
    public double startPace(Player player) {
        return player.isComputer() ? COMPUTER_PACE[computerSpeed] : 1;
    }

    /** Adds a part to the side panel, left aligned, with a gap after it. */
    public void addToSide(JComponent part) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        int at = side.getComponentCount();
        // keep the glue at the bottom if it is already there
        if (at > 0 && side.getComponent(at - 1) instanceof Box.Filler) {
            at--;
        }
        side.add(part, at);
        side.add(Box.createVerticalStrut(12), at + 1);
        side.revalidate();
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
        said.add(LineCutIn.Line.OPENING);
        said.add(LineCutIn.Line.TURN);
        watch.silence();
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
        if (!aiming) {
            onPower();
        }
        if (aiming) {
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
        flight.show(Settings.board(), game.board().size(), done);
    }

    /** One weather after the other, each for a few seconds, whatever is chosen in the options. */
    public void showWeather() {
        boardView.showWeather();
    }

    /** The mouse takes the dice, shakes them and throws them on the board, with the events of a real one. */
    public void throwDice() {
        Point from = new Point(dice.getWidth() / 2, dice.getHeight() / 2);
        Point to = SwingUtilities.convertPoint(boardView, boardView.getWidth() / 2, boardView.getHeight() / 2, dice);
        mouse(MouseEvent.MOUSE_PRESSED, from);
        Anim.run(THROW_MILLIS, Anim.Ease.LINEAR, t -> mouse(MouseEvent.MOUSE_DRAGGED, HandPath.at(from, to, t)),
                () -> mouse(MouseEvent.MOUSE_RELEASED, HandPath.at(from, to, 1)));
    }

    private void mouse(int what, Point at) {
        dice.dispatchEvent(new MouseEvent(dice, what, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, at.x, at.y,
                1, false, MouseEvent.BUTTON1));
    }

    /** Somebody reads the controls: like the pause, but a film that runs goes on. */
    @Override
    public Runnable takeBreak() {
        boolean scene = flight.isOpen() || teamScene.isOpen() || film.isOpen() || cutIn.isOpen() || lineCutIn.isOpen()
                || guardian.isOpen();
        if (isPaused() || scene || looks.isBusy()) {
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
        clockTimer.start();
        music.begin();
        frame.focusBackdrop(game.currentPlayer().color());
    }

    @Override
    public void onHide() {
        clockTimer.stop();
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
        cutIn.close();
        lineCutIn.close();
        guardian.close();
        film.close();
        duel.close();
        teamScene.close();
        flight.close();
        CaptureCutIn.letGo(pictures);
        boardView.hold(false);
        if (filmLayer != null) {
            boardView.rest();
        }
        pauseMenu.close();
        dice.arm(false, Theme.CHALK);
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
            watch.turnStarted();
            // a computer's turn is shown faster, so people don't wait long (US-19)
            pace = player.isComputer() ? COMPUTER_PACE[computerSpeed] : 1;
            boardView.setPace(pace);
            rollResult.setText(" ");
            boardView.hideTip();
            frame.focusBackdrop(player.color());
            boardView.setTurn(player.color());
            showPower(false);
            turnCard.flash();
            Sfx.get().play(Sfx.Sound.TURN, 0.6f, 1f + player.color().ordinal() * 0.06f);
            setRollEnabled(false);
            players.repaint();
            boardView.repaint();
            LineCutIn.Line line = LineCutIn.atTurn(said, player.isComputer());
            if (line != null) {
                said.add(line);
                Anim.delay(260, () -> speak(player, line, done));
            } else {
                Anim.delay((int) (260 * pace), done);
            }
        });
    }

    @Override
    public void rolled(Player player, DiceRoll roll) {
        Trace.here();
        // with powers a guardian comes when it brings one, and at no other six
        boolean powers = powerLayer != null;
        PlayerColor castle = game.movedBy(player).color();
        boolean gift = powers && roll.isSix() && game.powers().stateOf(player.color()) == Powers.State.WAITING;
        sequencer.add(done -> {
            setRollEnabled(false);
            rollResult.setText(" ");
            dice.setMultiplier(roll.kind());
            Runnable rolled = () -> {
                rollResult.setText(describe(roll));
                rollResult.setForeground(roll.isSix() ? Theme.GOLD : Theme.CHALK);
                if (roll.isSix()) {
                    boardView.lookAtCastle(castle);
                }
                boolean firstSix = !gift && LineCutIn.atRoll(said, roll.isSix(), silent(player));
                if (firstSix) {
                    said.add(LineCutIn.Line.SIX);
                }
                // one scene is enough for one six
                boolean guarded = !powers && roll.isSix() && !firstSix && Guardian.on() && !silent(player)
                        && watch.comesForSix(player.color());
                Anim.delay((int) ((roll.isSix() ? 380 : 220) * pace), firstSix ? () -> speak(player, LineCutIn.Line.SIX, done)
                        : guarded ? () -> showGuardian(player.color(), done) : done);
            };
            if (throwLayer.isThrown()) {
                throwLayer.fly(roll, () -> {
                    dice.show(roll);
                    rolled.run();
                });
            } else {
                dice.play(roll, pace, rolled);
            }
        });
    }

    /** A roll with no move: say so before the next player's turn starts (usability test). */
    @Override
    public void noMove(Player player, String reason) {
        sequencer.add(done -> {
            rollResult.setText(reason.contains("third six") ? "Third six: the roll is cancelled" : "No move: the turn passes");
            rollResult.setForeground(Theme.GOLD);
            setHint(player.isComputer() ? player.name() + " can't move" : "No move this time");
            turnCard.repaint();
            Anim.delay((int) (1300 * pace), done);
        });
    }

    @Override
    public void pieceMoved(Piece piece, int from, int to) {
        Trace.here();
        boolean safe = to >= 0 && to < game.board().finishIndex() && game.squareOf(piece).isProtected();
        boolean jumps = piece == thrown;
        thrown = null;
        if (jumps) {
            throwBack(piece, to);
            return;
        }
        sequencer.add(done -> walk(piece, from, to, () -> {
            players.repaint();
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

    /** One high jump back, instead of a walk over half of the board. The phoenix lands with its piece. */
    private void throwBack(Piece piece, int to) {
        boolean reborn = Power.of(piece.color()) == Power.REBIRTH && game.powers().stateOf(piece.color()) == Powers.State.USED
                && rebirthNow;
        rebirthNow = false;
        sequencer.add(done -> boardView.animateJump(piece, boardView.pointOf(piece), to, () -> {
            players.repaint();
            if (reborn) {
                sayPower(Power.REBIRTH, piece);
                powerLayer.come(Power.REBIRTH, piece, pace, done);
            } else {
                done.run();
            }
        }));
    }

    private boolean rebirthNow;

    private void sayPower(Power power, Piece piece) {
        boardView.toastAwayFrom(piece, game.players().stream().filter(p -> p.color() == power.color()).findFirst()
                .orElseThrow().name() + ": " + power.title(), Theme.player(power.color()));
    }

    /** The first six of a player: the guardian comes and brings the power. */
    @Override
    public void powerGained(Player player, Power power) {
        sequencer.add(done -> {
            Runnable next = () -> {
                boardView.toast(player.name() + " gets a power: " + power.title(), Theme.player(player.color()));
                if (player == shown) {
                    powerButton.show(power, false);
                    turnCard.repaint();
                }
                done.run();
            };
            if (Guardian.on() && !silent(player)) {
                watch.sceneShown();
                boardView.hideTip();
                boardView.hold(true);
                guardian.play(power.color(), power, () -> {
                    boardView.hold(false);
                    next.run();
                });
            } else {
                next.run();
            }
        });
    }

    @Override
    public void powerUsed(Player player, Power power, Piece piece) {
        Trace.here();
        if (power == Power.BITE || power == Power.REBIRTH) {
            thrown = piece;
            rebirthNow = power == Power.REBIRTH;
        }
        sequencer.add(done -> {
            boardView.hideTip();
            if (player == shown) {
                powerButton.show(null, false);
                setHint(power.title());
                turnCard.repaint();
            }
            if (power != Power.REBIRTH) {
                sayPower(power, piece);
            }
            switch (power) {
                case TRICK -> dice.trick(pace, done);
                case SHIELD -> powerLayer.come(power, piece, pace, () -> {
                    powerLayer.shield(piece);
                    done.run();
                });
                case BITE -> powerLayer.come(power, piece, pace, () -> {
                    boardView.burst(boardView.pointOf(piece), Theme.player(piece.color()));
                    done.run();
                });
                case REBIRTH -> Anim.delay((int) (300 * pace), done);
            }
        });
    }

    @Override
    public void shieldEnded(Piece piece) {
        sequencer.add(done -> {
            powerLayer.shield(null);
            done.run();
        });
    }

    /** The board stands still while the guardian is there. */
    private void showGuardian(PlayerColor color, Runnable done) {
        if (looks.isOld()) {
            done.run();
            return;
        }
        watch.sceneShown();
        boardView.hideTip();
        boardView.hold(true);
        guardian.play(color, () -> {
            boardView.hold(false);
            done.run();
        });
    }

    /** All four guardians, one after the other, for the show; {@code done} runs after them. */
    public void playGuardians(Runnable done) {
        guardians(0, done);
    }

    private void guardians(int from, Runnable done) {
        PlayerColor[] colors = PlayerColor.values();
        if (from == colors.length) {
            done.run();
        } else {
            showGuardian(colors[from], () -> guardians(from + 1, done));
        }
    }

    @Override
    public void playerFinished(Player player, int rank) {
        Trace.here();
        sequencer.add(done -> {
            players.repaint();
            turnCard.flash();
            boardView.toast(player.name() + " finished in place " + rank, Theme.GOLD);
            Anim.delay((int) (600 * Math.max(0.5, pace)),
                    rank == 1 ? () -> speak(player, LineCutIn.Line.WIN, done) : done);
        });
    }

    /** With teams: this player is home and plays for the partner from now on. */
    @Override
    public void helpStarted(Player player, Player partner) {
        sequencer.add(done -> {
            players.repaint();
            turnCard.flash();
            boardView.toast(player.name() + " plays for " + partner.name() + " now", Theme.GOLD);
            Anim.delay((int) (900 * Math.max(0.5, pace)), done);
        });
    }

    @Override
    public void teamWon(Player first, Player second) {
        sequencer.add(done -> {
            players.repaint();
            boardView.hideTip();
            boardView.hold(true);
            teamScene.won(first, second, () -> {
                boardView.hold(false);
                done.run();
            });
        });
    }

    @Override
    public void captured(Piece attacker, Piece victim) {
        Trace.here();
        boolean bulletTime = Quality.scenes() && CaptureCutIn.hasScene(captureShown, attacker.color())
                && CaptureCutIn.isSlow(captureShown);
        if (filmLayer != null && !bulletTime) {
            boardView.expectCapture(attacker);
        }
        if (Quality.scenes() && CaptureCutIn.hasScene(captureShown, attacker.color())) {
            boolean slow = CaptureCutIn.isSlow(captureShown);
            captureShown.add(attacker.color());
            sequencer.add(done -> {
                if (looks.isOld()) {
                    done.run();
                    return;
                }
                watch.sceneShown();
                boardView.hideTip();
                boardView.hold(true);
                cutIn.play(attacker.color(), victim.color(), slow, () -> {
                    boardView.hold(false);
                    done.run();
                });
            });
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
        if (!huntShown && !SurpriseCard.isGood(surprise)) {
            huntShown = true;
            sequencer.add(done -> playFilm(FilmScene.Film.PURSUIT, done));
        }
    }

    /** Computers at Turbo speed say nothing. */
    private boolean silent(Player player) {
        return player.isComputer() && computerSpeed == COMPUTER_PACE.length - 1;
    }

    /** The player says a line over the board. Computers at Turbo speed don't stop for it. */
    private void speak(Player player, LineCutIn.Line line, Runnable done) {
        if (silent(player) || looks.isOld()) {
            done.run();
            return;
        }
        watch.sceneShown();
        boardView.hideTip();
        boardView.hold(true);
        lineCutIn.play(player.color(), line, () -> {
            boardView.hold(false);
            done.run();
        });
    }

    /** The four heroes beat the alligator; {@code done} runs after it. */
    public void playFinal(Runnable done) {
        // the winners are seen in the look of today
        looks.today(() -> {
            music.won();
            playFilm(FilmScene.Film.FINAL, done);
        });
    }

    /** The board stands still under the film. */
    private void playFilm(FilmScene.Film which, Runnable done) {
        if (looks.isOld()) {
            done.run();
            return;
        }
        watch.sceneShown();
        boardView.hideTip();
        boardView.hold(true);
        film.play(which, () -> {
            boardView.hold(false);
            done.run();
        });
    }

    /** The step die of a push-back surprise: shown under the dice like a roll. */
    @Override
    public void pushBackRolled(Player player, Piece target, int die, int steps) {
        sequencer.add(done -> {
            rollResult.setText("Push back: rolled " + die + ", " + target + " goes back " + steps);
            rollResult.setForeground(Theme.GOLD);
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
        sequencer.add(done -> {
            watch.sceneShown();
            boardView.hideTip();
            boardView.hold(true);
            said.add(LineCutIn.Line.TURN); // one scene after the other would be too much
            duel.open(left, right, question, game.duel()::canAnswer, silent(left) && silent(right), done);
        });
    }

    @Override
    public void duelAnswered(Player player, Question question, int chosen, boolean correct) {
        sequencer.add(done -> {
            duel.answered(player, chosen, correct);
            done.run();
        });
    }

    @Override
    public void duelEnded(Player winner, Question question) {
        sequencer.add(done -> duel.finish(winner, () -> {
            boardView.hold(false);
            done.run();
        }));
    }

    /** What a computer will answer in the last duel, and after how much time. */
    public void computerInDuel(Player player, int millis, int chosen) {
        duel.computerWill(player, millis, chosen);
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

    /** The text under the dice, for example "4 x (Boost 3 - 1) = 8 squares". */
    static String describe(DiceRoll roll) {
        String squares = roll.moveSteps() == 1 ? " square" : " squares";
        String text = roll.hasMultiplier()
                ? roll.step() + " x (" + roll.kind().label() + " " + roll.multiplier() + " - 1) = " + roll.moveSteps() + squares
                : "Move " + roll.step() + squares;
        return roll.isSix() ? "Six! " + text + ", or bring a piece out" : text;
    }

    @Override
    public void log(String message) {
        sequencer.add(done -> {
            feed.add(message);
            Anim.delay((int) (350 * pace), done);
        });
    }

    // ------------------------------------------------------------------ side panel parts

    /** Short help text under the current player's name. */
    public void setHint(String text) {
        turnCard.setHint(text);
    }

    /** A row with a Normal / Fast / Turbo choice for the computer players. */
    private JComponent speedRow() {
        JPanel name = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        Segmented<Integer> speed = new Segmented<>(List.of(0, 1, 2), i -> SPEED_NAMES[i], computerSpeed) {
            /** Big letters make it wide: it takes only the room that "Computer" leaves. */
            @Override
            public Dimension getPreferredSize() {
                Dimension whole = super.getPreferredSize();
                int row = getParent() == null ? 0 : getParent().getWidth();
                int room = row - name.getPreferredSize().width - SPEED_GAP;
                return new Dimension(row > 0 ? Math.min(whole.width, room) : whole.width, whole.height);
            }
        };
        speed.setFocusable(false); // Space must roll the dice
        speed.getAccessibleContext().setAccessibleName(Words.say("Computer speed"));
        speed.setToolTipText(Words.say("Computer speed (S)"));
        bindKey("S", "computerSpeed", () -> speed.choose((speed.value() + 1) % SPEED_NAMES.length));
        speed.onChange(i -> {
            computerSpeed = i;
            chosenSpeed = i;
            if (shown != null && shown.isComputer()) {
                pace = COMPUTER_PACE[i];
                boardView.setPace(pace);
            }
        });
        JPanel row = new JPanel(new BorderLayout(SPEED_GAP, 0));
        row.setOpaque(false);
        name.setOpaque(false);
        name.add(new IconLabel(Icon.BOT));
        name.add(Text.label("Computer", Theme.ui(600, 13f), Theme.CHALK_DIM));
        row.add(name, BorderLayout.WEST);
        row.add(speed, BorderLayout.EAST);
        row.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        return row;
    }

    /** True when every player is played by the computer: then the game starts on Fast. */
    private boolean allComputers() {
        return game.players().stream().allMatch(Player::isComputer);
    }

    /** How fast the current turn is shown: 1 = normal, smaller = faster. */
    public double pace() {
        return xray != null && xray.isOn() ? Math.max(pace, XRAY_PACE) : pace;
    }
}
