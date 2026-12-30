package View;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Plays the trailer (/video/intro.mp4) before the game opens.
 *
 * <p>This is the only class that uses JavaFX: a JFXPanel laid over the game window, so the
 * screen goes fullscreen once, for the intro, the loading screen and the game together. The
 * panel keeps the size of the film and {@link FilmScreen} makes it as big as the window.
 * If JavaFX can't start or the video is missing, the intro is skipped and the game goes on to
 * the loading screen. A video that doesn't start is tried again first ({@link FilmTries}). The
 * reason is printed to stderr.
 *
 * <p>Holding Space for 0.7 s skips it. A quick tap does not, and neither does the mouse.
 * Start with -Dludo.intro=false to leave it out.
 */
public final class IntroVideo {
    /** If a try has not started by then, the video is skipped. */
    private static final int START_LIMIT_MS = 6000;
    /** The hint moves this often, about 60 times a second. */
    private static final int HINT_MS = 16;
    /** Kept here so the level set on it is not lost when the logger is garbage-collected. */
    private static final Logger JAVAFX_LOG = Logger.getLogger("javafx");

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    private final Runnable next;
    private final AtomicBoolean finished = new AtomicBoolean();
    private volatile boolean started;
    private final JComponent host;
    private JFXPanel panel;
    private FilmScreen screen;
    private SkipHint hint;
    private Timer watchdog;
    private Timer ticker;

    // JavaFX thread only
    private MediaPlayer player;
    private final FilmTries tries = new FilmTries();
    private Path copy;

    private IntroVideo(JComponent host, Runnable next) {
        this.host = host;
        this.next = next;
    }

    /**
     * Plays the intro inside {@code host} (a shown component that covers the game window), then runs
     * {@code next} on the Swing thread - at once if there is no intro. Call on the Swing thread.
     */
    public static void play(JComponent host, Runnable next) {
        if (GraphicsEnvironment.isHeadless() || "false".equalsIgnoreCase(System.getProperty("ludo.intro"))) {
            next.run();
            return;
        }
        URL video = IntroVideo.class.getResource("/video/intro.mp4");
        IntroVideo intro = new IntroVideo(host, next);
        if (video == null) {
            intro.fail("/video/intro.mp4 is not in the jar", null);
            return;
        }
        try {
            intro.open(video);
        } catch (Throwable e) {
            intro.fail("JavaFX could not start", e);
        }
    }

    private void open(URL video) {
        // JavaFX warns that it was loaded from the class path instead of as modules; that is how we ship it
        JAVAFX_LOG.setLevel(Level.SEVERE);
        panel = new Film(); // starts JavaFX; throws if it can't
        Platform.setImplicitExit(false);
        panel.setBackground(java.awt.Color.BLACK); // black, not grey, until the first frame
        hint = new SkipHint(System.nanoTime());
        panel.addKeyListener(hint.keys());
        screen = new FilmScreen(panel, hint);
        host.add(screen);
        host.revalidate();
        panel.requestFocusInWindow();
        ticker = new Timer(HINT_MS, e -> {
            if (hint.tick(System.nanoTime())) {
                finish();
            }
        });
        ticker.start();

        watchdog = new Timer(START_LIMIT_MS, e -> {
            if (!started && !finished.get()) {
                fail("the video did not start within " + START_LIMIT_MS / 1000 + " s", null);
            }
        });
        watchdog.setRepeats(false);
        watchdog.start();

        Platform.runLater(() -> {
            try {
                build(panel, video);
            } catch (Throwable e) {
                fail("the video could not be opened", e);
            }
        });
    }

    /** Builds the scene and starts the player. JavaFX thread. */
    private void build(JFXPanel panel, URL video) throws Exception {
        // a file plays more reliably than a stream out of the jar
        copy = Files.createTempFile("ludo-intro", ".mp4");
        copy.toFile().deleteOnExit();
        try (InputStream in = video.openStream()) {
            Files.copy(in, copy, StandardCopyOption.REPLACE_EXISTING);
        }
        show(panel);
    }

