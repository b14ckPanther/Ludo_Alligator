package View.game;

import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Sfx;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Every color has a guardian of glass and gold: Red a phoenix, Blue a shark, Green a dragon and Yellow a fox with nine
 * tails. It comes out of the board round a piece and is gone again. A click or Space goes straight back to the game.
 * The pictures come from art/damascus/guardians.
 */
final class Guardian extends JComponent {
    static final int PICTURES = 84;
    static final double SECONDS = 2.8;
    /** The short scene shows the same movement faster, with every third picture. */
    static final int STEP = 3;
    static final double BRIEF = 1.1;
    private static final double FADE = 0.12;
    /** In a wide window more is cut off below, where only the board is, than above. */
    private static final double CUT_ABOVE = 0.2;

    private Reel<BufferedImage> reel;
    private boolean brief;
    private double time;
    private int seen;
    private Runnable after;
    private Anim.Tween running;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    Guardian() {
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /** True when the guardians are turned on. */
    static boolean on() {
        return Quality.scenes() && Settings.on(Settings.Flag.GUARDIANS);
    }

    /** The sounds of these colors, for {@link Sfx#loadClips}. */
    static List<String> clips(Collection<PlayerColor> colors) {
        return Stream.concat(colors.stream().map(Guardian::clip), Stream.of("guardians/brief")).toList();
    }

    private static String clip(PlayerColor color) {
        return "guardians/" + nameOf(color);
    }

    private static String nameOf(PlayerColor color) {
        return color.name().toLowerCase(Locale.ROOT);
    }

    /** What lies under the scene. It is painted once, when a scene begins. */
    void behind(Consumer<Graphics2D> under) {
        this.under = under;
    }

    boolean isOpen() {
        return after != null;
    }

    /** Which picture is seen after this many seconds. */
    static int pictureAt(double seconds, boolean brief) {
        double k = Anim.clamp01(seconds / (brief ? BRIEF : SECONDS));
        int pictures = brief ? PICTURES / STEP : PICTURES;
        return (int) Math.min(pictures - 1, k * pictures);
    }

    /** Shows the guardian of this color, then calls done. */
    void play(PlayerColor color, boolean brief, Runnable done) {
        close();
        this.brief = brief;
        after = done;
        time = 0;
        seen = -1;
        int step = brief ? STEP : 1;
        reel = new Reel<>("guardian", PICTURES / step, i -> picture(color, i * step));
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        Sfx.get().playClip(brief ? "guardians/brief" : clip(color), 1f);
        double seconds = brief ? BRIEF : SECONDS;
        running = Anim.run((int) (seconds * 1000), Anim.Ease.LINEAR, t -> {
            time = t * seconds;
            int now = pictureAt(time, brief);
            // between two pictures nothing changes, so nothing is painted
            if (now != seen || fade() < 1) {
                seen = now;
                repaint();
            }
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
        reel.close();
        reel = null;
        Sfx.get().stopClips();
        setVisible(false);
        behind = null;
        Memory.tidy(1000);
    }

    /** How much of the scene is seen: it comes out of the board and goes back into it. */
    private double fade() {
        double left = (brief ? BRIEF : SECONDS) - time;
        return Anim.clamp01(Math.min(time, left) / FADE);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (after == null) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        BufferedImage picture = reel.at(pictureAt(time, brief));
        double fade = picture == null ? 0 : fade();
        if (fade < 1 && behind != null) {
            g.drawImage(behind, 0, 0, getWidth(), getHeight(), null);
        }
        if (fade > 0) {
            double s = Math.max(getWidth() / (double) picture.getWidth(), getHeight() / (double) picture.getHeight());
            int w = (int) Math.ceil(picture.getWidth() * s);
            int h = (int) Math.ceil(picture.getHeight() * s);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setComposite(AlphaComposite.SrcOver.derive((float) fade));
            g.drawImage(picture, (getWidth() - w) / 2, (int) ((getHeight() - h) * CUT_ABOVE), w, h, null);
        }
        g.dispose();
    }

    static BufferedImage picture(PlayerColor color, int number) {
        String file = "/damascus/guardians/" + nameOf(color) + "-" + number + ".jpg";
        try {
            BufferedImage raw = ImageIO.read(Guardian.class.getResource(file));
            BufferedImage out = new BufferedImage(raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.drawImage(raw, 0, 0, null);
            g.dispose();
            return out;
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture " + file, e);
        }
    }
}
