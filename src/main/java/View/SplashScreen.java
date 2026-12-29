package View;

import View.screens.HomeScreen;
import View.ui.Movie;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.RenderingHints;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * The loading screen between the intro and the main menu, laid over the game window.
 *
 * <p>The loading itself starts the moment the game is launched ({@link #startLoading}), on a
 * background thread, so it goes on while the intro plays. The bar shows how far it really is.
 * Meanwhile the four players stand at the water where the alligator waits, a film of about 4 s.
 * When the loading is done the main menu is built under this screen; the film can be skipped once
 * the menu is ready. At the end the camera goes into the open jaws and comes out in the menu.
 */
public final class SplashScreen extends JComponent {
    /** One piece of loading work, with what the player reads under the bar meanwhile. */
    public record Step(String label, Runnable work) { }

    private static final long MIN_MILLIS = 1500;
    /** The film is about 4 s; the menu never waits longer than this for it. */
    private static final long MAX_MILLIS = 7000;
    /** The menu is built once the screen has been seen for this long, so its first frame is not held up. */
    private static final long BUILD_AFTER_MILLIS = 250;
    /** Time for the menu's pictures and first frames to settle before it is shown. */
    private static final long SETTLE_MILLIS = 600;
    private static final long FADE_MILLIS = 620;
    /** A key that is held repeats faster than this, so a press this early began in the intro. */
    private static final long HELD_MILLIS = 300;
    /** Sounds are made on their own thread; we wait for them at most this long, then they finish on their own. */
    private static final long SOUND_WAIT_MILLIS = 2500;
    /** The water and the roar of the film; it goes on a little while the camera is in the jaws. */
    static final String SOUND = "splash";
    private static final Color BRASS = new Color(0xE9B75C);
    private static final Color NIGHT = new Color(0x0D0805);

    private static volatile float progress;
    private static volatile String label = "Loading";
    private static volatile boolean loaded;

    private final long openedAt = System.currentTimeMillis();
    private final Movie film = new Movie("/damascus/movies/attack.reel");
    private final Timer frames = new Timer(1000 / 24, e -> repaint());
    private long builtAt = -1;
    private long fadeFrom = -1;
    private float shown;
    /** The player has seen enough of the film. */
    private boolean skipped;
    private boolean heard;
    /** Space is still down from the intro, which is skipped by holding it. */
    private boolean held;

    SplashScreen() {
        setOpaque(false); // see-through while it fades
        setFocusable(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /**
     * Every key of the window comes here first while the film plays. The menu that is built under
     * it takes the keyboard, so a listener on this component would never hear Space.
     *
     * @return true if the key was for the film and must not reach the menu
     */
    boolean key(KeyEvent e) {
        if (e.isMetaDown() || e.getKeyCode() == KeyEvent.VK_F11) {
            return false; // quitting and full screen work here too
        }
        boolean skipKey = e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER;
        if (skipKey && e.getID() == KeyEvent.KEY_RELEASED) {
            held = false;
        } else if (skipKey && e.getID() == KeyEvent.KEY_PRESSED) {
            if (System.currentTimeMillis() - openedAt < HELD_MILLIS) {
                held = true; // still down from skipping the intro
            }
            if (!held) {
                skip();
            }
        }
        return true;
    }

    boolean isSkipped() {
        return skipped;
    }

    /** The menu is ready under the film, so the player may go to it. */
    private boolean canGoOn() {
        return builtAt >= 0 && System.currentTimeMillis() - builtAt >= SETTLE_MILLIS;
    }

    /** Starts the sound with the film; if the sounds were not ready yet, it joins in at the right place. */
    private void sound() {
        if (!heard && film.position() > 0 && !film.isOver()) {
            heard = Sfx.get().playClip(SOUND, 1f, film.seconds());
        }
    }

    /** Remembered when it comes too early: then the menu opens the moment it is ready. */
    private void skip() {
        skipped = true;
    }

    /** Starts loading fonts, pictures, sounds and then {@code extra}, on a background thread. Call once, at launch. */
    public static void startLoading(List<Step> extra) {
        List<Step> steps = new ArrayList<>(ownSteps());
        steps.addAll(extra);
        Thread loader = new Thread(() -> {
            for (int i = 0; i < steps.size(); i++) {
                Step step = steps.get(i);
                label = step.label();
                try {
                    step.work().run();
                } catch (RuntimeException e) {
                    // a missing asset is not a reason to stop: the game has fallbacks for each
                    System.err.println("Loading: " + step.label() + " failed (" + e + ")");
                }
                progress = (i + 1) / (float) steps.size();
            }
            loaded = true;
        }, "ludo-loading");
        loader.setDaemon(true);
        loader.setPriority(Thread.NORM_PRIORITY - 1); // the intro's video comes first
        loader.start();
    }

    /**
     * Shows the loading screen inside {@code host} (a component over the game window). When loading is
     * done it calls {@code buildGame}, waits for the menu to settle, fades out and calls {@code done}.
     * Call on the Swing thread.
     */
    public static void show(JComponent host, Runnable buildGame, Runnable done) {
        SplashScreen splash = new SplashScreen();
        host.setOpaque(true); // the menu under the film is not drawn until it is seen
        host.add(splash);
        host.revalidate();
        host.repaint();
        splash.requestFocusInWindow();
        KeyboardFocusManager keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        KeyEventDispatcher keys = splash::key;
        keyboard.addKeyEventDispatcher(keys);
        splash.frames.start();
        Timer steps = new Timer(30, null);
        steps.addActionListener(e -> {
            long now = System.currentTimeMillis();
            long seen = now - splash.openedAt;
            if (splash.fadeFrom < 0) {
                splash.sound();
            }
            if (splash.builtAt < 0 && loaded && seen >= BUILD_AFTER_MILLIS) {
                label = "Opening the game";
                splash.build(buildGame, () -> keyboard.removeKeyEventDispatcher(keys));
            } else if (splash.mayFade(seen)) {
                label = "Ready";
                splash.fade(now);
                host.setOpaque(false);
            } else if (splash.fadeFrom >= 0 && now - splash.fadeFrom >= FADE_MILLIS) {
                steps.stop();
                splash.frames.stop();
                splash.film.close();
                keyboard.removeKeyEventDispatcher(keys);
                host.remove(splash);
                done.run();
            }
        });
        steps.start();
    }

    /** Makes the game under this screen. The message about a failure needs the keys, so {@code giveKeys} runs then. */
    private void build(Runnable buildGame, Runnable giveKeys) {
        try {
            buildGame.run();
        } catch (RuntimeException | Error error) {
            giveKeys.run();
            throw error;
        } finally {
            builtAt = System.currentTimeMillis();
        }
    }

    /** The game is ready, and the film is over, was skipped or has taken long enough. */
    private boolean mayFade(long seen) {
        return builtAt >= 0 && fadeFrom < 0 && canGoOn() && seen >= MIN_MILLIS
                && (skipped || film.isOver() || seen >= MAX_MILLIS);
    }

    private void fade(long now) {
        fadeFrom = now;
        if (!film.isOver()) {
            Sfx.get().fadeClips();
        }
        frames.setDelay(16);
    }

    /** What the screen itself loads: every font weight, the pictures, and the sounds. */
    private static List<Step> ownSteps() {
        List<Step> steps = new ArrayList<>();
        for (int weight : new int[] {500, 700, 900}) {
            steps.add(new Step("Loading fonts", () -> Theme.display(weight, 12f)));
        }
        for (int weight : new int[] {400, 500, 600, 700, 800}) {
            steps.add(new Step("Loading fonts", () -> Theme.ui(weight, 12f)));
        }
        for (int weight : new int[] {400, 600}) {
            steps.add(new Step("Loading fonts", () -> Theme.mono(weight, 12f)));
        }
        steps.add(new Step("Loading pictures", () -> {
            for (int size : new int[] {16, 32, 48, 64, 128, 160, 256, 512}) {
                AppIcon.render(size);
            }
        }));
        steps.add(new Step("Loading pictures", HomeScreen::preloadPicture));
        steps.add(new Step("Loading sounds", () -> {
            Sfx sounds = Sfx.get();
            long until = System.currentTimeMillis() + SOUND_WAIT_MILLIS;
            while (!sounds.loaded() && System.currentTimeMillis() < until) {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            sounds.loadClips(List.of(SOUND));
        }));
        return steps;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        long now = System.currentTimeMillis();
        if (fadeFrom >= 0) {
            // the camera goes into the open jaws, and the menu is behind them
            double t = Math.min(1, (now - fadeFrom) / (double) FADE_MILLIS);
            double k = 1 + 1.6 * t * t;
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - t * t)));
            g.translate(w * 0.5, h * 0.4);
            g.scale(k, k);
            g.translate(-w * 0.5, -h * 0.4);
        }
        // these boxes lie on whole pixels, so they need no smooth edges
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(NIGHT);
        g.fillRect(0, 0, w, h);
        film.paint(g, w, h);
        if (fadeFrom < 0) {
            // dark below, so the letters can be read over the film
            g.setPaint(new GradientPaint(0, h * 0.62f, Theme.alpha(NIGHT, 0f), 0, h, Theme.alpha(NIGHT, 0.92f)));
            g.fillRect(0, (int) (h * 0.62), w, h - (int) (h * 0.62));
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            paintBar(g, w, h);
        }
        g.dispose();
    }

    /** The name of the group, and a thin brass bar with how far the loading really is. */
    private void paintBar(Graphics2D g, int w, int h) {
        int x = Math.max(40, w / 24);
        int y = h - Math.max(46, h / 16);
        float real = loaded ? (builtAt >= 0 ? 1f : 0.95f) : progress * 0.95f;
        shown += (real - shown) * 0.18f;
        g.setFont(Theme.logo(34f));
        g.setColor(BRASS);
        Words.draw(g, "GROUP ALLIGATOR", x, y - 18);
        g.setColor(Theme.alpha(BRASS, 0.25f));
        g.fillRect(x, y, w - 2 * x, 2);
        g.setColor(BRASS);
        g.fillRect(x, y, Math.round((w - 2 * x) * Math.min(1f, shown)), 2);
        g.setFont(Theme.ui(500, 13f));
        FontMetrics fm = g.getFontMetrics();
        String text = canGoOn() ? "Press Space to continue" : label + "  " + Math.round(real * 100) + "%";
        g.setColor(Theme.CHALK);
        Words.draw(g, text, w - x - Words.width(fm, text), y - 18);
    }
}
