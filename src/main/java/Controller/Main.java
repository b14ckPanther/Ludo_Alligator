package Controller;

import Model.DataFiles;
import Model.SqliteQuestionRepository;
import View.ui.AutoGraphics;
import View.ui.Memory;
import View.ui.Settings;
import View.AppIcon;
import View.IntroVideo;
import View.MainFrame;
import View.SplashScreen;

import View.ui.Sfx;

import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Taskbar;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Starts the game. This is the main class of the JAR.
 *
 * <p>A jar opened with a double-click has no console (DC-3), so an error
 * that stops the game is shown in a message window and written to
 * data/error.log instead of being lost.
 *
 * <p>Order on every launch: the intro video (hold Space to skip), the loading screen, then the main menu.
 */
public final class Main {
    /** The message window is shown once per run, so a repeating error can't flood the screen. */
    private static boolean shown;

    private Main() { }

    public static void main(String[] args) {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> report(error));
        Memory.giveBack();
        System.setProperty("apple.awt.application.name", "Ludo");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        showDockIcon();

        makeDataFiles();
        // fonts, pictures, sounds and questions load from now on, while the intro plays
        Sfx.get().holdMusic(true);
        SplashScreen.startLoading(List.of(new SplashScreen.Step("Loading questions",
                () -> new SqliteQuestionRepository(DataFiles.questionsDatabase(), DataFiles.questionsFile()).findAll())));

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception e) {
                // keep the default look and feel
            }
            try {
                start();
            } catch (RuntimeException | Error e) {
                report(e);
                System.exit(1);
            }
        });
    }

    /**
     * One window for everything, so the screen goes fullscreen only once: the intro and then the
     * loading screen are laid over the game window, and the main menu is built under the loading
     * screen before it fades away.
     */
    private static void start() {
        MainFrame frame = new MainFrame();
        frame.setExitAction(() -> System.exit(0)); // until the game is up; AppController sets its own
        JPanel cover = new JPanel(new BorderLayout());
        cover.setOpaque(false);
        JLayeredPane layers = frame.getLayeredPane();
        layers.add(cover, JLayeredPane.DRAG_LAYER);
        layers.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                cover.setBounds(0, 0, layers.getWidth(), layers.getHeight());
            }
        });
        frame.getContentPane().setVisible(false); // nothing under the intro to draw
        frame.setVisible(true);
        cover.setBounds(0, 0, layers.getWidth(), layers.getHeight());

        AtomicBoolean loading = new AtomicBoolean();
        Runnable next = () -> {
            if (loading.compareAndSet(false, true)) {
                showLoading(frame, cover);
            }
        };
        if (!Settings.on(Settings.Flag.TRAILER)) {
            next.run();
            return;
        }
        try {
            IntroVideo.play(cover, next);
        } catch (Throwable e) {
            // e.g. the JavaFX classes are not in this jar: no intro, the game still starts
            System.err.println("Intro skipped: " + e);
            next.run();
        }
    }

    /** The loading screen; under it, once everything is loaded, the main menu. */
    private static void showLoading(MainFrame frame, JPanel cover) {
        AutoGraphics.hold(true); // the loading screen is drawn over the menu
        Runnable buildGame = () -> {
            frame.getContentPane().setVisible(true);
            new AppController(frame).showHome();
        };
        Runnable done = () -> {
            frame.getLayeredPane().remove(cover);
            frame.getLayeredPane().repaint();
            frame.focusScreen();
            AutoGraphics.hold(false);
            Sfx.get().holdMusic(false);
        };
        try {
            SplashScreen.show(cover, buildGame, done);
        } catch (RuntimeException | Error e) {
            report(e);
            buildGame.run();
            done.run();
        }
    }

    /** First launch: makes the data folder and the question bank at once, on a side thread. */
    private static void makeDataFiles() {
        Thread files = new Thread(() -> {
            try {
                new SqliteQuestionRepository(DataFiles.questionsDatabase(), DataFiles.questionsFile()).createIfMissing();
            } catch (RuntimeException e) {
                // AppController tries again and the player is told when a question is needed
            }
        }, "ludo-data");
        files.setDaemon(true);
        files.start();
    }

    /** Puts our icon in the Dock before the window is built, so the Java cup is not seen while the game loads. */
    private static void showDockIcon() {
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(AppIcon.render(512));
            }
        } catch (UnsupportedOperationException | SecurityException e) {
            // no dock / taskbar icon on this system
        }
    }

    /** Writes the error to data/error.log and tells the player in a message window. */
    static synchronized void report(Throwable error) {
        StringWriter trace = new StringWriter();
        error.printStackTrace(new PrintWriter(trace));
        System.err.print(trace);
        String where = "";
        try {
            Path log = DataFiles.folder().resolve("error.log");
            Files.createDirectories(log.getParent());
            Files.writeString(log, LocalDateTime.now() + "\n" + trace + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            where = "\n\nDetails were saved in " + log + ".";
        } catch (Exception ignored) {
            // the message window still tells the player
        }
        if (!shown && !GraphicsEnvironment.isHeadless()) {
            shown = true;
            String message = "Something went wrong: " + error + where;
            try {
                JOptionPane.showMessageDialog(null, message, "Ludo Alligator", JOptionPane.ERROR_MESSAGE);
            } catch (RuntimeException ignored) {
                // nothing more we can do without a window
            }
        }
    }
}
