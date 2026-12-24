package View;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.GraphicsEnvironment;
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
 * screen goes fullscreen once, for the intro, the loading screen and the game together.
 * If JavaFX can't start, the video is missing or the system can't play it, the intro is
 * skipped and the game goes on to the loading screen - the reason is printed to stderr.
 *
 * <p>Holding Space for 0.7 s skips it. A quick tap does not, and neither does the mouse.
 * Start with -Dludo.intro=false to leave it out.
 */
public final class IntroVideo {
    /** How long Space must be held to skip. */
    static final long HOLD_NANOS = 700_000_000L;
    /** The hint is shown faintly for the first seconds, before any key is pressed. */
    private static final long HINT_NANOS = 3_000_000_000L;
    /** Linux sends release + press pairs while a key repeats; a press this soon after a release is the same hold. */
    private static final long REPEAT_GAP_NANOS = 90_000_000L;
    /** If the video has not started by then, it is skipped. */
    private static final int START_LIMIT_MS = 6000;
    private static final Color CHALK = Color.web("#F4EFE6");
    /** Kept here so the level set on it is not lost when the logger is garbage-collected. */
    private static final Logger JAVAFX_LOG = Logger.getLogger("javafx");

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    private final Runnable next;
    private final AtomicBoolean finished = new AtomicBoolean();
    private volatile boolean started;
    private final JComponent host;
    private JFXPanel panel;
    private Timer watchdog;

    // JavaFX thread only
    private MediaPlayer player;
    private AnimationTimer ticker;
    private Path copy;
    private HBox hint;
    private Arc ring;
    private long openedAt;
    private long holdStart = -1;
    private long releasedAt = -1;
    private double shown;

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
        panel = new JFXPanel(); // starts JavaFX; throws if it can't
        Platform.setImplicitExit(false);
        panel.setBackground(java.awt.Color.BLACK); // black, not grey, until the first frame
        host.add(panel);
        host.revalidate();
        panel.requestFocusInWindow();

