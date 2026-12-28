package Controller;

import Model.BoardFactory;
import Model.BotStyle;
import Model.ComputerPlayer;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.GameListener;
import Model.Place;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionLevel;
import Model.TurnPhase;
import View.game.BoardLight;
import View.game.GameScreen;
import View.ui.Anim;
import View.ui.Settings;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.event.ActionEvent;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The last duel with the real screen but without a window: with the keys of both players, and between computers. */
class DuelControllerTest {
    private static final Question QUESTION = new Question(1, QuestionLevel.HARD, "Testing", "Which one?",
            List.of("a", "b", "c", "d"), 1);
    private final List<String> events = new CopyOnWriteArrayList<>();
    private Game game;
    private GameController controller;
    private GameScreen screen;
    private boolean effectsWereOn;
    private boolean motionWasReduced;
    private boolean scenesWereOn;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void quiet() {
        effectsWereOn = Sfx.get().effectsOn();
        motionWasReduced = Anim.reducedMotion();
        scenesWereOn = Settings.on(Settings.Flag.SCENES);
        Settings.set(Settings.Flag.SCENES, false);
        Sfx.get().setEffectsOn(false);
        Anim.setReducedMotion(true);
    }

    @AfterEach
    void leave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            controller.stop();
            screen.onHide();
        });
        Settings.set(Settings.Flag.SCENES, scenesWereOn);
        Sfx.get().setEffectsOn(effectsWereOn);
        Anim.setReducedMotion(motionWasReduced);
    }

    /** A Blitz game where both have one piece home; the die always gives a 1. */
    private void open(boolean computers) throws Exception {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).blitz(true)
                .seat("Aya", PlayerColor.RED, computers, BotStyle.NORMAL)
                .seat("Lama", PlayerColor.BLUE, computers, BotStyle.NORMAL).build();
        Random ones = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        SwingUtilities.invokeAndWait(() -> {
            game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), ones);
            game.allowDuel(new QuestionDeck(() -> List.of(QUESTION), new Random(1)));
            for (Player p : game.players()) {
                Place.piece(p.pieces().get(0), game.board().finishIndex());
                Place.piece(p.pieces().get(1), 5);
            }
            game.addListener(new GameListener() {
                @Override
                public void duelAnswered(Player player, Question q, int chosen, boolean correct) {
                    events.add(player.name() + " " + chosen);
                }

                @Override
                public void duelEnded(Player winner, Question q) {
                    events.add("winner " + (winner == null ? "nobody" : winner.name()));
                }
            });
            controller = new GameController(game, new ComputerPlayer(new Random(1)), () -> { }, over -> { });
            screen = new GameScreen(game, new BoardLight() {
                @Override
                public void updateBackdrop() { }

                @Override
                public void focusBackdrop(PlayerColor color) { }
            }, controller);
            screen.setSize(1280, 800);
            screen.doLayout();
            controller.attach(screen);
            screen.onShow();
            game.start();
        });
    }

    private void await(String what, BooleanSupplier done) throws Exception {
        long end = System.currentTimeMillis() + 20_000;
        boolean[] ok = {false};
        while (!ok[0] && System.currentTimeMillis() < end) {
            SwingUtilities.invokeAndWait(() -> ok[0] = done.getAsBoolean());
            Thread.sleep(15);
        }
        assertTrue(ok[0], what + ": " + events);
    }

    private void key(String key) {
        Object name = screen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(key));
        screen.getActionMap().get(name).actionPerformed(new ActionEvent(screen, 0, key));
    }

    @Test
    void twoPeopleAnswerOnOneKeyboard() throws Exception {
        open(false);
        await("the first move", () -> {
            controller.roll();
            return game.phase() == TurnPhase.CHOOSE_MOVE;
        });
        SwingUtilities.invokeAndWait(() -> controller.pick(game.legalMoves().get(0).piece()));
        SwingUtilities.invokeAndWait(() -> assertTrue(game.inDuel()));
        // the right one is wrong, so only the left one is asked now; the keys count only after the first moment
        await("the wrong answer", () -> {
            key("7");
            return !events.isEmpty();
        });
        SwingUtilities.invokeAndWait(() -> {
            key("8");
            controller.answer(1); // an answer to a question square is something else
            controller.pause();
            controller.answerDuel(game.players().get(0), 1);
            controller.duelTimeUp();
            controller.resume();
        });
        assertEquals(List.of("Lama 0"), events);
        SwingUtilities.invokeAndWait(() -> {
            key("2");
            key("2");
        });
        assertEquals(List.of("Lama 0", "Aya 1", "winner Aya"), events);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Aya", game.currentPlayer().name());
            controller.duelTimeUp();
            controller.answerDuel(game.players().get(1), 1);
        });
        await("the extra roll", () -> {
            controller.roll();
            return game.phase() == TurnPhase.CHOOSE_MOVE;
        });
        SwingUtilities.invokeAndWait(() -> controller.pick(game.legalMoves().get(0).piece()));
        assertEquals("Lama", game.currentPlayer().name());
        assertEquals(3, events.size());
    }

    @Test
    void twoComputersPlayItByThemselves() throws Exception {
        open(true);
        await("the end of the duel", () -> events.stream().anyMatch(e -> e.startsWith("winner")));
        await("the game goes on", () -> !game.inDuel() && game.players().stream()
                .anyMatch(p -> p.pieces().get(1).position() > 6));
    }
}
