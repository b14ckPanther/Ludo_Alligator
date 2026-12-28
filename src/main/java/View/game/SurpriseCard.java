package View.game;

import Model.Player;
import Model.Surprise;
import Model.Trace;
import View.ui.DamascusCard;
import View.ui.Anim;
import View.ui.GlowAtlas;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.OldLook;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * The surprise card over the board (P-SUR-1). It shows an old Damascus box,
 * the box opens and its light shows what happened, and it waits for a click (or Space/Enter) before
 * the game goes on, so the player can read it.
 *
 * Like the question card, the screen opens it when the game reports a
 * surprise (Observer).
 */
final class SurpriseCard extends JComponent {
    private static final double W = 390;
    private static final double H = 500;
    /** Room round the kept picture of the card, for its shadow. */
    private static final int EDGE = 30;
    private static final int FLAME = 0xFFB040;
    private static final Map<Integer, BufferedImage> SOFT = new HashMap<>();
    private static final BufferedImage BOX = read();

    private final Timer life = new Timer(1000 / 30, e -> repaintCard());
    private final StillFrame front = new StillFrame();
    private Surprise frontOf;
    private long opened;

    private Player player;
    private Surprise surprise;
    private double turn;
    private float shown;
    private boolean readable;
    /** A computer player wants to go on before the box is open: the card closes as soon as it is. */
    private boolean closeWhenOpen;
    private Runnable after;

