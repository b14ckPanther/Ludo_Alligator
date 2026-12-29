package View.game;

import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The scene of a betrayal in The Hunt: one drawing for each traitor, who looks away and pushes a friend forward.
 * The band opens over the whole screen, and at the push the picture jumps after the friend. A click or Space skips it.
 */
final class BetrayalCutIn extends JComponent {
    private static final double PUSH = 0.95;
    private static final double END = 3.1;
    private static final double CLOSE = 0.16;
    /** Half of the opening, in heights of the window, when it covers the whole screen. */
    private static final double WHOLE = 0.6;
    private static final double LINE = 0.3;

    private PlayerColor who;
    private double time;
    private int soundsPlayed;
    private Runnable after;
    private Anim.Tween running;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    BetrayalCutIn() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /** What a traitor says. */
    static String line(PlayerColor color) {
        return switch (color) {
            case RED -> "You first.";
            case GREEN -> "Someone has to fall.";
            case YELLOW -> "Nothing personal.";
            case BLUE -> "Sorry.";
        };
    }

    static String voice(PlayerColor color) {
        return "lines/" + color.name().toLowerCase(Locale.ROOT) + "-betray";
    }

    static BufferedImage picture(PlayerColor color) {
        return CaptureCutIn.face(color, "betray");
    }

    /** Reads the drawing and the voice while the player still thinks, so the scene starts at once. */
    static void prepare(PlayerColor color) {
        if (!Quality.scenes()) {
            return;
        }
        Thread maker = new Thread(() -> {
            picture(color);
            CutInPictures.keepWord(line(color));
            Sfx.get().loadClips(List.of(voice(color)));
        }, "betrayal-scene");
        maker.setDaemon(true);
        maker.start();
    }

    /** What lies under the scene. It is painted once, when a scene begins. */
    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    boolean isOpen() {
        return after != null;
    }

    /** Shows the scene, then calls done. Without effects done is called right away. */
    void play(PlayerColor traitor, Runnable done) {
        close();
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        who = traitor;
        after = done;
        time = 0;
        soundsPlayed = 0;
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        running = Anim.run((int) (END * 1000), Anim.Ease.LINEAR, t -> {
            time = t * END;
            sounds();
            repaint();
        }, this::skip);
    }

    /** Ends the scene now and goes on with the game. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the scene and forgets what comes after it, for example when the game is left. */
    void close() {
        if (after == null) {
            return;
        }
        after = null;
        if (running != null) {
            running.cancel();
            running = null;
        }
        Sfx.get().stopClips();
        setVisible(false);
        behind = null;
        CaptureCutIn.rest();
        Memory.tidy(1000);
    }

    private void sounds() {
        double[] at = {0, LINE, PUSH};
        String[] clip = {"cutin/slam", voice(who), "cutin/slash"};
        float[] gain = {0.6f, 1.3f, 0.5f};
        while (soundsPlayed < at.length && time >= at[soundsPlayed]) {
            Sfx.get().playClip(clip[soundsPlayed], gain[soundsPlayed]);
            soundsPlayed++;
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (after == null) {
            return;
        }
        Graphics2D g = Theme.quality(graphics);
        int w = getWidth();
        int h = getHeight();
        if (behind != null) {
            g.drawImage(behind, 0, 0, w, h, null);
        }
        double open = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(time / 0.22));
        double half = h * WHOLE * open * (1 - Math.pow(Anim.clamp01((time - END + CLOSE) / CLOSE), 2));
        if (half < 1) {
            g.dispose();
            return;
        }
        Shape old = g.getClip();
        g.clip(CaptureCutIn.band(-w * 0.02, w * 1.02, w, h, half));
        paintDrawing(g, w, h);
        double white = 0.7 * (1 - time / 0.10);
        if (white > 0.01) {
            g.setColor(Theme.alpha(Color.WHITE, (float) white));
            g.fillRect(0, 0, w, h);
        }
        CaptureCutIn.say(g, line(who), w * 0.965, h * 0.83, h * 0.20, w * 0.56, time - LINE);
        g.setClip(old);
        CaptureCutIn.paintEdges(g, w, h, half);
        g.dispose();
    }

    /** First slowly closer to the face, then with one jump after the hand to the friend. */
    private void paintDrawing(Graphics2D g, int w, int h) {
        BufferedImage picture = picture(who);
        double jump = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((time - PUSH) / 0.18));
        double zoom = 1.24 + 0.04 * Math.min(time, PUSH) / PUSH - 0.18 * jump + 0.012 * Math.max(0, time - PUSH);
        double s = Math.max(w / (double) picture.getWidth(), h / (double) picture.getHeight()) * zoom;
        double[] shake = CaptureCutIn.shake(h * 0.014 * (time < PUSH ? 0 : Math.max(0, 1 - (time - PUSH) / 0.4)), time);
        double roomX = picture.getWidth() * s - w;
        double roomY = picture.getHeight() * s - h;
        double x = -roomX * jump + shake[0];
        double y = -roomY * (0.12 + 0.3 * jump) + shake[1];
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // the shake never shows what lies behind the drawing
        g.drawImage(picture, new AffineTransform(s, 0, 0, s, Math.min(0, Math.max(-roomX, x)),
                Math.min(0, Math.max(-roomY, y))), null);
    }
}