    /** Makes a new player for the film and starts it. JavaFX thread. */
    private void show(JFXPanel panel) {
        Media media = new Media(copy.toUri().toString());
        MediaPlayer mine = new MediaPlayer(media);
        player = mine;
        media.setOnError(() -> again(mine, "the video could not be read: " + media.getError()));
        player.setVolume("off".equalsIgnoreCase(System.getProperty("sound")) ? 0 : 1);
        player.setOnError(() -> again(mine, "the video could not be played: " + mine.getError()));
        player.setOnPlaying(() -> {
            if (!started) {
                SwingUtilities.invokeLater(() -> hint.restart(System.nanoTime()));
            }
            started = true;
        });
        player.setOnEndOfMedia(this::finish);

        MediaView view = new MediaView(player);
        view.setPreserveRatio(true);
        view.setSmooth(true);

        view.setFitWidth(FilmScreen.WIDTH);
        view.setFitHeight(FilmScreen.HEIGHT);
        player.setOnReady(mine::play);

        StackPane root = new StackPane(view);
        root.setStyle("-fx-background-color: black;");
        panel.setScene(new Scene(root, Color.BLACK));
    }

    /** The player stopped with an error: a new one after a short wait, or on to the game. JavaFX thread. */
    private void again(MediaPlayer broken, String reason) {
        if (broken != player || finished.get()) {
            return; // an older player, or the intro is over
        }
        int wait = started ? -1 : tries.nextWait(); // a film that already played is not started over
        if (wait < 0) {
            fail(reason, null);
            return;
        }
        System.err.println("Intro: try " + (tries.used() + 1) + ", because " + reason);
        player = null;
        broken.dispose();
        SwingUtilities.invokeLater(watchdog::restart);
        PauseTransition pause = new PauseTransition(Duration.millis(wait));
        pause.setOnFinished(e -> {
            if (finished.get()) {
                return;
            }
            try {
                show(panel);
            } catch (RuntimeException ex) {
                fail("the video could not be opened", ex);
            }
        });
        pause.play();
    }

    /** The panel with the film. A new frame has to be drawn at the size of the window, by the screen around it. */
    private static final class Film extends JFXPanel {
        @Override
        public void repaint(long tm, int x, int y, int width, int height) {
            if (getParent() != null) {
                getParent().repaint();
                // Linux keeps finished drawing back for a moment; this sends every frame out at once
                SwingUtilities.invokeLater(Toolkit.getDefaultToolkit()::sync);
            }
        }
    }

    private void fail(String reason, Throwable error) {
        System.err.println("Intro skipped: " + reason + (error != null ? " (" + error + ")" : ""));
        finish();
    }

    /** Stops and frees the player, takes the video away and goes on. Safe to call more than once, from any thread. */
    private void finish() {
        if (!finished.compareAndSet(false, true)) {
            return;
        }
        try {
            Platform.runLater(() -> {
                try {
                    if (player != null) {
                        player.stop();
                        player.dispose();
                    }
                    if (panel != null) {
                        panel.setScene(null); // nothing is left to draw
                    }
                    if (copy != null) {
                        Files.deleteIfExists(copy);
                    }
                } catch (Throwable ignored) {
                    // the game goes on anyway
                }
            });
        } catch (Throwable ignored) {
            // JavaFX never started: nothing to stop
        }
        SwingUtilities.invokeLater(() -> {
            if (watchdog != null) {
                watchdog.stop();
            }
            if (ticker != null) {
                ticker.stop();
            }
            if (screen != null) {
                host.remove(screen);
                host.revalidate();
                host.repaint();
            }
            // The rest of the game is Swing. On macOS JavaFX stays, idle, until the game is closed: the
            // system goes on telling it about the screen, and after exit() that ends in an error.
            if (!MAC) {
                try {
                    Platform.runLater(Platform::exit); // after the clean-up above
                } catch (Throwable ignored) {
                    // JavaFX was not running
                }
            }
            next.run();
        });
    }
}