        Platform.runLater(() -> {
            try {
                build(panel, video);
            } catch (Throwable e) {
                fail("the video could not be opened", e);
            }
        });
        watchdog = new Timer(START_LIMIT_MS, e -> {
            if (!started) {
                fail("the video did not start within " + START_LIMIT_MS / 1000 + " s", null);
            }
        });
        watchdog.setRepeats(false);
        watchdog.start();
    }

    /** Builds the scene and starts the player. JavaFX thread. */
    private void build(JFXPanel panel, URL video) throws Exception {
        // a file plays more reliably than a stream out of the jar
        copy = Files.createTempFile("ludo-intro", ".mp4");
        copy.toFile().deleteOnExit();
        try (InputStream in = video.openStream()) {
            Files.copy(in, copy, StandardCopyOption.REPLACE_EXISTING);
        }
        Media media = new Media(copy.toUri().toString());
        media.setOnError(() -> fail("the video could not be read: " + media.getError(), null));
        player = new MediaPlayer(media);
        player.setVolume("off".equalsIgnoreCase(System.getProperty("sound")) ? 0 : 1);
        player.setOnError(() -> fail("the video could not be played: " + player.getError(), null));
        player.setOnPlaying(() -> {
            if (!started) {
                openedAt = System.nanoTime(); // the hint's first seconds count from the first frame
            }
            started = true;
        });
        player.setOnEndOfMedia(this::finish);

        MediaView view = new MediaView(player);
        view.setPreserveRatio(true);
        view.setSmooth(true);

        StackPane root = new StackPane(view, hint());
        root.setStyle("-fx-background-color: black;");
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(root.widthProperty());
        clip.heightProperty().bind(root.heightProperty());
        root.setClip(clip);
        Runnable fit = () -> cover(view, media, root.getWidth(), root.getHeight());
        root.widthProperty().addListener(o -> fit.run());
        root.heightProperty().addListener(o -> fit.run());
        player.setOnReady(() -> {
            fit.run();
            player.play();
        });

        Scene scene = new Scene(root, Color.BLACK);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::pressed);
        scene.addEventFilter(KeyEvent.KEY_RELEASED, this::released);
        panel.setScene(scene);

        openedAt = System.nanoTime();
        ticker = new AnimationTimer() {
            @Override
            public void handle(long now) {
                tick(now);
            }
        };
        ticker.start();
    }

    /** Fills the window with the video, cutting the sides (or top and bottom) instead of stretching it. */
    private static void cover(MediaView view, Media media, double width, double height) {
        double w = media.getWidth();
        double h = media.getHeight();
        if (w <= 0 || h <= 0 || width <= 0 || height <= 0) {
            return;
        }
        double scale = Math.max(width / w, height / h);
        view.setFitWidth(w * scale);
        view.setFitHeight(h * scale);
    }

    /** "HOLD SPACE TO SKIP" with a ring that fills while Space is held, in the bottom-right corner. */
    private StackPane hint() {
        Circle track = new Circle(9, Color.TRANSPARENT);
        track.setStroke(CHALK.deriveColor(0, 1, 1, 0.25));
        track.setStrokeWidth(2.5);
        ring = new Arc(0, 0, 9, 9, 90, 0);
        ring.setType(ArcType.OPEN);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(CHALK);
        ring.setStrokeWidth(2.5);
        ring.setStrokeLineCap(StrokeLineCap.ROUND);
        StackPane dial = new StackPane(track, ring);
        dial.setMinSize(22, 22);
        dial.setMaxSize(22, 22);

        Text label = new Text("HOLD SPACE TO SKIP");
        label.setFill(CHALK);
        Font font = null;
        try (InputStream in = IntroVideo.class.getResourceAsStream("/fonts/Unbounded-700.ttf")) {
            if (in != null) {
                font = Font.loadFont(in, 12);
            }
        } catch (Exception ignored) {
            // the system font below
        }
        label.setFont(font != null ? font : Font.font("System", FontWeight.BOLD, 12));

        hint = new HBox(10, dial, label);
        hint.setAlignment(Pos.CENTER_LEFT);
        hint.setPadding(new Insets(8, 16, 8, 10));
        hint.setStyle("-fx-background-color: rgba(6,23,27,0.55); -fx-background-radius: 999;");
        hint.setMaxSize(HBox.USE_PREF_SIZE, HBox.USE_PREF_SIZE);
        hint.setOpacity(0);

        StackPane corner = new StackPane(hint);
        corner.setAlignment(Pos.BOTTOM_RIGHT);
        corner.setPadding(new Insets(0, 36, 32, 0));
        corner.setPickOnBounds(false);
        return corner;
    }

    private void pressed(KeyEvent e) {
        if (e.getCode() == KeyCode.SPACE) {
            if (holdStart < 0) {
                holdStart = System.nanoTime();
            }
            releasedAt = -1; // auto-repeat, or a repeat pair on Linux: still the same hold
            e.consume();
        }
    }

    private void released(KeyEvent e) {
        if (e.getCode() == KeyCode.SPACE && holdStart >= 0) {
            releasedAt = System.nanoTime();
            e.consume();
        }
    }

    /** Every frame: the ring, the hint's fade, and the skip once Space has been held long enough. */
    private void tick(long now) {
        if (releasedAt >= 0 && now - releasedAt > REPEAT_GAP_NANOS) {
            holdStart = -1; // let go: start over next time
            releasedAt = -1;
        }
        double held = 0;
        if (holdStart >= 0) {
            long end = releasedAt >= 0 ? releasedAt : now; // after a release the time stops counting
            held = Math.min(1, (end - holdStart) / (double) HOLD_NANOS);
        }
        shown = held > shown ? held : shown + (held - shown) * 0.2; // fills with the key, drains when let go
        ring.setLength(-360 * shown);

        double target = holdStart >= 0 ? 0.7 : now - openedAt < HINT_NANOS ? 0.4 : 0;
        hint.setOpacity(hint.getOpacity() + (target - hint.getOpacity()) * 0.15);

        if (held >= 1 && releasedAt < 0) {
            finish();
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
                    if (ticker != null) {
                        ticker.stop();
                    }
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
            if (panel != null) {
                host.remove(panel);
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
