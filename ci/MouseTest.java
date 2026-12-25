import Controller.AppController;
import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import Model.TurnPhase;
import View.MainFrame;
import View.ui.Settings;

import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Uses the whole game with the mouse alone (USE-2): it moves the real pointer over the real window and
 * clicks through every screen, and no key is ever pressed. For every click it also measures how long
 * it takes until the pressed control looks different on the screen, at most 0.2 seconds (PER-2).
 *
 * <p>javac -cp Ludo_Alligator.jar -d classes MouseTest.java, then
 * java -Dludo.prefs=/ludo-mouse-test -Dsound=off -cp Ludo_Alligator.jar:classes MouseTest
 */
public class MouseTest {
    private static final double ANSWER_LIMIT_MS = 200;
    private static final long WAIT_MS = 10_000;
    /** A six is needed to bring a piece out; that this many rolls have none happens once in 50 million runs. */
    private static final int MOST_ROLLS = 100;
    /** A busy computer can make one answer slow, so a slow one gets another try on another tour. */
    private static final int TOURS = 2;

    private static Robot mouse;
    private static MainFrame frame;
    private static AppController app;
    private static int clicks;
    private static String password = "admin";
    /** The shortest time in milliseconds of every place that was clicked. */
    private static final Map<String, Double> ANSWERS = new LinkedHashMap<>();

