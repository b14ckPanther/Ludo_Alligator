package View.game;

import View.ui.Turned;
import Model.Alligator;
import Model.AlligatorMove;
import Model.DiceRoll;
import Model.Hunt;
import Model.HuntListener;
import Model.HuntPhase;
import Model.HuntStage;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.Scar;
import Model.Wounds;
import Model.QuestionLevel;
import Model.Square;
import Model.Board;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Surface;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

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
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The screen of The Hunt: the board with the alligator on it, and its life, the dice and the team at the side.
 * Like the screen of a normal game it listens to the model, shows every event in its order and decides nothing.
 */
public final class HuntScreen extends Screen implements HuntListener, Playable {

    /** What the screen asks the controller to do. */
    public interface Actions {
        void roll();

        void pick(Piece piece);

        /** 0-3 for A-D, -1 if the time ran out. */
        void answer(int chosen);

        /** Pushes this friend's piece into the bite. */
        default void betray(Piece friend) { }

        /** Betrays nobody. */
        default void takeBite() { }

        /** Undoes the last turn. */
        default void turnBack() { }

        /** The last piece is eaten, and the team leaves it so. */
        default void acceptLoss() { }

        /** What the player of the alligator chose, except for the bite. */
        default void alligator(AlligatorMove move) { }

        default void bite(Piece piece) { }

        /** It comes up on this side. */
        default void comeUp(int side) { }

        void pause();

        void resume();

        /** Leaves the hunt for Home. */
        void quit();

        void again();
    }

    /** One of so many rolls flies out of the window: it happens in about one hunt of four. */
    private static final int ESCAPES = 40;
    private static final double COMPUTER_PACE = 0.6;
    /** So long the team can think about it when the last piece was eaten. */
    private static final int LAST_CHANCE_SECONDS = 12;
    private static final Color WATER = new Color(0x5FC6D8);

    private final Hunt hunt;
    private final BoardLight frame;
    private final Actions actions;
    private final Sequencer sequencer = new Sequencer();
    /** The pieces that the player has seen being eaten. The model is ahead of the animations. */
    private final Set<Piece> eaten = Collections.newSetFromMap(new IdentityHashMap<>());
    private final BoardView boardView;
    private final HuntLayer layer;
    private final DiceView dice = new DiceView();
    private final GameButton rollButton = new GameButton("Roll the dice", Icon.DICE, GameButton.Variant.ACCENT);
    private final JLabel rollResult = Text.label(" ", Theme.ui(600, 14f), Theme.CHALK);
    private final HuntBar bar;
    private final TurnCard turnCard;
    private final HuntTeam team;
    private final GameLog feed = new GameLog();
    private final QuestionDialog questionDialog;
    private final FilmScene film = new FilmScene();
    private final HuntCutIn cutIn = new HuntCutIn();
    private final BetrayalCard betrayal;
    private final BetrayalCutIn push = new BetrayalCutIn();
    private final List<String> traitors = new ArrayList<>();
    private final AlligatorCard alligatorCard;
    private final JawsCutIn jaws = new JawsCutIn();
    private final BreakOut breakOut = new BreakOut();
    private final TimeClock clock;
    private final DieEscape escape;
    /** Once in a hunt the die may fly out of the window. This luck has nothing to do with the numbers. */
    private final Random luck = new Random();
    private boolean escaped;
    private boolean escapeNow;
    /** Whose bite and whose hit already had its scene: each player has one of both in a hunt. */
    private final Map<HuntCutIn.Scene, Set<PlayerColor>> scenesShown = new EnumMap<>(HuntCutIn.Scene.class);
    private final int pictures;
    private final TipCard tips = new TipCard();
    private final PauseMenu pauseMenu;
    private final HuntEndCard endCard;
    private final HuntRules rules = new HuntRules();
    private Player shown;
    private double pace = 1;
    private boolean paused;
    private int asked;
    private int right;
    private boolean answeredRight;
    /** Counts the waits for the clock, so that an old one ends when a new one begins. */
    private int chance;