    SurpriseCard() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                close();
            }
        });
    }

    boolean isOpen() {
        return isVisible();
    }

    /** Shows the card for this surprise. {@code after} runs when the player closes it; a smaller pace opens the box faster. */
    void open(Player player, Surprise surprise, double pace, Runnable after) {
        Trace.here();
        this.player = player;
        this.surprise = surprise;
        this.after = after;
        turn = 0;
        frontOf = null;
        opened = System.nanoTime();
        readable = false;
        closeWhenOpen = false;
        setVisible(true);
        Sfx.get().play(Sfx.Sound.SURPRISE);
        if (!Quality.still()) {
            life.start();
        }
        Anim.run(220, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) t;
            repaint();
        }, () -> Anim.delay((int) (750 * pace), () -> Anim.run((int) (620 * pace), Anim.Ease.IN_OUT_CUBIC, t -> {
            turn = t;
            repaint();
        }, () -> {
            readable = true;
            if (closeWhenOpen) {
                close();
            }
        })));
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (!visible) {
            life.stop();
        }
    }

    /** Only the card and its light move. */
    private void repaintCard() {
        int w = (int) (W * 2.2);
        int h = (int) (H * 1.75);
        repaint((getWidth() - w) / 2, (getHeight() - h) / 2, w, h);
    }

    private static BufferedImage read() {
        try {
            return ImageIO.read(SurpriseCard.class.getResource("/damascus/cards/box.jpg"));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture of the box", e);
        }
    }

    /** Closes the card for a computer player; if the box is still opening, right after that. */
    void closeByItself() {
        if (readable) {
            close();
        } else {
            closeWhenOpen = isVisible();
        }
    }

    /** Closes the card once its outcome is showing. */
    void close() {
        if (!isVisible() || !readable) {
            return;
        }
        readable = false;
        setVisible(false);
        Runnable next = after;
        after = null;
        if (next != null) {
            next.run();
        }
    }

    /** Good outcomes are drawn in gold, bad ones in red. */
    static boolean isGood(Surprise s) {
        return s == Surprise.TO_FINISH || s == Surprise.PUSH_BACK || s == Surprise.ULTRA_ROLL;
    }

    static Icon iconFor(Surprise s) {
        return switch (s) {
            case TO_FINISH -> Icon.FLAG;
            case PUSH_BACK, ULTRA_ROLL -> Icon.DICE;
            case TO_CASTLE, BACK_THREE -> Icon.BACK;
            case LOSE_TURN -> Icon.PAUSE;
        };
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (surprise == null) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        g.setColor(new Color(14, 7, 3, (int) (170 * shown)));
        g.fillRect(0, 0, getWidth(), getHeight());
        double t = (System.nanoTime() - opened) / 1e9;
        g.translate(getWidth() / 2.0, getHeight() / 2.0);
        g.scale(0.9 + 0.1 * shown, 0.9 + 0.1 * shown);
        Color accent = isGood(surprise) ? Theme.GOLD : Theme.DANGER;
        // a glow behind the card that breathes
        double glow = 0.30 + 0.08 * Math.sin(t * 2.4);
        boolean old = OldLook.on();
        if (!old) {
            light(g, turn < 0.5 ? FLAME : accent.getRGB() & 0xFFFFFF, 0, 0, W * 1.05, H * 0.85, glow * shown);
        }
        if (turn < 0.5 && old) {
            paintOldBack(g);
        } else if (turn < 0.5) {
            paintBox(g, t);
        } else {
            if (!surprise.equals(frontOf)) {
                front.clear();
                frontOf = surprise;
            }
            Graphics2D gf = (Graphics2D) g.create();
            double k = 1.12 - 0.12 * Anim.clamp01((turn - 0.5) * 2);
            gf.scale(k, k);
            gf.translate(-W / 2 - EDGE, -H / 2 - EDGE);
            front.paint(gf, (int) W + EDGE * 2, (int) H + EDGE * 2, gp -> {
                Graphics2D gq = Theme.quality(gp);
                gq.translate(W / 2 + EDGE, H / 2 + EDGE);
                paintFront(gq);
                gq.dispose();
            });
            gf.dispose();
        }
        if (old) {
            g.dispose();
            return;
        }
        paintSparks(g, t);
        // the light of the box fills everything, and the card is there when it goes
        double flash = turn <= 0 || turn >= 1 ? 0 : Math.sin(Math.PI * turn);
        if (flash > 0) {
            light(g, 0xFFD890, 0, 0, W * (0.6 + 1.6 * flash), W * (0.6 + 1.6 * flash), Math.min(1, flash * 1.3));
        }
        g.dispose();
    }

    /** In the old look the card has a back with a gift on it. */
    private void paintOldBack(Graphics2D g) {
        Color violet = BoardView.SURPRISE_FILL;
        g.setPaint(new GradientPaint((float) (-W / 2), (float) (-H / 2), Theme.mix(violet, Color.WHITE, 0.15f),
                (float) (W / 2), (float) (H / 2), Theme.mix(violet, Color.BLACK, 0.35f)));
        g.fill(new RoundRectangle2D.Double(-W / 2, -H / 2, W, H, 32, 32));
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke(2f));
        g.draw(new RoundRectangle2D.Double(-W / 2 + 14, -H / 2 + 14, W - 28, H - 28, 22, 22));
        Icons.draw(g, Icon.GIFT, -48, -70, 96, Color.WHITE);
        centered(g, Theme.display(900, 24f), "Surprise!", 70, Color.WHITE);
        centered(g, Theme.ui(600, 13f), player.name(), 98, Theme.alpha(Color.WHITE, 0.8f));
    }

    /** The box before it opens: the camera comes closer and the light in the gap grows. */
    private void paintBox(Graphics2D g, double t) {
        Graphics2D gb = (Graphics2D) g.create();
        Shape frame = DamascusCard.plate(-W / 2, -H / 2, W, H, 22);
        gb.clip(frame);
        double shake = Math.sin(t * 46) * 1.6 * Anim.clamp01(t * 1.4);
        double k = W / BOX.getWidth() * (1.08 + 0.10 * Math.min(1, t) + turn * 1.2);
        AffineTransform at = AffineTransform.getTranslateInstance(shake, H * 0.02);
        at.scale(k, k);
        at.translate(-BOX.getWidth() / 2.0, -BOX.getHeight() * 0.47);
        gb.drawImage(BOX, at, null);
        double beat = 0.45 + 0.2 * Math.sin(t * 9) + 0.5 * turn;
        light(gb, FLAME, 0, 0, W * 0.55, H * 0.16, beat);
        g.setFont(Theme.display(900, 27f));
        centered(gb, g.getFont(), "Surprise!", (int) (-H / 2 + 62), Theme.GOLD);
        centered(gb, Theme.ui(700, 14f), player.name(), (int) (H / 2 - 34), Theme.CHALK);
        gb.dispose();
        g.setStroke(new BasicStroke(3f));
        g.setColor(DamascusCard.BRASS);
        g.draw(frame);
    }

    private void paintSparks(Graphics2D g, double t) {
        for (int i = 0; i < 26; i++) {
            double life = (t * (0.25 + (i % 5) * 0.05) + i * 0.137) % 1;
            double x = Math.sin(i * 2.4) * W * 0.5 + Math.sin(t * 1.3 + i) * 12;
            double y = H * 0.42 - life * H * 1.05;
            double r = 2 + i % 3;
            light(g, 0xFFD890, x, y, r, r, Math.sin(Math.PI * life) * shown);
        }
    }

    private static void light(Graphics2D g, int rgb, double cx, double cy, double rx, double ry, double alpha) {
        GlowAtlas.of(SOFT.computeIfAbsent(rgb, GlowAtlas::soft)).draw(g, cx - rx, cy - ry, rx * 2, ry * 2, Anim.clamp01(alpha));
    }

    private void paintFront(Graphics2D g) {
        Color accent = isGood(surprise) ? Theme.GOLD : Theme.DANGER;
        DamascusCard.paint(g, -W / 2, -H / 2, W, H, accent);
        DamascusCard.seal(g, 0, -112, 62, accent);
        Icons.draw(g, iconFor(surprise), -34, -146, 68, Theme.mix(accent, Color.WHITE, 0.2f));
        centered(g, Theme.ui(600, 13f), player.name() + "  \u00B7  " + surprise.percent() + "% chance", -18, Theme.CHALK_DIM);
        float size = 25f;
        g.setFont(Theme.display(900, size));
        while (Words.width(g.getFontMetrics(), surprise.title()) > W - 56 && size > 14f) {
            size -= 1f;
            g.setFont(Theme.display(900, size));
        }
        centered(g, g.getFont(), surprise.title(), 24, Theme.mix(accent, Color.WHITE, 0.35f));
        g.setFont(Theme.ui(500, 16f));
        wrapped(g, surprise.text(), 64, W - 76, Theme.CHALK);
        centered(g, Theme.ui(600, 12.5f), "Click or press Space to continue", (int) (H / 2 - 50), Theme.CHALK_DIM);
    }

    private static void centered(Graphics2D g, Font font, String text, int y, Color color) {
        g.setFont(font);
        centered(g, text, y, color);
    }

    private static void centered(Graphics2D g, String text, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        Words.draw(g, text, -Words.width(fm, text) / 2f, y);
    }

    private static void wrapped(Graphics2D g, String text, int y, double width, Color color) {
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        String line = "";
        for (String word : Words.say(text).split(" ")) {
            String test = line.isEmpty() ? word : line + " " + word;
            if (Words.width(fm, test) > width && !line.isEmpty()) {
                Words.draw(g, line, -Words.width(fm, line) / 2f, y);
                y += fm.getHeight() + 2;
                line = word;
            } else {
                line = test;
            }
        }
        if (!line.isEmpty()) {
            Words.draw(g, line, -Words.width(fm, line) / 2f, y);
        }
    }
}
