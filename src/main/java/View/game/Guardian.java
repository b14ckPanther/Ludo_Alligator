package View.game;

import Model.PlayerColor;
import Model.Power;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Memory;
import View.ui.PowerArt;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Every color has a guardian of glass and gold: Red a phoenix, Blue a shark, Green a dragon and Yellow a fox with nine
 * tails. It comes out of the board round a piece and is gone again. A click or Space goes straight back to the game.
 * The pictures come from art/damascus/guardians.
 */
final class Guardian extends JComponent {
    static final int PICTURES = 84;
    static final double SECONDS = 2.8;
    private static final double FADE = 0.12;
    /** How much longer it stays when it brings a power. */
    static final double STAY = 1.4;
    static final int LONG_PICTURES = (int) Math.round(PICTURES * (SECONDS + STAY) / SECONDS);
    /** In a wide window more is cut off below, where only the board is, than above. */
    private static final double CUT_ABOVE = 0.2;

    private Reel<BufferedImage> reel;
    private double time;
    private int seen;
    private Runnable after;
    private Power power;
    private Anim.Tween running;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;
    private final CardPicture onCard = new CardPicture();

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
        return colors.stream().map(Guardian::clip).toList();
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
    static int pictureAt(double seconds) {
        return (int) Math.min(PICTURES - 1, Anim.clamp01(seconds / SECONDS) * PICTURES);
    }

    /** Shows the guardian of this color, then calls done. */
    void play(PlayerColor color, Runnable done) {
        play(color, null, done);
    }

    /** The guardian brings a power: it stays longer, and a card says what the player gets. Without a power as always. */
    void play(PlayerColor color, Power gift, Runnable done) {
        close();
        power = gift;
        after = done;
        time = 0;
        seen = -1;
        reel = power == null ? new Reel<>("guardian", PICTURES, i -> picture(color, i))
                : new Reel<>("guardian", LONG_PICTURES, i -> picture(color, pictureWithStay(i)));
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        Sfx.get().playClip(clip(color), 1f);
        double seconds = seconds();
        running = Anim.run((int) (seconds * 1000), Anim.Ease.LINEAR, t -> {
            time = t * seconds;
            int now = shownAt(time);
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
        onCard.letGo();
        Memory.tidy(1000);
    }

    /** With a gift the guardian moves back and forth once more in the middle, so there is time to read. */
    static int pictureWithStay(int number) {
        int more = LONG_PICTURES - PICTURES;
        int turn = PICTURES * 2 / 3;
        if (number <= turn) {
            return number;
        }
        return number <= turn + more / 2 ? 2 * turn - number : number - more;
    }

    private double seconds() {
        return power == null ? SECONDS : SECONDS + STAY;
    }

    /** The number of the picture in this scene that is seen now. */
    private int shownAt(double seconds) {
        int all = power == null ? PICTURES : LONG_PICTURES;
        return (int) Math.min(all - 1, Anim.clamp01(seconds / seconds()) * all);
    }

    /** "Shield: choose one of your pieces..." on a card at the bottom. */
    private void paintGift(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        double k = Math.max(1, getHeight() / 850.0);
        g.scale(k, k);
        double wide = getWidth() / k;
        Font head = Theme.display(900, 25f);
        Font line = Theme.ui(600, 16f);
        double text = Math.max(Words.width(g.getFontMetrics(head), power.title()),
                Words.width(g.getFontMetrics(line), power.text()));
        double w = Math.min(wide - 40, text + 124);
        double h = 84;
        double x = (wide - w) / 2;
        double y = getHeight() / k - h - 44;
        Shape plate = DamascusCard.plate(x, y, w, h, 14);
        g.setColor(new Color(20, 10, 5, 238));
        g.fill(plate);
        g.setColor(DamascusCard.BRASS);
        g.setStroke(new BasicStroke(1.8f));
        g.draw(plate);
        boolean turned = Words.rightToLeft();
        PowerArt.sign(g, power, turned ? x + w - 48 : x + 48, y + h / 2, 28);
        g.setFont(head);
        g.setColor(Theme.CHALK);
        Words.draw(g, power.title(), turned ? x + w - 92 - Words.width(g.getFontMetrics(), power.title()) : x + 92, y + 37);
        g.setFont(Text.shrink(g, line, power.text(), w - 112));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, power.text(), turned ? x + w - 92 - Words.width(g.getFontMetrics(), power.text()) : x + 92, y + 62);
        g.dispose();
    }

    /** How much of the scene is seen: it comes out of the board and goes back into it. */
    private double fade() {
        double left = seconds() - time;
        return Anim.clamp01(Math.min(time, left) / FADE);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (after == null) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        BufferedImage picture = reel.at(shownAt(time));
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
            onCard.stretch(g, picture, (getWidth() - w) / 2, (int) ((getHeight() - h) * CUT_ABOVE), w, h);
            if (power != null) {
                paintGift(g);
            }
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
