import Controller.AppController;
import Model.CsvHistoryRepository;
import Model.DataFiles;
import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import View.MainFrame;
import View.screens.ResultsScreen;
import View.ui.Anim;
import View.ui.Segmented;
import View.ui.Settings;
import View.ui.Sfx;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Plays whole games in the real window, from "Who starts first" to the results, with computer players
 * and the real controllers. It fails if a game gets stuck, if anything throws an error, if a game is
 * not saved, or if the memory in use keeps growing from game to game.
 *
 * <p>javac -cp Ludo_Alligator.jar -d classes PlayThroughTest.java, then
 * java -Dludo.prefs=/ludo-play-test -Dsound=off -cp Ludo_Alligator.jar:classes PlayThroughTest
 */
public class PlayThroughTest {
    private static final Difficulty[] GAMES = {Difficulty.EASY, Difficulty.HARD, Difficulty.HARD, Difficulty.HARD};
    private static final long GAME_LIMIT_MS = 240_000;
    /** What may be kept from one game to the next one of the same level. */
    private static final long GROWTH_LIMIT_MB = 60;

    public static void main(String[] args) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace();
            error.compareAndSet(null, e);
        });
        Settings.setWindow(Settings.Window.WINDOWED);
        Settings.setMotion(Settings.Motion.REDUCED); // short animations, every step still happens
        MainFrame[] frame = new MainFrame[1];
        AppController[] app = new AppController[1];
        SwingUtilities.invokeAndWait(() -> {
            Anim.setReducedMotion(true);
            Sfx.get().setEffectsOn(false);
            frame[0] = new MainFrame();
            app[0] = new AppController(frame[0]);
            app[0].showHome();
            frame[0].setVisible(true);
        });
        long[] used = new long[GAMES.length];
        for (int g = 0; g < GAMES.length; g++) {
            GameConfig config = GameConfig.builder().difficulty(GAMES[g])
                    .seat("Red", PlayerColor.RED, true).seat("Blue", PlayerColor.BLUE, true).build();
            long start = System.currentTimeMillis();
            SwingUtilities.invokeAndWait(() -> app[0].startGame(config));
            boolean turbo = false;
            while (!shows(frame[0], ResultsScreen.class)) {
                if (!turbo) {
                    boolean[] pressed = new boolean[1];
                    SwingUtilities.invokeAndWait(() -> pressed[0] = chooseTurbo(frame[0]));
                    turbo = pressed[0];
                }
                if (error.get() != null) {
                    fail("an error in game " + (g + 1) + ": " + error.get());
                }
                if (System.currentTimeMillis() - start > GAME_LIMIT_MS) {
                    fail("game " + (g + 1) + " (" + GAMES[g] + ") got stuck");
                }
                Thread.sleep(100);
            }
            long seconds = (System.currentTimeMillis() - start) / 1000;
            SwingUtilities.invokeAndWait(app[0]::showHome);
            Thread.sleep(1500);
            used[g] = usedMb();
            System.out.println("ok    game " + (g + 1) + " (" + GAMES[g] + ") played to the results in " + seconds
                    + " s, " + used[g] + " MB in use after it");
        }
        int saved = new CsvHistoryRepository(DataFiles.historyFile()).findAll().size();
        if (saved != GAMES.length) {
            fail(saved + " of " + GAMES.length + " games were saved");
        }
        System.out.println("ok    all " + saved + " games are in the history");
        long growth = used[GAMES.length - 1] - used[1];
        if (growth > GROWTH_LIMIT_MB) {
            fail("memory grew by " + growth + " MB from the first Hard game to the last");
        }
        System.out.println("ok    memory changed by " + growth + " MB from the first Hard game to the last (limit "
                + GROWTH_LIMIT_MB + ")");
        System.out.println("ALL CHECKS PASSED");
        System.exit(0);
    }

    private static long usedMb() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(200);
        }
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / (1024 * 1024);
    }

    /** Presses the arrow key on "Computer speed" until Turbo. False while the game screen is not open yet. */
    private static boolean chooseTurbo(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof Segmented<?> speed
                    && "Computer speed".equals(speed.getAccessibleContext().getAccessibleName())) {
                for (int i = 0; i < 2; i++) {
                    speed.getActionMap().get("next").actionPerformed(new ActionEvent(speed, ActionEvent.ACTION_PERFORMED, "next"));
                }
                return true;
            }
            if (c instanceof Container k && chooseTurbo(k)) {
                return true;
            }
        }
        return false;
    }

    private static boolean shows(Container root, Class<?> type) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c) || c instanceof Container k && shows(k, type)) {
                return true;
            }
        }
        return false;
    }

    private static void fail(String why) {
        System.out.println("FAIL  " + why);
        System.exit(1);
    }
}
