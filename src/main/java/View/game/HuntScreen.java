package View.game;

import Model.Alligator;
import Model.AlligatorMove;
import Model.DiceRoll;
import Model.Hunt;
import Model.HuntListener;
import Model.HuntPhase;
import Model.HuntStage;
import Model.Piece;
import Model.Player;
import Model.Question;
import Model.Scar;
import Model.Wounds;
import View.Screen;
import View.ui.Anim;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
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

    private static final double COMPUTER_PACE = 0.6;
    private static final Color WATER = new Color(0x5FC6D8);

    private final Hunt hunt;
    private final BoardLight frame;
    private final Actions actions;
    private final Sequencer sequencer = new Sequencer();
    /** The pieces that the player has seen being eaten. The model is ahead of the animations. */
    private final Set<Piece> eaten = Collections.newSetFromMap(new IdentityHashMap<>());
    private final BoardView boardView;
    private final HuntLayer layer;
    private final HuntSide side;
    private final HuntChoices choices;
    private final HuntScenes scenes;
    private final QuestionDialog questionDialog;
    private final List<String> traitors = new ArrayList<>();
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
    public HuntScreen(Hunt hunt, BoardLight frame, Actions actions) {
        this.hunt = hunt;
        this.frame = frame;
        this.actions = actions;
        shown = hunt.currentPlayer();
        boardView = new BoardView(new HuntTable(hunt, eaten::contains));
        layer = new HuntLayer(boardView, hunt);
        boardView.setLayer(layer);
        side = new HuntSide(hunt, () -> shown, eaten::contains);
        choices = new HuntChoices(this, hunt, actions, layer, side);
        scenes = new HuntScenes(hunt, boardView, layer, choices.clock());
        questionDialog = new QuestionDialog(actions::answer, new HuntStakes(hunt.alligator() != null));
        pauseMenu = new PauseMenu(() -> false, actions::resume, actions::quit);
        pauseMenu.whenQuit("A hunt is not kept. Y quits, Esc keeps playing.");
        endCard = new HuntEndCard(actions::again, actions::quit);
        tellRules();
        hunt.addListener(this);
        add(layers(basePanel()), BorderLayout.CENTER);

        side.onRoll(this::onRollPressed);
        boardView.onPick(choices::pick);
        new HuntKeys(this, choices).bindAll(pauseMenu);
    }

    /** The rules card says only what this hunt has. */
    private void tellRules() {
        if (hunt.isBetrayalAllowed() && hunt.players().size() > 1) {
            rules.withBetrayal();
        }
        if (hunt.hasClock()) {
            rules.withClock();
            choices.clock().hang();
        }
        if (hunt.alligator() != null) {
            rules.withAlligator();
            endCard.playedBy(hunt.alligator().name());
        }
    }

    /** The room with the board, the clock on its wall and the side panel. */
    private JPanel basePanel() {
        JPanel base = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D room = (Graphics2D) g.create();
                boardView.paintRoom(room, getWidth(), getHeight());
                room.dispose();
                Graphics2D onWall = (Graphics2D) g.create();
                boardView.followCamera(onWall);
                choices.clock().paintOnWall(onWall);
                onWall.dispose();
            }
        };
        base.setOpaque(false);
        base.add(boardView, BorderLayout.CENTER);
        base.add(side.build(actions::pause), BorderLayout.EAST);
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
        scenes.addTo(layers, base::paint, choices.betrayalCard(), choices.alligatorCard());
        layers.add(endCard, JLayeredPane.MODAL_LAYER);
        layers.add(rules, JLayeredPane.MODAL_LAYER);
        layers.add(tips, Integer.valueOf(JLayeredPane.MODAL_LAYER + 1));
        layers.add(pauseMenu, JLayeredPane.POPUP_LAYER);
        return layers;
    }

    public Sequencer sequencer() {
        return sequencer;
    }

    BoardView boardView() {
        return boardView;
    }

    boolean isPaused() {
        return paused;
    }

    // ------------------------------------------------------------------ keys and clicks

    /** Space or Enter: skips the open scene, closes the open card, picks the chosen piece or rolls. */
    void rollOrGoOn() {
        if (paused || endCard.isOpen() || scenes.skip()) {
            return;
        }
        if (rules.isOpen()) {
            rules.go();
        } else if (questionDialog.isShowingResult()) {
            questionDialog.pressContinue();
        } else if (boardView.chosen() != null) {
            choices.pick(boardView.chosen());
        } else {
            onRollPressed();
        }
    }

    void pickOrAnswer(int number) {
        if (paused) {
            return;
        }
        if (questionDialog.isAsking()) {
            if (number < Question.ANSWERS) {
                questionDialog.choose(number);
            }
        } else {
            choices.pickNumber(number);
        }
    }

    /** A-D: only an answer, never a piece. */
    void answer(int number) {
        if (!paused) {
            questionDialog.choose(number);
        }
    }

    /** Esc skips a scene or the rules, leaves the end card, and else it pauses or goes on. */
    void pauseOrGoBack() {
        if (scenes.skip()) {
            return;
        }
        if (rules.isOpen()) {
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

    private void onRollPressed() {
        if (choices.canAct(HuntPhase.ROLL)) {
            setRollEnabled(false);
            actions.roll();
        }
    }

    void setRollEnabled(boolean on) {
        side.setRollEnabled(on, shown);
    }

    // ------------------------------------------------------------------ called by the controller

    /** The alligator still has the scars of the last hunt, and says so when it comes. */
    public void remember(List<Scar> scars) {
        layer.remember(scars);
        Scar deepest = Wounds.deepest(scars);
        sequencer.add(done -> {
            say("It remembers " + deepest.name() + ": " + HuntStakes.hits(deepest.hits())
                    + " last time", Theme.player(deepest.color()));
            Anim.delay(1500, done);
        });
    }

    /** The alligator comes over the city, then the rules; the hunt begins after them. */
    public void playOpening(Runnable done) {
        setRollEnabled(false);
        boolean somebodyReads = !tour && (hunt.players().stream().anyMatch(p -> !p.isComputer()) || isPlayed());
        scenes.playFilm(FilmScene.Film.PURSUIT, somebodyReads ? () -> rules.open(done) : done);
    }

    /** A person is the alligator. */
    boolean isPlayed() {
        return hunt.alligator() != null && !hunt.alligator().computer();
    }

    /** The animations are done: turns on what the current player can do. */
    public void showPhase() {
        HuntPhase phase = hunt.phase();
        if (paused || phase == HuntPhase.OVER) {
            setRollEnabled(false);
            boardView.clearMovable();
            layer.showLevels(false);
            return;
        }
        choices.offerClock();
        switch (phase) {
            case LAST_CHANCE -> {
                setRollEnabled(false);
                choices.offerLastChance();
            }
            case BETRAY -> {
                setRollEnabled(false);
                choices.offerBetrayal();
            }
            case ALLIGATOR -> {
                setRollEnabled(false);
                choices.offerAlligator();
            }
            default -> showTurn(phase);
        }
    }

    /** The usual part of a turn: roll, move or answer. */
    private void showTurn(HuntPhase phase) {
        boolean person = !hunt.currentPlayer().isComputer();
        boolean moves = person && phase == HuntPhase.MOVE;
        layer.showLevels(phase == HuntPhase.ROLL || phase == HuntPhase.MOVE);
        setRollEnabled(person && phase == HuntPhase.ROLL);
        if (moves) {
            choices.offerMoves();
        } else {
            boardView.clearMovable();
        }
        side.setHint(person ? hintFor(phase) : shown.name() + " (computer) is playing...");
        if (moves) {
            tips.first(TipCard.Tip.HUNT);
        }
        side.team().repaint();
    }

    private String hintFor(HuntPhase phase) {
        boolean nothingLeft = Hunt.pieces(hunt.currentPlayer()).stream().noneMatch(hunt::isAlive);
        return switch (phase) {
            case ROLL -> nothingLeft ? "Both eaten: Space for a question" : "Roll the dice (Space)";
            case MOVE -> "Pick a glowing piece (1-2 or arrows)";
            case ANSWER -> "Answer the question (1-4 or A-D)";
            case BETRAY, ALLIGATOR, LAST_CHANCE, OVER -> "";
        };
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
            choices.betrayalCard().hold();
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
        choices.turnBack();
    }

    /** Somebody reads the controls: like the pause, but a film that runs goes on. */
    @Override
    public Runnable takeBreak() {
        if (paused || scenes.isOpen() || rules.isOpen() || endCard.isOpen()) {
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
        choices.pick(piece);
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
        choices.close();
        scenes.close();
        endCard.close();
        rules.close();
        Sfx.get().score(null);
        boardView.hold(false);
        pauseMenu.close();
        side.dice().arm(false, Theme.CHALK);
        hunt.removeListener(this);
        sequencer.clear();
        frame.focusBackdrop(null);
    }

    // ------------------------------------------------------------------ what happens in the hunt

    @Override
    public void turnStarted(Player player) {
        sequencer.add(done -> {
            shown = player;
            side.turnCard().setAlligator(null);
            pace = player.isComputer() ? COMPUTER_PACE : 1;
            boardView.setPace(pace);
            side.clearResult();
            boardView.hideTip();
            boardView.setTurn(player.color());
            frame.focusBackdrop(player.color());
            side.turnCard().flash();
            side.team().repaint();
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
            side.clearResult();
            boardView.hideTip();
            side.turnCard().setAlligator(alligator.name());
            boardView.setTurn(null);
            side.setHint("");
            side.turnCard().flash();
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
    public void surfaced(int at) {
        sequencer.add(done -> {
            say("It comes up", Theme.DANGER);
            layer.surface(at, done);
        });
    }

    @Override
    public void phaseChanged(HuntPhase phase) {
        layer.showLevels(false);
        tips.close();
        if (!hunt.canTurnBack()) {
            choices.clock().offer(false);
        }
    }

    @Override
    public void rolled(Player player, int number) {
        if (scenes.takesEscape(!tour && !player.isComputer())) {
            sequencer.add(done -> scenes.playEscape(side.dice(), done));
        }
        sequencer.add(done -> side.dice().play(new DiceRoll(number), pace, () -> {
            side.showResult("Move " + number + (number == 1 ? " square" : " squares"));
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
        sequencer.add(done -> scenes.playCutIn(HuntCutIn.Scene.WOUND, player.color(), done));
        sequencer.add(done -> {
            say(player.name() + " wounds it: " + HuntStakes.hits(hits), Theme.player(player.color()));
            boardView.strike(layer.headPoint());
            layer.hit();
            side.bar().show(life);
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
        sequencer.add(done -> scenes.playBetrayal(saved.color(), done));
        sequencer.add(done -> {
            say(nameOf(saved) + " betrayed " + nameOf(pushed), Theme.DANGER);
            boardView.animateJump(pushed, layer.point(safe), danger,
                    () -> boardView.animateJump(saved, layer.point(danger), safe, done));
        });
    }

    @Override
    public void eaten(Piece piece, int square) {
        if (isPlayed()) {
            sequencer.add(done -> scenes.playJaws(piece.color(), done));
        } else {
            sequencer.add(done -> scenes.playCutIn(HuntCutIn.Scene.BITE, piece.color(), done));
        }
        sequencer.add(done -> layer.attack(square, () -> {
            eaten.add(piece);
            boardView.show(piece, Piece.IN_CASTLE);
            say("It ate a piece of " + nameOf(piece), Theme.DANGER);
            boardView.burst(layer.point(square), Theme.player(piece.color()));
            side.team().repaint();
        }, done));
    }

    @Override
    public void turnedBack() {
        asked--; // the question was never asked
        traitors.clear();
        hunt.traitors().forEach(t -> traitors.add(t.name()));
        Map<Piece, Integer> places = new IdentityHashMap<>();
        hunt.players().forEach(p -> Hunt.pieces(p).forEach(q -> places.put(q, q.position())));
        int at = hunt.side();
        Player player = hunt.currentPlayer();
        sequencer.add(done -> scenes.playClock(() -> {
            putBack(places);
            layer.standAt(at);
            shown = player;
            boardView.setTurn(player.color());
            side.setHint("");
            side.clearResult();
        }, () -> {
            say("Time turned back. " + player.name() + " rolls again", Theme.GOLD);
            done.run();
        }));
    }

    /** The pieces stand where they were before the turn, also the eaten ones. */
    private void putBack(Map<Piece, Integer> places) {
        places.forEach((piece, at) -> {
            if (at != Piece.IN_CASTLE) {
                eaten.remove(piece);
            }
            boardView.show(piece, at);
        });
    }

    @Override
    public void rescued(Piece piece, int square) {
        sequencer.add(done -> {
            eaten.remove(piece);
            say("A piece of " + nameOf(piece) + " is back", Theme.player(piece.color()));
            side.team().repaint();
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
                layer.breakSquares(squares, () -> scenes.playBreakOut(then));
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
                layer.sink(() -> scenes.playFilm(FilmScene.Film.FINAL, card));
            } else {
                Anim.delay(400, () -> scenes.playFilm(FilmScene.Film.LOST, card));
            }
        });
    }

    /** The next roll flies out of the window. */
    public void escapeNext() {
        scenes.escapeNext();
    }

    private String nameOf(Piece piece) {
        return hunt.players().stream().filter(p -> p.color() == piece.color()).findFirst().orElseThrow().name();
    }

    void say(String text, Color color) {
        boardView.toast(text, color);
        side.log(text);
    }

    /** Waits while the hunt is paused. */
    void whenPlaying(int millis, Runnable action) {
        Anim.delay(millis, () -> {
            if (paused) {
                whenPlaying(300, action);
            } else {
                action.run();
            }
        });
    }
}
