package View.game;

import Model.PlayerColor;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The player of the alligator looks out of its mouth at the piece it bites. Space or a click closes the teeth, and
 * after a few seconds they close by themselves.
 */
final class JawsCutIn extends JComponent {
    private static final int WAIT = 3500;
    private static final int OPEN = 420;
    private static final int CLOSE = 170;
    /** Where the piece stands in the picture, and how far the teeth go to meet each other. */
    private static final double AT_X = 530 / 1360.0;
    private static final double AT_Y = 435 / 850.0;
    private static final double TOP_WAY = 0.29;
    private static final double BOTTOM_WAY = 0.24;
    private static final Color RED = new Color(0xFF463A);

    private BufferedImage room;
    private BufferedImage top;
    private BufferedImage bottom;
    private Runnable after;
    private Anim.Tween running;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;
    /** 0 is wide open and out of sight, 1 is ready to bite, 2 is closed. */
    private double jaws;
    private double waiting;
    private boolean closing;

    JawsCutIn() {
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                bite();
            }
        });
    }

    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    boolean isOpen() {
        return after != null;
    }

    void play(PlayerColor prey, Runnable done) {
        close();
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        after = done;
        closing = false;
        jaws = 0;
        waiting = 0;
        room = DamascusArt.read("hunt/jaws-" + prey.name().toLowerCase(Locale.ROOT) + ".jpg");
        top = DamascusArt.read("hunt/jaws-top.png");
        bottom = DamascusArt.read("hunt/jaws-bottom.png");
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        running = Anim.run(OPEN, Anim.Ease.OUT_CUBIC, t -> {
            jaws = t;
            repaint();
        }, () -> running = Anim.run(WAIT, Anim.Ease.LINEAR, t -> {
            waiting = t;
            repaint();
        }, this::bite));
    }

    /** The teeth close on the piece, and the board comes back. */
    void bite() {
        if (after == null || closing) {
            return;
        }
        closing = true;
        running.cancel();
        Sfx.get().playClip("hunt/bite", 1.1f);
        double from = jaws;
        running = Anim.run(CLOSE, Anim.Ease.LINEAR, t -> {
            jaws = Anim.lerp(from, 2, t * t);
            repaint();
        }, () -> running = Anim.run(130, Anim.Ease.LINEAR, t -> { }, this::finish));
    }

    private void finish() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends it and forgets what comes after it, for example when the hunt is left. */
    void close() {
        if (after == null) {
            return;
        }
        after = null;
        running.cancel();
        setVisible(false);
        room = null;
        top = null;
        bottom = null;
        behind = null;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (after == null) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        int w = getWidth();
        int h = getHeight();
        double shut = Math.max(0, jaws - 1);
        double shown = Anim.clamp01(jaws * 2.5);
        if (shown < 1 && behind != null) {
            g.drawImage(behind, 0, 0, w, h, null);
        }
        g.setComposite(AlphaComposite.SrcOver.derive((float) shown));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // it comes closer while it waits, and jumps when it bites
        double zoom = 1 + 0.05 * waiting + 0.22 * shut;
        double k = Math.max(w / (double) room.getWidth(), h / (double) room.getHeight());
        double wide = room.getWidth() * k;
        double high = room.getHeight() * k;
        double left = (w - wide) / 2;
        double up = (h - high) / 2;
        double cx = left + wide * AT_X;
        double cy = up + high * AT_Y;
        draw(g, room, cx + (left - cx) * zoom, cy + (up - cy) * zoom, wide * zoom, high * zoom);
        if (shut == 0) {
            aim(g, cx, cy, high * 0.125);
        }
        double open = 1 - Math.min(1, jaws);
        double topY = up + high * (TOP_WAY * shut - 0.3 * open);
        double bottomY = up - high * (BOTTOM_WAY * shut - 0.3 * open);
        g.setColor(Color.BLACK);
        g.fill(new Rectangle2D.Double(0, 0, w, Math.max(0, topY + 1)));
        g.fill(new Rectangle2D.Double(0, bottomY + high - 1, w, Math.max(0, h - bottomY - high + 1)));
        draw(g, top, left, topY, wide, high);
        draw(g, bottom, left, bottomY, wide, high);
        if (shut > 0.75) {
            g.setColor(Theme.alpha(Color.BLACK, (float) ((shut - 0.75) * 4)));
            g.fillRect(0, 0, w, h);
        }
        if (!closing) {
            word(g, w, h);
        }
        g.dispose();
    }

    private static void draw(Graphics2D g, BufferedImage picture, double x, double y, double w, double h) {
        g.drawImage(picture, (int) Math.round(x), (int) Math.round(y), (int) Math.ceil(w), (int) Math.ceil(h), null);
    }

    private void aim(Graphics2D g, double x, double y, double r) {
        double beat = 1 + 0.04 * Math.sin(waiting * 40);
        Graphics2D ga = Theme.quality(g);
        for (int layer = 0; layer < 2; layer++) {
            ga.setStroke(new BasicStroke(layer == 0 ? 11 : 4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            ga.setColor(Theme.alpha(RED, layer == 0 ? 0.25f : 0.95f));
            for (int part = 0; part < 4; part++) {
                ga.draw(new Arc2D.Double(x - r * beat, y - r * 1.5 * beat, r * 2 * beat, r * 3 * beat, part * 90 + 16, 58,
                        Arc2D.OPEN));
            }
        }
        ga.dispose();
    }

    private void word(Graphics2D g0, int w, int h) {
        Graphics2D g = Theme.quality(g0);
        Font font = Theme.display(900, 26f);
        g.setFont(font);
        String text = "Space: bite";
        double wide = Words.width(g.getFontMetrics(), text) + 90;
        double x = (w - wide) / 2;
        double y = h - 104;
        g.setColor(new Color(80, 14, 10, 235));
        g.fill(DamascusCard.plate(x, y, wide, 58, 12));
        g.setColor(RED);
        g.setStroke(new BasicStroke(2f));
        g.draw(DamascusCard.plate(x, y, wide, 58, 12));
        g.setColor(Theme.CHALK);
        Words.draw(g, text, x + 45, y + 38);
        g.dispose();
    }
}
