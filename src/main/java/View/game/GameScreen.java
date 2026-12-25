package View.game;

import java.awt.Shape;
import View.ui.DamascusCard;
import Model.DiceRoll;
import Model.Game;
import Model.GameListener;
import Model.Move;
import Model.MultiplierDie;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.Surprise;
import Model.StartRoll;
import Model.TurnPhase;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Surface;
import View.ui.Text;
import View.ui.Segmented;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;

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
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;

/**
 * The screen of a running game: the board on the left and a side panel on
 * the right. It listens to the game (Observer) and redraws when something
 * changes. It doesn't decide anything about the rules.
 */
public final class GameScreen extends Screen implements GameListener {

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
    /** The chosen computer speed; it is kept for the next game. -1 = not chosen yet. */
    private static int chosenSpeed = -1;
    private int computerSpeed;
    private final DiceView dice = new DiceView();
    /** The number of the scene pictures of this game. */
    private final int pictures;
    private final GameButton rollButton = new GameButton("Roll the dice", Icon.DICE, GameButton.Variant.ACCENT);
    private final JLabel rollResult = Text.label(" ", Theme.ui(600, 14f), Theme.CHALK);
    private final JLabel clockLabel = Text.label("00:00", Theme.mono(600, 20f), Theme.CHALK);
    private final Timer clockTimer;
    private final TurnCard turnCard = new TurnCard();
    private final Players players;
    private final Feed feed = new Feed();
    /** The side panel. It takes the width of the scroll area, so nothing is cut off on the right. */
    private final JPanel side = new SidePanel();
    private final CardLayout infoCards = new CardLayout();
    private final JPanel info = new JPanel(infoCards);
    private final QuestionDialog questionDialog;
    private final SurpriseCard surpriseCard = new SurpriseCard();
    private final StartRollCard startRollCard = new StartRollCard();
    /** The anime scene of a capture, only on the Damascus board. */
    private final CaptureCutIn cutIn = new CaptureCutIn();
    private final FilmScene film = new FilmScene();
    private final LineCutIn lineCutIn = new LineCutIn();
    /** The lines said in this game: opening, turn and six are said once, by one player. */
    private final Set<LineCutIn.Line> said = EnumSet.noneOf(LineCutIn.Line.class);
    /** Whose capture scene was shown in this game. */
    private final Set<PlayerColor> captureShown = EnumSet.noneOf(PlayerColor.class);
    /** The hunt is shown for the first bad surprise of a game only. */
    private boolean huntShown;
    /** True while "Who starts first" is paused; the game itself has not started yet then. */
    private boolean startRollPaused;
    private final PauseMenu pauseMenu;
    private boolean showingKey;
    /** The player shown on the turn card. It changes only after the animations before it are done. */
    private Player shown;

