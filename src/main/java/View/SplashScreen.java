package View;

import View.screens.HomeScreen;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The loading screen between the intro and the main menu, laid over the game window.
 *
 * <p>The loading itself starts the moment the game is launched ({@link #startLoading}), on a
 * background thread, so it goes on while the intro plays. The bar shows how far it really is.
 * When it is done, the main menu is built under this screen and given a moment to settle, then
 * this screen fades away over it. It stays at least 1.5 s so it doesn't flash, and can't be skipped.
 */
public final class SplashScreen extends JComponent {
    /** One piece of loading work, with what the player reads under the bar meanwhile. */
    public record Step(String label, Runnable work) { }

    private static final long MIN_MILLIS = 1500;
    /** The menu is built once the screen has been seen for this long, so its first frame is not held up. */
    private static final long BUILD_AFTER_MILLIS = 250;
    /** Time for the menu's pictures and first frames to settle before it is shown. */
    private static final long SETTLE_MILLIS = 600;
    private static final long FADE_MILLIS = 350;
    /** Sounds are made on their own thread; we wait for them at most this long, then they finish on their own. */
    private static final long SOUND_WAIT_MILLIS = 2500;
    private static final Color[] PLAYERS = {
        new Color(0xEF4B4F), new Color(0x1DB36B), new Color(0xFFBF1F), new Color(0x3A78F2)
    };

    private static volatile float progress;
    private static volatile String label = "Loading";
    private static volatile boolean loaded;

    private final long openedAt = System.currentTimeMillis();
    private final BufferedImage icon = AppIcon.render(160);
    private final Timer frames = new Timer(16, e -> repaint());
    private long builtAt = -1;
    private long fadeFrom = -1;
    private float shown;

    private SplashScreen() {
        setOpaque(false); // see-through while it fades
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
        host.add(splash);
        host.revalidate();
        host.repaint();
        splash.frames.start();
        Timer steps = new Timer(30, null);
        steps.addActionListener(e -> {
            long now = System.currentTimeMillis();
            long seen = now - splash.openedAt;
            if (splash.builtAt < 0 && loaded && seen >= BUILD_AFTER_MILLIS) {
                label = "Opening the game";
                try {
                    buildGame.run();
                } finally {
                    splash.builtAt = System.currentTimeMillis();
                }
            } else if (splash.builtAt >= 0 && splash.fadeFrom < 0
                    && now - splash.builtAt >= SETTLE_MILLIS && seen >= MIN_MILLIS) {
                label = "Ready";
                splash.fadeFrom = now;
            } else if (splash.fadeFrom >= 0 && now - splash.fadeFrom >= FADE_MILLIS) {
                steps.stop();
                splash.frames.stop();
                host.remove(splash);
                done.run();
            }
        });
        steps.start();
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
        }));
        return steps;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        long now = System.currentTimeMillis();
        if (fadeFrom >= 0) {
            float left = 1f - Math.min(1f, (now - fadeFrom) / (float) FADE_MILLIS);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, left * left));
        }
        int w = getWidth();
        int h = getHeight();
        g.setColor(Theme.INK);
        g.fillRect(0, 0, w, h);
        g.setPaint(new RadialGradientPaint(w / 2f, h * 0.42f, Math.max(w, h) * 0.55f, new float[] {0f, 1f},
                new Color[] {Theme.alpha(Theme.INK_3, 0.9f), Theme.alpha(Theme.INK, 0f)}));
        g.fillRect(0, 0, w, h);

        double t = (now - openedAt) / 1000.0;
        int cy = h / 2 - 40;

        // the icon, with a soft gold glow that breathes
        int size = icon.getWidth();
        float glow = 0.10f + 0.05f * (float) Math.sin(t * 2.2);
        g.setColor(Theme.alpha(Theme.GOLD, glow));
        g.fill(new Ellipse2D.Double(w / 2.0 - size * 0.7, cy - size / 2.0 - 34 - size * 0.2, size * 1.4, size * 1.4));
        g.drawImage(icon, w / 2 - size / 2, cy - size / 2 - 34, null);

        // LUDO in chalk, ALLIGATOR in gold
        g.setFont(Theme.display(900, 30f));
        FontMetrics fm = g.getFontMetrics();
        String a = "LUDO ";
        String b = "ALLIGATOR";
        int tx = w / 2 - (fm.stringWidth(a) + fm.stringWidth(b)) / 2;
        int ty = cy + size / 2 + 6;
        g.setColor(Theme.CHALK);
        g.drawString(a, tx, ty);
        g.setColor(Theme.GOLD);
        g.drawString(b, tx + fm.stringWidth(a), ty);

        // four pieces in the players' colours, hopping one after another
        int dotY = ty + 46;
        for (int i = 0; i < PLAYERS.length; i++) {
            double phase = (t * 2.4 - i * 0.18) % 1.0;
            double hop = phase < 0.5 ? Math.sin(phase * 2 * Math.PI) : 0;
            double x = w / 2.0 + (i - 1.5) * 26;
            double y = dotY - hop * 12;
            g.setColor(Theme.alpha(Color.BLACK, 0.25f));
            g.fill(new Ellipse2D.Double(x - 6 + hop * 2, dotY + 8, 12 - hop * 4, 3));
            g.setColor(PLAYERS[i]);
            g.fill(new Ellipse2D.Double(x - 7, y - 7, 14, 14));
        }

        // thin gold bar: the assets are most of it, opening the game window is the last part
        float real = loaded ? (builtAt >= 0 ? 1f : 0.95f) : progress * 0.95f;
        shown += (real - shown) * 0.18f;
        int barW = 280;
        int barX = w / 2 - barW / 2;
        int barY = dotY + 34;
        g.setColor(Theme.alpha(Theme.CHALK, 0.12f));
        g.fill(new RoundRectangle2D.Double(barX, barY, barW, 3, 3, 3));
        g.setColor(Theme.GOLD);
        g.fill(new RoundRectangle2D.Double(barX, barY, barW * Math.min(1f, shown), 3, 3, 3));

        g.setFont(Theme.ui(500, 13f));
        fm = g.getFontMetrics();
        String text = label + "  " + Math.round(real * 100) + "%";
        g.setColor(Theme.CHALK_DIM);
        g.drawString(text, w / 2 - fm.stringWidth(text) / 2, barY + 26);
        g.dispose();
    }
}