    public HuntScreen(Hunt hunt, BoardLight frame, Actions actions) {
        this.hunt = hunt;
        this.frame = frame;
        this.actions = actions;
        shown = hunt.currentPlayer();
        boardView = new BoardView(new HuntTable());
        layer = new HuntLayer(boardView, hunt);
        boardView.setLayer(layer);
        escape = new DieEscape(layer.model());
        clock = new TimeClock(boardView::wallIn, this::onTurnBack);
        bar = new HuntBar(hunt);
        turnCard = new TurnCard(() -> shown);
        team = new HuntTeam(hunt, () -> shown, eaten::contains);
        questionDialog = new QuestionDialog(actions::answer, new Stakes(hunt.alligator() != null));
        pauseMenu = new PauseMenu(() -> false, actions::resume, actions::quit);
        pauseMenu.whenQuit("A hunt is not kept. Y quits, Esc keeps playing.");
        endCard = new HuntEndCard(actions::again, actions::quit);
        betrayal = new BetrayalCard(this::onPiecePicked, this::onTakeBite);
        if (hunt.isBetrayalAllowed() && hunt.players().size() > 1) {
            rules.withBetrayal();
        }
        if (hunt.hasClock()) {
            rules.withClock();
            clock.hang();
        }
        alligatorCard = new AlligatorCard(this::onAlligatorMove, this::onComeUp);
        if (hunt.alligator() != null) {
            rules.withAlligator();
            endCard.playedBy(hunt.alligator().name());
        }
        hunt.addListener(this);

        JPanel base = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D room = (Graphics2D) g.create();
                boardView.paintRoom(room, getWidth(), getHeight());
                room.dispose();
                Graphics2D onWall = (Graphics2D) g.create();
                boardView.followCamera(onWall);
                clock.paintOnWall(onWall);
                onWall.dispose();
            }
        };
        base.setOpaque(false);
        base.add(boardView, BorderLayout.CENTER);
        base.add(buildSide(), BorderLayout.EAST);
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
        layers.add(cutIn, JLayeredPane.MODAL_LAYER);
        layers.add(betrayal, JLayeredPane.MODAL_LAYER);
        layers.add(push, JLayeredPane.MODAL_LAYER);
        layers.add(alligatorCard, JLayeredPane.MODAL_LAYER);
        layers.add(jaws, JLayeredPane.MODAL_LAYER);
        jaws.behind(base::paint);
        layers.add(breakOut, JLayeredPane.MODAL_LAYER);
        layers.add(escape, JLayeredPane.MODAL_LAYER);
        layers.add(clock, JLayeredPane.MODAL_LAYER);
        clock.behind(base::paint);
        escape.behind(base::paint);
        breakOut.behind(base::paint);
        layers.add(film, JLayeredPane.MODAL_LAYER);
        cutIn.behind(base::paint);
        push.behind(base::paint);
        pictures = CaptureCutIn.prepare(hunt.players().stream().map(Player::color).toList());
        Thread maker = new Thread(HuntCutIn::prepare, "hunt-cut-in-words");
        maker.setDaemon(true);
        maker.start();
        layers.add(endCard, JLayeredPane.MODAL_LAYER);
        layers.add(rules, JLayeredPane.MODAL_LAYER);
        layers.add(tips, Integer.valueOf(JLayeredPane.MODAL_LAYER + 1));
        layers.add(pauseMenu, JLayeredPane.POPUP_LAYER);
        add(layers, BorderLayout.CENTER);

        dice.onRoll(this::onRollPressed);
        rollButton.onClick(this::onRollPressed);
        boardView.onPick(this::onPiecePicked);
        bindKeys();
    }

    /** The board of the hunt: a place is the number of a square on the ring. */
    private final class HuntTable implements Table {
        private final List<Piece> pieces = hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream()).toList();

        @Override
        public Board board() {
            return hunt.board();
        }

        @Override
        public List<Piece> pieces() {
            return pieces;
        }

        @Override
        public Square square(Piece piece, int at) {
            return hunt.ring().get(at);
        }

        @Override
        public boolean isBlocked(Square square) {
            return false;
        }

        @Override
        public boolean showsBlocks() {
            return false;
        }

        @Override
        public boolean isHidden(Piece piece) {
            return eaten.contains(piece);
        }
    }

    /** What an answer is worth in the hunt. */
    private record Stakes(boolean played) implements QuestionDialog.Wording {
        private static String hits(Question q) {
            int hits = q.level().steps();
            return hits + (hits == 1 ? " hit" : " hits");
        }

        @Override
        public String stake(Question q) {
            return hits(q) + (q.level() == QuestionLevel.HARD ? ", and an eaten piece comes back" : "");
        }

        @Override
        public String whenRight(Question q) {
            return "You wound it: " + hits(q) + ".";
        }

        @Override
        public String whenWrong(Question q) {
            return played ? "The alligator gets one more choice." : "It bites somebody on the red side.";
        }
    }

    public Sequencer sequencer() {
        return sequencer;
    }

    // ------------------------------------------------------------------ side panel

    private JComponent buildSide() {
        JPanel side = new SidePanel();
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(0, Words.rightToLeft() ? 0 : 14, 0, Words.rightToLeft() ? 14 : 0));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(Text.label("The Hunt", Theme.display(900, 24f), Theme.GOLD), BorderLayout.WEST);
        GameButton pauseButton = new GameButton("", Icon.PAUSE, GameButton.Variant.SECONDARY).size(34, 13f);
        pauseButton.setFocusable(false);
        pauseButton.getAccessibleContext().setAccessibleName(Words.say("Pause"));
        pauseButton.setToolTipText(Words.say("Pause (Esc)"));
        pauseButton.onClick(actions::pause);
        top.add(pauseButton, BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        for (JComponent part : List.of(top, bar, turnCard, diceTray(), team, feed)) {
            part.setAlignmentX(Component.LEFT_ALIGNMENT);
            side.add(part);
            side.add(Box.createVerticalStrut(12));
        }
        feed.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        side.add(Box.createVerticalGlue());
        Turned.round(side);
        JScrollPane scroll = Text.scroll(side);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(398, 10));
        scroll.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 10, 0, 18, 18));
        return scroll;
    }

    private JComponent diceTray() {
        Surface tray = new Surface(new BorderLayout(), 24);
        tray.setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        tray.add(Hint.of("<html><font color='#FF5A4A'>Red side</font>: hard question, 3 hits, it can bite<br>"
                + "<font color='#F0B84C'>Yellow</font>: medium, 2 hits. "
                + "<font color='#4FC47A'>Green</font>: easy, 1 hit</html>", Theme.ui(600, 13f), Theme.CHALK_DIM), BorderLayout.NORTH);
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

    // ------------------------------------------------------------------ keys and clicks

    private void bindKeys() {
        bindKey("SPACE", "goOn", this::rollOrGoOn);
        bindKey("ENTER", "goOn", this::rollOrGoOn);
        for (int i = 0; i < Question.ANSWERS; i++) {
            int number = i;
            bindKey(String.valueOf(i + 1), "number" + i, () -> pickOrAnswer(number));
            String letter = String.valueOf(Question.letter(i));
            bindKey(letter, "answer" + letter, () -> {
                if (!paused) {
                    questionDialog.choose(number);
                }
            });
        }
        for (int i = Question.ANSWERS; i < BetrayalCard.MOST; i++) {
            int number = i;
            bindKey(String.valueOf(i + 1), "number" + i, () -> pickOrAnswer(number));
        }
        bindKey("0", "takeBite", () -> {
            onTakeBite();
            onAlligatorMove(AlligatorMove.STAY);
            if (canTurnBack() && hunt.phase() == HuntPhase.LAST_CHANCE) {
                actions.acceptLoss();
            }
        });
        bindKey("T", "turnBack", this::onTurnBack);
        bindKey("RIGHT", "nextPiece", () -> choosePiece(1));
        bindKey("DOWN", "nextPiece", () -> choosePiece(1));
        bindKey("LEFT", "pieceBefore", () -> choosePiece(-1));
        bindKey("UP", "pieceBefore", () -> choosePiece(-1));
        bindKey("ESCAPE", "pause", this::pauseOrGoBack);
        bindKey("Q", "quit", () -> {
            if (paused) {
                pauseMenu.confirm(true);
            }
        });
        bindKey("Y", "quitYes", pauseMenu::quitIfAsked);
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

    private void rollOrGoOn() {
        if (paused || endCard.isOpen()) {
            return;
        }
        if (film.isOpen()) {
            film.skip();
        } else if (cutIn.isOpen()) {
            cutIn.skip();
        } else if (push.isOpen()) {
            push.skip();
        } else if (jaws.isOpen()) {
            jaws.bite();
        } else if (breakOut.isOpen()) {
            breakOut.skip();
        } else if (clock.isOpen()) {
            clock.skip();
        } else if (escape.isOpen()) {
            escape.skip();
        } else if (rules.isOpen()) {
            rules.go();
        } else if (questionDialog.isShowingResult()) {
            questionDialog.pressContinue();
        } else if (boardView.chosen() != null) {
            onPiecePicked(boardView.chosen());
        } else {
            onRollPressed();
        }
    }

    private void choosePiece(int step) {
        if (canAct(HuntPhase.MOVE) || canBetray() || canBeAlligator()) {
            boardView.chooseNext(step);
        }
    }

    private void pickOrAnswer(int number) {
        if (paused) {
            return;
        }
        if (questionDialog.isAsking()) {
            questionDialog.choose(number);
        } else if (canBeAlligator()) {
            if (hunt.isUnder()) {
                if (number < Hunt.SIDES) {
                    onComeUp(number);
                }
            } else if (number < AlligatorCard.MOVES.size() - 1) {
                onAlligatorMove(AlligatorCard.MOVES.get(number));
            }
        } else if (canBetray()) {
            if (number < hunt.betrayable().size()) {
                onPiecePicked(hunt.betrayable().get(number));
            }
        } else if (number < Hunt.PIECES_EACH) {
            onPiecePicked(Hunt.pieces(hunt.currentPlayer()).get(number));
        }
    }

    private void pauseOrGoBack() {
        if (film.isOpen()) {
            film.skip();
        } else if (cutIn.isOpen()) {
            cutIn.skip();
        } else if (push.isOpen()) {
            push.skip();
        } else if (jaws.isOpen()) {
            jaws.bite();
        } else if (breakOut.isOpen()) {
            breakOut.skip();
        } else if (clock.isOpen()) {
            clock.skip();
        } else if (escape.isOpen()) {
            escape.skip();
        } else if (rules.isOpen()) {
            rules.go();
        } else if (endCard.isOpen()) {
            actions.quit();
        } else if (!paused) {
            actions.pause();
        } else if (pauseMenu.isConfirmingQuit()) {
            pauseMenu.confirm(false);
        } else {
            actions.resume();
        }
    }

    /** True if a person can do this now: everything before it was shown. */
    private boolean canAct(HuntPhase phase) {
        return !paused && hunt.isStarted() && hunt.phase() == phase && !hunt.currentPlayer().isComputer()
                && sequencer.isIdle();
    }

    private void onRollPressed() {
        if (canAct(HuntPhase.ROLL)) {
            setRollEnabled(false);
            actions.roll();
        }
    }

    /** The owner of the bitten piece decides, whoever's turn it is. */
    private boolean canBetray() {
        return !paused && hunt.phase() == HuntPhase.BETRAY && sequencer.isIdle() && betrayal.isOpen();
    }

    /** Any person of the team can press the clock, whoever's turn it is, when the bite was shown. */
    private boolean canTurnBack() {
        return !paused && hunt.canTurnBack() && sequencer.isIdle() && clock.state() == TimeClock.State.OFFERED;
    }

    private void onTurnBack() {
        if (canTurnBack()) {
            clock.offer(false);
            setRollEnabled(false);
            actions.turnBack();
        }
    }

    /** The player of the alligator decides, and everything before it was shown. */
    private boolean canBeAlligator() {
        return !paused && hunt.phase() == HuntPhase.ALLIGATOR && sequencer.isIdle() && alligatorCard.isOpen();
    }

    private void onAlligatorMove(AlligatorMove move) {
        if (!canBeAlligator()) {
            return;
        }
        if (!hunt.alligatorMoves().contains(move)) {
            Sfx.get().play(Sfx.Sound.BLOCKED);
        } else if (move != AlligatorMove.BITE) {
            closeAlligator();
            actions.alligator(move);
        } else if (hunt.biteable().size() == 1) {
            onPiecePicked(hunt.biteable().get(0));
        } else if (boardView.chosen() != null) {
            onPiecePicked(boardView.chosen());
        } else {
            boardView.chooseNext(1);
            turnCard.setHint("Pick a glowing piece (arrows, Space)");
            say("Which piece do you bite? Click it", Theme.DANGER);
        }
    }

    private void onComeUp(int side) {
        if (canBeAlligator() && hunt.isUnder()) {
            closeAlligator();
            actions.comeUp(side);
        }
    }

    private void closeAlligator() {
        alligatorCard.close();
        turnCard.setHint("");
        boardView.clearMovable();
    }

    private void onTakeBite() {
        if (canBetray()) {
            closeBetrayal();
            actions.takeBite();
        }
    }

    private void closeBetrayal() {
        betrayal.close();
        layer.aim(null);
        turnCard.setHint("");
        boardView.clearMovable();
    }

    private void onPiecePicked(Piece piece) {
        if (canBeAlligator()) {
            if (hunt.biteable().contains(piece)) {
                closeAlligator();
                actions.bite(piece);
            }
            return;
        }
        if (canBetray() && boardView.isMovable(piece)) {
            closeBetrayal();
            actions.betray(piece);
            return;
        }
        if (!canAct(HuntPhase.MOVE)) {
            return;
        }
        if (boardView.isMovable(piece)) {
            boardView.clearMovable();
            actions.pick(piece);
        } else {
            Sfx.get().play(Sfx.Sound.BLOCKED);
        }
    }

    private void setRollEnabled(boolean on) {
        rollButton.setEnabled(on);
        rollButton.accent(Theme.player(shown.color()));
        dice.arm(on, Theme.player(shown.color()));
    }

    // ------------------------------------------------------------------ called by the controller

    /** The alligator still has the scars of the last hunt, and says so when it comes. */
    public void remember(List<Scar> scars) {
        layer.remember(scars);
        Scar deepest = Wounds.deepest(scars);
        sequencer.add(done -> {
            say("It remembers " + deepest.name() + ": " + deepest.hits() + (deepest.hits() == 1 ? " hit" : " hits")
                    + " last time", Theme.player(deepest.color()));
            Anim.delay(1500, done);
        });
    }

    /** The alligator comes over the city, then the rules; the hunt begins after them. */
    public void playOpening(Runnable done) {
        setRollEnabled(false);
        boolean somebodyReads = !tour && (hunt.players().stream().anyMatch(p -> !p.isComputer()) || isPlayed());
        playFilm(FilmScene.Film.PURSUIT, somebodyReads ? () -> rules.open(done) : done);
    }

    /** A person is the alligator. */
    private boolean isPlayed() {
        return hunt.alligator() != null && !hunt.alligator().computer();
    }

    private void playFilm(FilmScene.Film which, Runnable done) {
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        boardView.hideTip();
        boardView.hold(true);
        film.play(which, () -> {
            boardView.hold(false);
            done.run();
        });
    }

    /** The animations are done: turns on what the current player can do. */
    public void showPhase() {
        HuntPhase phase = hunt.phase();
        boolean person = !hunt.currentPlayer().isComputer();
        if (paused || phase == HuntPhase.OVER) {
            setRollEnabled(false);
            boardView.clearMovable();
            layer.showLevels(false);
            return;
        }
        offerClock();
        if (phase == HuntPhase.LAST_CHANCE) {
            setRollEnabled(false);
            waitForClock(LAST_CHANCE_SECONDS);
            return;
        }
        if (phase == HuntPhase.BETRAY) {
            setRollEnabled(false);
            offerBetrayal();
            return;
        }
        if (phase == HuntPhase.ALLIGATOR) {
            setRollEnabled(false);
            offerAlligator();
            return;
        }
        layer.showLevels(phase == HuntPhase.ROLL || phase == HuntPhase.MOVE);
        setRollEnabled(person && phase == HuntPhase.ROLL);
        if (person && phase == HuntPhase.MOVE) {
            Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
            for (Piece piece : hunt.movable()) {
                List<Integer> path = hunt.path(piece);
                ways.put(piece, path.subList(1, path.size()));
            }
            boardView.setWays(ways);
        } else {
            boardView.clearMovable();
        }
        boolean nothingLeft = Hunt.pieces(hunt.currentPlayer()).stream().noneMatch(hunt::isAlive);
        turnCard.setHint(!person ? shown.name() + " (computer) is playing..." : switch (phase) {
            case ROLL -> nothingLeft ? "Both eaten: Space for a question" : "Roll the dice (Space)";
            case MOVE -> "Pick a glowing piece (1-2 or arrows)";
            case ANSWER -> "Answer the question (1-4 or A-D)";
            case BETRAY, ALLIGATOR, LAST_CHANCE, OVER -> "";
        });
        if (person && phase == HuntPhase.MOVE) {
            tips.first(TipCard.Tip.HUNT);
        }
        team.repaint();
    }

    private void offerClock() {
        boolean on = hunt.canTurnBack();
        if (on && clock.state() == TimeClock.State.WAITS) {
            boardView.toast(hunt.phase() == HuntPhase.LAST_CHANCE ? "All pieces are eaten. Turn back time? Press T"
                    : "Turn back time? Press T", Theme.GOLD);
        }
        clock.offer(on);
    }

    /** The hunt is lost if nobody turns back time in these seconds. */
    private void waitForClock(int seconds) {
        int offer = ++chance;
        turnCard.setHint("Turn back time (T) or give up (0): " + seconds);
        whenPlaying(1000, () -> {
            if (offer != chance || !canTurnBack() || hunt.phase() != HuntPhase.LAST_CHANCE) {
                return;
            }
            if (seconds > 1) {
                waitForClock(seconds - 1);
            } else {
                actions.acceptLoss();
            }
        });
    }

    /** The pieces it can bite glow while it chooses. The computer needs no card. */
    private void offerAlligator() {
        boardView.clearMovable();
        if (!isPlayed()) {
            turnCard.setHint(hunt.alligator().name() + " (computer) is playing...");
            return;
        }
        Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
        hunt.biteable().forEach(p -> ways.put(p, List.of(p.position())));
        boardView.setWays(ways);
        turnCard.setHint(hunt.isUnder() ? "Come up on any side (1-4)" : "Bite, walk or dive (1-4)");
        alligatorCard.open(hunt);
        team.repaint();
    }

    /** Everything stands still until a friend was picked or the time is over. */
    private void offerBetrayal() {
        if (betrayal.isOpen()) {
            betrayal.goOn();
        } else {
            betrayal.open(hunt, boardView);
        }
        int danger = hunt.threatened().position();
        layer.aim(danger);
        Map<Piece, List<Integer>> ways = new IdentityHashMap<>();
        hunt.betrayable().forEach(p -> ways.put(p, List.of(danger)));
        boardView.setWays(ways);
        turnCard.setHint(hunt.ownerOf(hunt.threatened()).name() + ": betray a friend?");
        team.repaint();
    }

    public void computerAnswer(int chosen) {
        questionDialog.computerChoose(chosen);
    }

    public double pace() {
        return pace;
    }

    public void pauseChanged(boolean on) {
        paused = on;
        boardView.setAmbient(!on);
        if (on) {
            questionDialog.pause();
            betrayal.hold();
            pauseMenu.open();
            setRollEnabled(false);
            boardView.clearMovable();
        } else {
            pauseMenu.close();
            questionDialog.resume();
            sequencer.whenIdle(this::showPhase);
        }
    }

    // ------------------------------------------------------------------ the three-minute tour

    private boolean tour;

    /** This is the tour: no tips, no rules to read. */
    public void asTour(String again) {
        tour = true;
        tips.silence();
        pauseMenu.whenQuit("This hunt is not kept. Y quits, Esc keeps playing.");
        endCard.sayAgain(again);
    }

    /** Turns back time, like T. */
    public void pressClock() {
        onTurnBack();
    }

    /** Somebody reads the controls: like the pause, but a film that runs goes on. */
    @Override
    public Runnable takeBreak() {
        boolean scene = film.isOpen() || cutIn.isOpen() || push.isOpen() || jaws.isOpen() || breakOut.isOpen()
                || clock.isOpen() || escape.isOpen() || rules.isOpen() || endCard.isOpen();
        if (paused || scene) {
            return () -> { };
        }
        actions.pause();
        return () -> {
            if (paused) {
                actions.resume();
            }
        };
    }

    @Override
    public boolean isResting() {
        return !paused && sequencer.isIdle();
    }

    @Override
    public boolean cardWaits() {
        return !paused && questionDialog.isShowingResult();
    }

    @Override
    public void closeCard() {
        if (questionDialog.isShowingResult()) {
            questionDialog.pressContinue();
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

    // ------------------------------------------------------------------ screen

    @Override
    public boolean coversBackdrop() {
        return true;
    }

    @Override
    public String leaveWarning() {
        return tour || hunt.phase() == HuntPhase.OVER ? null : "A hunt is not kept.";
    }

    @Override
    public void ahead(Graphics2D g) {
        DamascusArt.preload();
        hunt.players().forEach(p -> DamascusArt.medallion(g, p.color(), 40, 40, 34));
        boardView.paintRoom(g, getWidth(), getHeight());
        boardView.ahead(g);
    }

    @Override
    public void onShow() {
        boardView.playIntro();
        Sfx.get().loadClips(HuntLayer.SOUNDS);
        Sfx.get().loadClips(BreakOut.CLIPS);
        Sfx.get().loadClips(TimeClock.CLIPS);
        Sfx.get().loadClips(DieEscape.CLIPS);
        Sfx.get().score("hunt/calm");
        boardView.setTurn(shown.color());
        boardView.setAmbient(true);
        frame.focusBackdrop(shown.color());
    }

    @Override
    public void onHide() {
        boardView.setAmbient(false);
        questionDialog.close();
        tips.close();
        film.close();
        cutIn.close();
        betrayal.close();
        push.close();
        alligatorCard.close();
        jaws.close();
        breakOut.close();
        clock.close();
        chance++;
        escape.close();
        CaptureCutIn.letGo(pictures);
        endCard.close();
        rules.close();
        Sfx.get().score(null);
        boardView.hold(false);
        pauseMenu.close();
        dice.arm(false, Theme.CHALK);
        hunt.removeListener(this);
        sequencer.clear();
        frame.focusBackdrop(null);
    }

    // ------------------------------------------------------------------ what happens in the hunt

    @Override
    public void turnStarted(Player player) {
        sequencer.add(done -> {
            shown = player;
            turnCard.setAlligator(null);
            pace = player.isComputer() ? COMPUTER_PACE : 1;
            boardView.setPace(pace);
            rollResult.setText(" ");
            boardView.hideTip();
            boardView.setTurn(player.color());
            frame.focusBackdrop(player.color());
            turnCard.flash();
            team.repaint();
            setRollEnabled(false);
            Sfx.get().play(Sfx.Sound.TURN, 0.6f, 1f + player.color().ordinal() * 0.06f);
            Anim.delay((int) (300 * pace), done);
        });
    }

    @Override
    public void alligatorTurn(Alligator alligator, int choices) {
        sequencer.add(done -> {
            pace = 1;
            boardView.setPace(pace);
            rollResult.setText(" ");
            boardView.hideTip();
            turnCard.setAlligator(alligator.name());
            boardView.setTurn(null);
            turnCard.setHint("");
            turnCard.flash();
            setRollEnabled(false);
            say(choices == 1 ? "The alligator's turn: 1 choice" : "The alligator's turn: " + choices + " choices", Theme.DANGER);
            Anim.delay(900, done);
        });
    }

    @Override
    public void dived() {
        sequencer.add(done -> {
            say("It dives. Nobody knows where it is", WATER);
            layer.dive(() -> Anim.delay(400, done));
        });
    }

    @Override
    public void surfaced(int side) {
        sequencer.add(done -> {
            say("It comes up", Theme.DANGER);
            layer.surface(side, done);
        });
    }

    @Override
    public void phaseChanged(HuntPhase phase) {
        layer.showLevels(false);
        tips.close();
        if (!hunt.canTurnBack()) {
            clock.offer(false);
        }
    }

    @Override
    public void rolled(Player player, int number) {
        if (escapes(player)) {
            sequencer.add(this::letDieEscape);
        }
        sequencer.add(done -> dice.play(new DiceRoll(number), pace, () -> {
            rollResult.setText("Move " + number + (number == 1 ? " square" : " squares"));
            Anim.delay((int) (220 * pace), done);
        }));
    }

    @Override
    public void pieceMoved(Piece piece, List<Integer> path) {
        sequencer.add(done -> boardView.animatePath(piece, path, done));
    }

    @Override
    public void questionAsked(Player player, Question question) {
        sequencer.add(done -> {
            boardView.hideTip();
            questionDialog.ask(player, question);
            if (paused) {
                questionDialog.pause();
            }
            done.run();
        });
    }

    @Override
    public void answered(Player player, Question question, int chosen, boolean correct) {
        asked++;
        right += correct ? 1 : 0;
        answeredRight = correct;
        sequencer.add(done -> {
            questionDialog.showResult(question, chosen, correct, done);
            if (player.isComputer()) {
                whenPlaying((int) (1800 * pace), questionDialog::pressContinue);
            }
        });
    }

    @Override
    public void wounded(Player player, int hits, int life) {
        scene(HuntCutIn.Scene.WOUND, player.color());
        sequencer.add(done -> {
            say(player.name() + " wounds it: " + hits + (hits == 1 ? " hit" : " hits"), Theme.player(player.color()));
            boardView.strike(layer.headPoint());
            layer.hit();
            bar.show(life);
            Anim.delay(700, done);
        });
    }

    @Override
    public void walked(int from, int sides) {
        boolean hungry = !answeredRight && hunt.alligator() == null;
        sequencer.add(done -> {
            if (hungry) {
                say(sides == 1 ? "Nobody to bite on its side. It walks on." : "It is furious and looks for somebody", WATER);
            }
            layer.walk(sides, pace, done);
        });
    }

    @Override
    public void betrayed(Piece saved, Piece pushed) {
        traitors.add(nameOf(saved));
        int danger = pushed.position();
        int safe = saved.position();
        sequencer.add(done -> {
            boardView.hideTip();
            boardView.hold(true);
            push.play(saved.color(), () -> {
                boardView.hold(false);
                done.run();
            });
        });
        sequencer.add(done -> {
            say(nameOf(saved) + " betrayed " + nameOf(pushed), Theme.DANGER);
            boardView.animateJump(pushed, layer.point(safe), danger,
                    () -> boardView.animateJump(saved, layer.point(danger), safe, done));
        });
    }

    @Override
    public void eaten(Piece piece, int square) {
        if (isPlayed()) {
            lookOut(piece.color());
        } else {
            scene(HuntCutIn.Scene.BITE, piece.color());
        }
        sequencer.add(done -> layer.attack(square, () -> {
            eaten.add(piece);
            boardView.show(piece, Piece.IN_CASTLE);
            say("It ate a piece of " + nameOf(piece), Theme.DANGER);
            boardView.burst(layer.point(square), Theme.player(piece.color()));
            team.repaint();
        }, done));
    }

    @Override
    public void turnedBack() {
        asked--; // the question was never asked
        traitors.clear();
        hunt.traitors().forEach(t -> traitors.add(t.name()));
        Map<Piece, Integer> places = new IdentityHashMap<>();
        hunt.players().forEach(p -> Hunt.pieces(p).forEach(q -> places.put(q, q.position())));
        int side = hunt.side();
        Player player = hunt.currentPlayer();
        sequencer.add(done -> {
            boardView.hideTip();
            boardView.hideToast();
            boardView.rest(); // the board stands still in the pictures
            boardView.hold(true);
            clock.play(layer::asItBit, () -> {
                places.forEach((piece, at) -> {
                    if (at != Piece.IN_CASTLE) {
                        eaten.remove(piece);
                    }
                    boardView.show(piece, at);
                });
                layer.standAt(side);
                shown = player;
                boardView.setTurn(player.color());
                turnCard.setHint("");
                rollResult.setText(" ");
            }, () -> {
                boardView.hold(false);
                say("Time turned back. " + player.name() + " rolls again", Theme.GOLD);
                done.run();
            });
        });
    }

    @Override
    public void rescued(Piece piece, int square) {
        sequencer.add(done -> {
            eaten.remove(piece);
            say("A piece of " + nameOf(piece) + " is back", Theme.player(piece.color()));
            team.repaint();
            boardView.animateJump(piece, layer.headPoint(), square, done);
        });
    }

    @Override
    public void stageChanged(HuntStage stage, Set<Integer> squares) {
        sequencer.add(done -> {
            Runnable then = () -> Anim.delay(700, done);
            if (stage == HuntStage.WOUNDED) {
                say("The water rises: nobody is safe in it", WATER);
                layer.flood(squares, then);
            } else {
                say("It is furious: it bites two now", Theme.DANGER);
                Sfx.get().score("hunt/fury");
                boardView.strike(layer.headPoint());
                layer.breakSquares(squares, () -> breakFree(then));
            }
        });
    }

    @Override
    public void ended(boolean won, boolean perfect) {
        sequencer.add(done -> {
            Runnable card = () -> {
                Sfx.get().score(won ? Sfx.PODIUM : null); // not before the film: it would start under it
                endCard.open(won, perfect, asked, right, traitors);
                done.run();
            };
            if (won) {
                say("The alligator is beaten", Theme.GOLD);
                Sfx.get().play(Sfx.Sound.WIN);
                layer.sink(() -> playFilm(FilmScene.Film.FINAL, card));
            } else {
                Anim.delay(400, () -> playFilm(FilmScene.Film.LOST, card));
            }
        });
    }

    /** The player of the alligator sees the piece from its mouth, and closes the teeth. */
    private void lookOut(PlayerColor prey) {
        sequencer.add(done -> {
            boardView.hideTip();
            boardView.hold(true);
            jaws.play(prey, () -> {
                boardView.hold(false);
                done.run();
            });
        });
    }

    /** The anime scene of a bite or a hit, the first time it happens to this player. The board stands still under it. */
    private void scene(HuntCutIn.Scene which, PlayerColor color) {
        sequencer.add(done -> {
            if (!Quality.scenes() || !scenesShown.computeIfAbsent(which, s -> EnumSet.noneOf(PlayerColor.class)).add(color)) {
                done.run();
                return;
            }
            boardView.hideTip();
            boardView.hold(true);
            cutIn.play(which, color, () -> {
                boardView.hold(false);
                done.run();
            });
        });
    }

    /** The next roll flies out of the window. */
    public void escapeNext() {
        escapeNow = true;
    }

    /** Never in the tour, and never for the computer, whose turns are quick. */
    private boolean escapes(Player player) {
        boolean now = escapeNow || !tour && !escaped && !player.isComputer() && luck.nextInt(ESCAPES) == 0;
        escapeNow = false;
        escaped |= now;
        return now && DieEscape.isAllowed();
    }

    private void letDieEscape(Runnable done) {
        boardView.hideTip();
        boardView.rest(); // the window may get another size while the board stands still
        boardView.hold(true);
        escape.play(() -> {
            layer.setOutside(true);
            Point2D lay = dice.takeAway();
            return SwingUtilities.convertPoint(dice, (int) lay.getX(), (int) lay.getY(), escape);
        }, () -> {
            boardView.hold(false);
            done.run();
        });
        layer.setOutside(false); // only the picture under the scene is without it
    }

    /** Furious, it breaks out of the game itself. The board stands still under it. */
    private void breakFree(Runnable done) {
        boardView.hideTip();
        boardView.rest(); // the window may get another size while the board stands still
        boardView.hold(true);
        breakOut.play(() -> {
            boardView.hold(false);
            done.run();
        });
    }

    private String nameOf(Piece piece) {
        return hunt.players().stream().filter(p -> p.color() == piece.color()).findFirst().orElseThrow().name();
    }

    private void say(String text, Color color) {
        boardView.toast(text, color);
        feed.add(text);
    }

    /** Waits while the hunt is paused. */
    private void whenPlaying(int millis, Runnable action) {
        Anim.delay(millis, () -> {
            if (paused) {
                whenPlaying(300, action);
            } else {
                action.run();
            }
        });
    }
}