    public GameScreen(Game game, BoardLight frame, Actions actions) {
        this.game = game;
        this.frame = frame;
        this.actions = actions;
        this.boardView = new BoardView(game);
        this.players = new Players();
        this.shown = game.currentPlayer();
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
        layers.add(cutIn, JLayeredPane.MODAL_LAYER);
        layers.add(lineCutIn, JLayeredPane.MODAL_LAYER);
        layers.add(film, JLayeredPane.MODAL_LAYER);
        pictures = CaptureCutIn.prepare(game.players().stream().map(Player::color).toList());
        startRollCard.onRoll(actions::rollForStart);
        // the picture of the board fills the whole window, so the backdrop is not painted under it
        startRollCard.behind(base::paint);
        cutIn.behind(base::paint);
        lineCutIn.behind(base::paint);
        // the pause menu lies over everything, the question card included
        pauseMenu = new PauseMenu(actions::resume, actions::quit);
        layers.add(pauseMenu, JLayeredPane.POPUP_LAYER);
        add(layers, BorderLayout.CENTER);

        dice.onRoll(this::onRollPressed);
        dice.setMultiplier(game.difficulty().diceStrategy().multiplier());
        boardView.onPick(this::onPiecePicked);
        rollButton.onClick(this::onRollPressed);
        clockTimer = new Timer(250, e -> clockLabel.setText(Theme.formatDuration(game.clock().elapsedMillis() / 1000)));
        bindKeys();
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
        side.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));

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
        keyButton.setToolTipText("Board key or game log (K)");
        bindKey("K", "boardKey", keyButton::press);
        keyButton.onClick(() -> {
            showingKey = !showingKey;
            infoCards.show(info, showingKey ? "key" : "log");
            keyButton.setText(showingKey ? "Game log" : "Board key");
        });
        GameButton pauseButton = new GameButton("", Icon.PAUSE, GameButton.Variant.SECONDARY).size(34, 13f);
        pauseButton.setFocusable(false);
        pauseButton.getAccessibleContext().setAccessibleName("Pause");
        pauseButton.setToolTipText("Pause (Esc)");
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
        tray.add(Text.label(rule, Theme.ui(600, 12.5f), Theme.CHALK_FAINT), BorderLayout.NORTH);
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

    /** Space or Enter rolls the dice, or closes the question result (SRS 3.1.1). */
    private void bindKeys() {
        // Q in the pause menu asks, Y quits
        bindKey("Q", "quit", () -> {
            if (isPaused()) {
                pauseMenu.confirm(true);
            }
        });
        bindKey("Y", "quitYes", pauseMenu::quitIfAsked);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("SPACE"), "roll");
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ENTER"), "roll");
        getActionMap().put("roll", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isPaused()) {
                    return;
                }
                if (film.isOpen()) {
                    film.skip();
                } else if (cutIn.isOpen()) {
                    cutIn.skip();
                } else if (lineCutIn.isOpen()) {
                    lineCutIn.skip();
                } else if (startRollCard.isOpen()) {
                    startRollCard.roll();
                } else if (questionDialog.isShowingResult()) {
                    questionDialog.pressContinue();
                } else if (surpriseCard.isOpen()) {
                    surpriseCard.close();
                } else {
                    onRollPressed();
                }
            }
        });
        // keys 1-4 pick the current player's piece with that number, or answer A-D
        // while a question is open; A-D answer too (SRS 3.1.1)
        for (int i = 1; i <= 4; i++) {
            int number = i - 1;
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(String.valueOf(i)), "piece" + i);
            getActionMap().put("piece" + i, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (game.isPaused()) {
                        return;
                    }
                    if (questionDialog.isAsking()) {
                        questionDialog.choose(number);
                    } else {
                        onPiecePicked(game.currentPlayer().pieces().get(number));
                    }
                }
            });
            String letter = String.valueOf(Question.letter(number));
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(letter), "answer" + letter);
            getActionMap().put("answer" + letter, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (!game.isPaused()) {
                        questionDialog.choose(number);
                    }
                }
            });
        }
        // Esc pauses, and in the pause menu it resumes or leaves the quit question (P-CTL-2)
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "pause");
        getActionMap().put("pause", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (film.isOpen()) {
                    film.skip();
                } else if (!isPaused()) {
                    actions.pause();
                } else if (pauseMenu.isConfirmingQuit()) {
                    pauseMenu.confirm(false);
                } else {
                    actions.resume();
                }
            }
        });
    }

    private void bindKey(String key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void onPiecePicked(Piece piece) {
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
        if (!game.isPaused() && !game.currentPlayer().isComputer() && game.phase() == TurnPhase.ROLL
                && sequencer.isIdle()) {
            setRollEnabled(false);
            actions.roll();
        }
    }

    /**
     * Called by the controller when the animations are done and the player
     * can act. Turns on the controls that fit the current phase.
     */
    public void showPhase() {
        if (game.isPaused()) {
            // the controls come back on Resume
            setRollEnabled(false);
            boardView.clearMovable();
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
        setHint(switch (game.phase()) {
            case ROLL -> game.nextRollIsBonus() ? "Surprise: roll the UltraBoost dice (Space)" : "Roll the dice (Space)";
            case CHOOSE_MOVE -> "Pick a glowing piece (1-4)";
            case ANSWER_QUESTION -> "Answer the question (1-4 or A-D)";
            case CHOOSE_PUSH_TARGET -> "Pick an opponent piece to push back";
            case GAME_OVER -> "Game over";
        });
        turnCard.repaint();
        players.repaint();
    }

    private void setRollEnabled(boolean enabled) {
        rollButton.setEnabled(enabled);
        rollButton.accent(Theme.player(shown.color()));
        dice.arm(enabled, Theme.player(shown.color()));
    }

    private boolean isPaused() {
        return game.isPaused() || startRollPaused;
    }

    // ------------------------------------------------------------------ who starts first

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

    /** A game that is still being played is not kept if the window closes (like Quit, P-CTL-2). */
    @Override
    public String leaveWarning() {
        return game.phase() == Model.TurnPhase.GAME_OVER ? null : "This game is not finished and will not be saved.";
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
        boardView.playIntro();
        boardView.setTurn(game.currentPlayer().color());
        boardView.setAmbient(!game.isPaused());
        clockTimer.start();
        frame.focusBackdrop(game.currentPlayer().color());
    }

    @Override
    public void onHide() {
        clockTimer.stop();
        boardView.setAmbient(false);
        questionDialog.close();
        surpriseCard.setVisible(false);
        startRollCard.drop();
        cutIn.close();
        lineCutIn.close();
        film.close();
        CaptureCutIn.letGo(pictures);
        boardView.hold(false);
        pauseMenu.close();
        dice.arm(false, Theme.CHALK);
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
            // a computer's turn is shown faster, so people don't wait long (US-19)
            pace = player.isComputer() ? COMPUTER_PACE[computerSpeed] : 1;
            boardView.setPace(pace);
            rollResult.setText(" ");
            boardView.hideTip();
            frame.focusBackdrop(player.color());
            boardView.setTurn(player.color());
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
        sequencer.add(done -> {
            setRollEnabled(false);
            rollResult.setText(" ");
            dice.play(roll, pace, () -> {
                rollResult.setText(describe(roll));
                rollResult.setForeground(roll.isSix() ? Theme.GOLD : Theme.CHALK);
                if (roll.isSix()) {
                    boardView.lookAtCastle(player.color());
                }
                boolean firstSix = LineCutIn.atRoll(said, roll.isSix(), silent(player));
                if (firstSix) {
                    said.add(LineCutIn.Line.SIX);
                }
                Anim.delay((int) ((roll.isSix() ? 380 : 220) * pace),
                        firstSix ? () -> speak(player, LineCutIn.Line.SIX, done) : done);
            });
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
        sequencer.add(done -> boardView.animateMove(piece, from, to, () -> {
            players.repaint();
            if (to == game.board().finishIndex()) {
                boardView.toast(nameOf(piece.color()) + " brought a piece home", Theme.player(piece.color()));
            }
            done.run();
        }));
    }

    @Override
    public void playerFinished(Player player, int rank) {
        sequencer.add(done -> {
            players.repaint();
            turnCard.flash();
            boardView.toast(player.name() + " finished in place " + rank, Theme.GOLD);
            Anim.delay((int) (600 * Math.max(0.5, pace)),
                    rank == 1 ? () -> speak(player, LineCutIn.Line.WIN, done) : done);
        });
    }

    @Override
    public void captured(Piece attacker, Piece victim) {
        if (Quality.particles() && CaptureCutIn.hasScene(captureShown, attacker.color())) {
            captureShown.add(attacker.color());
            sequencer.add(done -> {
                boardView.hideTip();
                boardView.hold(true);
                cutIn.play(attacker.color(), victim.color(), () -> {
                    boardView.hold(false);
                    done.run();
                });
            });
        }
        sequencer.add(done -> {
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
        sequencer.add(done -> {
            boardView.hideTip();
            surpriseCard.open(player, surprise, pace, done);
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
        if (silent(player)) {
            done.run();
            return;
        }
        boardView.hideTip();
        boardView.hold(true);
        lineCutIn.play(player.color(), line, () -> {
            boardView.hold(false);
            done.run();
        });
    }

    /** The four heroes beat the alligator; {@code done} runs after it. */
    public void playFinal(Runnable done) {
        playFilm(FilmScene.Film.FINAL, done);
    }

    /** The board stands still under the film. */
    private void playFilm(FilmScene.Film which, Runnable done) {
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

    /** Shows whose turn it is, with the player's name and color (P-DIC-1). */
    private final class TurnCard extends JComponent {
        private double flash;
        private String hint = "Roll the dice";

        TurnCard() {
            setPreferredSize(new Dimension(360, 96));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        }

        void flash() {
            Anim.run(700, Anim.Ease.OUT_CUBIC, t -> {
                flash = 1 - t;
                repaint();
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Player p = shown;
            Color c = Theme.player(p.color());
            int w = getWidth();
            int h = getHeight();
            Shape shape = DamascusCard.plate(1, 1, w - 2, h - 2, 14);
            g.setColor(new Color(27, 13, 6, 190));
            g.fill(shape);
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(c, 0.42f + (float) flash * 0.3f), w, 0, Theme.alpha(c, 0.04f)));
            g.fill(shape);
            g.setColor(DamascusCard.BRASS);
            g.setStroke(new BasicStroke(1.8f));
            g.draw(shape);
            g.setStroke(new BasicStroke(1f));
            g.setColor(Theme.alpha(DamascusCard.BRASS, 0.35f));
            g.draw(DamascusCard.plate(5, 5, w - 10, h - 10, 12));

            // the man who plays now; he comes a little closer when his turn starts
            double d = 68;
            double x = 16;
            double y = (h - 56) / 2.0;
            DamascusArt.medallion(g, p.color(), x + d / 2, h / 2.0, d / 2 + flash * 4);

            float tx = (float) (x + d + 16);
            g.setFont(Theme.ui(600, 12.5f));
            g.setColor(Theme.alpha(Theme.CHALK, 0.75f));
            g.drawString(p.color().displayName() + "'s turn", tx, (float) (y + 16));
            g.setFont(Theme.display(900, 21f));
            g.setColor(Theme.CHALK);
            FontMetrics fm = g.getFontMetrics();
            String name = p.name();
            while (fm.stringWidth(name) > w - tx - 20 && name.length() > 3) {
                name = name.substring(0, name.length() - 1);
            }
            g.drawString(name, tx, (float) (y + 40));
            g.setFont(Theme.ui(500, 13.5f));
            g.setColor(Theme.CHALK_DIM);
            g.drawString(hint, tx, (float) (y + 60));
            g.dispose();
        }
    }

    /** Short help text under the current player's name. */
    public void setHint(String text) {
        turnCard.hint = text;
        turnCard.repaint();
    }

    /** List of the players in turn order. The current one is highlighted. */
    private final class Players extends JComponent {
        Players() {
            int rows = game.players().size();
            Dimension d = new Dimension(360, 40 + rows * 40);
            setPreferredSize(d);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, d.height));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            DamascusCard.quiet(g, w, getHeight());
            g.setFont(Theme.ui(700, 13f));
            g.setColor(Theme.CHALK_DIM);
            g.drawString("Players", 18, 26);
            g.setFont(Theme.ui(500, 12f));
            String right = "Pieces home";
            g.drawString(right, w - 18 - g.getFontMetrics().stringWidth(right), 26);

            int y = 40;
            for (Player p : game.players()) {
                boolean current = p == shown;
                if (current) {
                    g.setColor(Theme.alpha(Theme.player(p.color()), 0.14f));
                    g.fill(DamascusCard.plate(8, y + 1, w - 16, 37, 8));
                }
                DamascusArt.medallion(g, p.color(), 28, y + 19.5, 15);
                PieceMark.paint(g, p.color(), 39, y + 30, 6.5); // the sign on the pieces of this player
                if (current) {
                    g.setColor(Theme.player(p.color()));
                    g.fill(new RoundRectangle2D.Double(8, y + 10, 3, 19, 3, 3));
                }
                // how far the player is: one part of the bar for every piece that is home
                double barW = w - 52 - 112;
                long done = game.finishedCount(p);
                g.setColor(new Color(255, 255, 255, 18));
                g.fill(new RoundRectangle2D.Double(52, y + 31, barW, 3, 3, 3));
                if (done > 0) {
                    g.setPaint(new GradientPaint(52, 0, Theme.playerDeep(p.color()), (float) (52 + barW), 0,
                            Theme.mix(Theme.player(p.color()), Color.WHITE, 0.3f)));
                    g.fill(new RoundRectangle2D.Double(52, y + 31, barW * done / 4.0, 3, 3, 3));
                }
                g.setFont(Theme.ui(current ? 700 : 600, 15f));
                g.setColor(p.hasFinished() ? Theme.CHALK_DIM : Theme.CHALK);
                g.drawString(p.name(), 52, y + 23);
                if (p.isComputer()) {
                    // computer players get a small robot after the name (US-19)
                    double bx = 52 + g.getFontMetrics().stringWidth(p.name()) + 8;
                    Icons.draw(g, Icon.BOT, bx, y + 11, 15, Theme.CHALK_FAINT);
                }
                if (p.hasFinished()) {
                    g.setFont(Theme.display(900, 13f));
                    g.setColor(Theme.GOLD);
                    g.drawString("#" + p.rank(), w - 120, y + 24);
                }
                long home = game.finishedCount(p);
                for (int i = 0; i < 4; i++) {
                    double dotX = w - 26 - (3 - i) * 17;
                    if (i < home) {
                        g.setColor(Theme.player(p.color()));
                        g.fill(DamascusCard.star(dotX, y + 18, 8));
                    } else {
                        g.setColor(Theme.alpha(DamascusCard.BRASS, 0.55f));
                        g.setStroke(new BasicStroke(1.1f));
                        g.draw(DamascusCard.star(dotX, y + 18, 6.5));
                    }
                }
                y += 40;
            }
            g.dispose();
        }
    }

    /** The last game events, newest on top (SRS 3.1.1: log of recent events). */
    private static final class Feed extends JComponent {
        private final Deque<String> lines = new ArrayDeque<>();

        Feed() {
            setPreferredSize(new Dimension(360, 200));
        }

        void add(String text) {
            lines.addFirst(text);
            while (lines.size() > 8) {
                lines.removeLast();
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            DamascusCard.quiet(g, w, h);
            g.setFont(Theme.ui(700, 13f));
            g.setColor(Theme.CHALK_DIM);
            g.drawString("Game log", 18, 26);
            g.setFont(Theme.ui(500, 13.5f));
            FontMetrics fm = g.getFontMetrics();
            int y = 50;
            int i = 0;
            for (String line : new ArrayList<>(lines)) {
                if (y > h - 8) {
                    break;
                }
                // older lines fade out
                float fade = Math.max(0.25f, 1f - i * 0.16f);
                g.setColor(Theme.alpha(Theme.CHALK_DIM, fade));
                g.fill(DamascusCard.star(21, y - 5, 4));
                String text = line;
                while (fm.stringWidth(text) > w - 52 && text.length() > 4) {
                    text = text.substring(0, text.length() - 2);
                }
                if (!text.equals(line)) {
                    text = text + "...";
                }
                g.setColor(Theme.alpha(Theme.CHALK, fade));
                g.drawString(text, 32, y);
                y += fm.getHeight() + 4;
                i++;
            }
            g.dispose();
        }
    }

    /** A small icon next to a label (the clock). */
    private static final class IconLabel extends JComponent {
        private final Icon icon;

        IconLabel(Icon icon) {
            this.icon = icon;
            setPreferredSize(new Dimension(20, 26));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Icons.draw(g, icon, 0, 3, 20, Theme.CHALK_DIM);
            g.dispose();
        }
    }

    /** A row with a Normal / Fast / Turbo choice for the computer players. */
    private JComponent speedRow() {
        Segmented<Integer> speed = new Segmented<>(List.of(0, 1, 2), i -> SPEED_NAMES[i], computerSpeed);
        speed.setFocusable(false); // Space must roll the dice
        speed.getAccessibleContext().setAccessibleName("Computer speed");
        speed.setToolTipText("Computer speed (S)");
        bindKey("S", "computerSpeed", () -> speed.choose((speed.value() + 1) % SPEED_NAMES.length));
        speed.onChange(i -> {
            computerSpeed = i;
            chosenSpeed = i;
            if (shown != null && shown.isComputer()) {
                pace = COMPUTER_PACE[i];
                boardView.setPace(pace);
            }
        });
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        JPanel name = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        name.setOpaque(false);
        name.add(new IconLabel(Icon.BOT));
        name.add(Text.label("Computer", Theme.ui(600, 13f), Theme.CHALK_DIM));
        row.add(name, BorderLayout.WEST);
        speed.setPreferredSize(new Dimension(228, 32));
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
        return pace;
    }

    /** A panel that always fits the width of its scroll area and only scrolls up and down. */
    private static final class SidePanel extends JPanel implements javax.swing.Scrollable {
        @Override
        public java.awt.Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return Math.max(16, visible.height - 32);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getPreferredSize().height < getParent().getHeight();
        }
    }
}