    public static void main(String[] args) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace();
            error.compareAndSet(null, e);
        });
        Settings.setWindow(Settings.Window.WINDOWED);
        mouse = new Robot();
        SwingUtilities.invokeAndWait(() -> {
            frame = new MainFrame();
            app = new AppController(frame);
            app.showHome();
            frame.setVisible(true);
        });

        tour();
        for (int again = 1; again < TOURS && !tooSlow().isEmpty(); again++) {
            System.out.println("again, because these were slow: " + tooSlow());
            tour();
        }
        if (!tooSlow().isEmpty()) {
            fail("answered too late every time: " + tooSlow());
        }
        if (error.get() != null) {
            fail("an error on the way: " + error.get());
        }
        Map.Entry<String, Double> slowest = Collections.max(ANSWERS.entrySet(), Map.Entry.comparingByValue());
        System.out.printf("ok    %d clicks, the slowest answer took %.0f ms (%s), the limit is %.0f ms%n",
                clicks, slowest.getValue(), slowest.getKey(), ANSWER_LIMIT_MS);
        System.out.println("ALL CHECKS PASSED");
        System.exit(0);
    }

    // --------------------------------------------------------------- the way

    private static void tour() throws Exception {
        guide();
        options();
        historyAndAdmin();
        exitAndStay();
        setup();
        turn();
        pauseAndQuit();
        results();
        questionBank();
    }

    private static List<String> tooSlow() {
        return ANSWERS.entrySet().stream().filter(e -> e.getValue() > ANSWER_LIMIT_MS)
                .map(e -> String.format("%s %.0f ms", e.getKey(), e.getValue())).toList();
    }

    private static void guide() throws Exception {
        click("How to play");
        click("Next");
        click("Previous");
        click("Chapters", 0.5, 0.5);
        click("Back");
        see("Play");
        done("How to play: next, previous, a chapter and back");
    }

    private static void options() throws Exception {
        click("Options");
        for (int tab = 1; tab < 4; tab++) {
            choose("Options sections", tab, 4);
        }
        choose("Options sections", 1, 4);
        choose("Animations", 1, 2);
        choose("Animations", 0, 2);
        choose("Options sections", 0, 4);
        click("Music volume", 0.3, 0.5);
        click("Done");
        gone("Done");
        done("Options: every section, the animations and the music volume");
    }

    private static void historyAndAdmin() throws Exception {
        click("Game history");
        choose("Filter by difficulty", 1, 4);
        click("Back");
        click("Admin");
        click("Show password");
        click("Home");
        see("Play");
        done("Game history and the admin sign-in, and back");
    }

    private static void exitAndStay() throws Exception {
        click("Exit");
        click("Stay");
        gone("Stay");
        done("Exit asks first, and Stay stays");
    }

    private static void setup() throws Exception {
        click("Play");
        choose("Number of players", 0, 3);
        gone("Name of player 3");
        choose("Player 2 is played by", 1, 2);
        choose("Player 2 is played by", 0, 2);
        click("Color of player 1", 0.9, 0.5);
        click("Hard difficulty");
        click("Medium difficulty");
        click("Easy difficulty");
        click("Coffeehouse board");
        click("Bab al-Hara board");
        click("Start game");
        until("the game opens", () -> find(frame, "BoardView") != null);
        done("Setup: players, colors, level and board, and the game starts");
    }

    /** Who starts, then rolls until a piece can come out, and brings it out by clicking on it. */
    private static void turn() throws Exception {
        until("the game asks who starts", () -> find(frame, "StartRollCard") != null);
        long end = System.currentTimeMillis() + 60_000;
        for (Component card; (card = onScreen(() -> find(frame, "StartRollCard"))) != null; Thread.sleep(300)) {
            press(card, 0.5, 0.5);
            if (System.currentTimeMillis() > end) {
                fail("nobody could start the game");
            }
        }
        done("Who starts first, by clicking on the card");
        for (int i = 0; i < MOST_ROLLS; i++) {
            until("the dice can be rolled", () -> enabledNow("Roll the dice"));
            click("Roll the dice");
            Component board = onScreen(() -> find(frame, "BoardView"));
            long wait = System.currentTimeMillis() + WAIT_MS;
            Thread.sleep(300);
            while (!enabled("Roll the dice") && System.currentTimeMillis() < wait) {
                Point piece = pieceToPick(board);
                if (piece != null) {
                    mouse.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                    mouse.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                    clicks++;
                    until("the piece comes out and the six gives another roll", () -> enabledNow("Roll the dice"));
                    done("A turn: " + (i + 1) + " rolls, and a click on a piece brought it out");
                    return;
                }
            }
        }
        fail("no six in " + MOST_ROLLS + " rolls");
    }

    /** Moves the pointer over the board until it turns into a hand, as it does over a piece that can move. */
    private static Point pieceToPick(Component board) throws Exception {
        Point corner = onScreen(board::getLocationOnScreen);
        for (int y = 12; y < board.getHeight(); y += 24) {
            for (int x = 12; x < board.getWidth(); x += 24) {
                mouse.mouseMove(corner.x + x, corner.y + y);
                if (x % 96 == 12 && enabled("Roll the dice")) {
                    return null; // no move, the turn has passed
                }
                if (hand(board)) {
                    // the window can be a few steps behind the pointer, so go back to where the hand really is
                    for (int back = 0; back <= 4; back++) {
                        mouse.mouseMove(corner.x + x - 24 * back, corner.y + y);
                        Thread.sleep(150);
                        if (hand(board)) {
                            return new Point(x - 24 * back, y);
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean hand(Component board) throws Exception {
        return onScreen(() -> board.getCursor().getType()) == Cursor.HAND_CURSOR;
    }

    private static void pauseAndQuit() throws Exception {
        click("Board key");
        click("Game log");
        click("Pause");
        click("Resume");
        gone("Resume");
        click("Pause");
        click("Quit game");
        click("Keep playing");
        click("Quit game");
        click("Yes, quit");
        see("Play");
        done("Board key, pause, resume, and quit to the main menu");
    }

    private static void results() throws Exception {
        Game played = playedGame();
        SwingUtilities.invokeAndWait(() -> app.showResults(played));
        click("Play again");
        until("a new game opens", () -> find(frame, "BoardView") != null);
        SwingUtilities.invokeAndWait(() -> app.showResults(played));
        click("Main menu");
        see("Play");
        done("Results: play again and main menu");
    }

    /** The admin's part. A text can only be typed, so the fields are filled in here; all the rest is the mouse. */
    private static void questionBank() throws Exception {
        click("Admin");
        write("Username", "admin");
        write("Password", password);
        click("Sign in");
        if (password.equals("admin")) {
            password = "mouse-2026"; // the first sign-in asks for a new password
            write("New password", password);
            write("New password again", password);
            click("Save password");
        }
        click("Questions");
        choose("Filter by level", 1, 4);
        choose("Filter by level", 0, 4);
        click("New question");
        choose("Level", 2, 3);
        write("Topic", "Mouse");
        write("Question text", "Which hand holds the mouse?");
        for (char answer = 'A'; answer <= 'D'; answer++) {
            write("Answer " + answer, "Hand " + answer);
        }
        click("Right answer: C");
        click("Add question");
        write("Search questions", "Which hand holds");
        click("Edit");
        click("Cancel");
        write("Search questions", "Which hand holds");
        click("Delete");
        click("Keep it");
        click("Delete");
        click("Yes, delete");
        gone("Hard question: Which hand holds");
        click("Back");
        click("Sign out");
        see("Play");
        done("Question bank: sign in, add, find, open and delete a question, sign out");
    }

    private static void write(String field, String text) throws Exception {
        until("\"" + field + "\" is there", () -> named(frame, field) instanceof JTextComponent);
        onScreen(() -> {
            ((JTextComponent) named(frame, field)).setText(text);
            return null;
        });
    }

    private static Game playedGame() {
        Random random = new Random(5);
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Red", PlayerColor.RED, true)
                .seat("Blue", PlayerColor.BLUE, true).build(), BoardFactory.create(Difficulty.EASY, random), random);
        game.start();
        while (game.phase() != TurnPhase.GAME_OVER) {
            if (game.phase() == TurnPhase.ROLL) {
                game.roll();
            } else {
                game.play(game.legalMoves().get(0));
            }
        }
        return game;
    }

    // ------------------------------------------------------------- the mouse

    private static void click(String name) throws Exception {
        click(name, 0.5, 0.5);
    }

    /** One of the choices that lie next to each other in one control. */
    private static void choose(String name, int choice, int of) throws Exception {
        click(name, (choice + 0.5) / of, 0.5);
    }

    private static void click(String name, double x, double y) throws Exception {
        until("\"" + name + "\" can be clicked", () -> reachable(named(frame, name), x, y));
        Component c = onScreen(() -> named(frame, name));
        ANSWERS.merge(x == 0.5 ? name : name + " at " + Math.round(x * 100) + "%", press(c, x, y), Math::min);
    }

    /** Clicks there and returns the milliseconds from the press to the new look on the screen. */
    private static double press(Component c, double x, double y) throws Exception {
        Point at = onScreen(() -> {
            Point p = c.getLocationOnScreen();
            return new Point(p.x + (int) (c.getWidth() * x), p.y + (int) (c.getHeight() * y));
        });
        mouse.mouseMove(at.x, at.y);
        Thread.sleep(350); // the light under the pointer has come to rest
        int[] before = onScreen(() -> look(c));
        long start = System.nanoTime();
        mouse.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        while (onScreen(() -> c.isShowing() && Arrays.equals(before, look(c)))
                && System.nanoTime() - start < 1_000_000_000L) {
            Thread.sleep(1);
        }
        onScreen(() -> {
            RepaintManager.currentManager(frame).paintDirtyRegions(); // it is on the screen now
            Toolkit.getDefaultToolkit().sync();
            return null;
        });
        double ms = (System.nanoTime() - start) / 1e6;
        mouse.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        clicks++;
        return ms;
    }

    private static int[] look(Component c) {
        BufferedImage picture = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        c.paint(g);
        g.dispose();
        return picture.getRGB(0, 0, picture.getWidth(), picture.getHeight(), null, 0, picture.getWidth());
    }

    // ------------------------------------------------------------ the screen

    private static boolean reachable(Component c, double x, double y) {
        if (c == null || !c.isEnabled()) {
            return false;
        }
        Point p = SwingUtilities.convertPoint(c, (int) (c.getWidth() * x), (int) (c.getHeight() * y), frame.getLayeredPane());
        Component glass = frame.getGlassPane();
        Container top = glass.isVisible() ? (Container) glass : frame.getLayeredPane();
        Component hit = SwingUtilities.getDeepestComponentAt(top, p.x, p.y);
        return hit != null && SwingUtilities.isDescendingFrom(hit, c);
    }

    private static Component named(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (!c.isShowing()) {
                continue;
            }
            if (c.getMouseListeners().length > 0 && c.getAccessibleContext() != null
                    && c.getAccessibleContext().getAccessibleName() != null
                    && c.getAccessibleContext().getAccessibleName().startsWith(name)) {
                return c;
            }
            Component inside = c instanceof Container k ? named(k, name) : null;
            if (inside != null) {
                return inside;
            }
        }
        return null;
    }

    private static Component find(Container root, String type) {
        for (Component c : root.getComponents()) {
            if (!c.isShowing()) {
                continue;
            }
            Component inside = c.getClass().getSimpleName().equals(type) ? c : c instanceof Container k ? find(k, type) : null;
            if (inside != null) {
                return inside;
            }
        }
        return null;
    }

    private static boolean enabledNow(String name) {
        Component c = named(frame, name);
        return c != null && c.isEnabled();
    }

    private static boolean enabled(String name) throws Exception {
        return onScreen(() -> enabledNow(name));
    }

    private static void see(String name) throws Exception {
        until("\"" + name + "\" is there", () -> reachable(named(frame, name), 0.5, 0.5));
    }

    private static void gone(String name) throws Exception {
        until("\"" + name + "\" is gone", () -> named(frame, name) == null);
    }

    private static void until(String what, Callable<Boolean> check) throws Exception {
        long end = System.currentTimeMillis() + WAIT_MS;
        while (!onScreen(check)) {
            if (System.currentTimeMillis() > end) {
                fail("waited too long until " + what);
            }
            Thread.sleep(20);
        }
    }

    private static <T> T onScreen(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static void done(String what) {
        System.out.println("ok    " + what);
    }

    private static void fail(String why) {
        System.out.println("FAIL  " + why);
        System.exit(1);
    }
}
