package Controller;

import Model.DataFiles;
import View.AppIcon;
import View.MainFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.GraphicsEnvironment;
import java.awt.Taskbar;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/**
 * Starts the game. This is the main class of the JAR.
 *
 * <p>A jar opened with a double-click has no console (DC-3), so an error
 * that stops the game is shown in a message window and written to
 * data/error.log instead of being lost.
 */
public final class Main {
    /** The message window is shown once per run, so a repeating error can't flood the screen. */
    private static boolean shown;

    private Main() { }

    public static void main(String[] args) {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> report(error));
        System.setProperty("apple.awt.application.name", "Ludo");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        showDockIcon();

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception e) {
                // keep the default look and feel
            }
            try {
                MainFrame frame = new MainFrame();
                new AppController(frame).showHome();
                frame.setVisible(true);
            } catch (RuntimeException | Error e) {
                report(e);
                System.exit(1);
            }
        });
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
