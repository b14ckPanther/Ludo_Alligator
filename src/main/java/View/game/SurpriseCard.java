package View.game;

import Model.Player;
import Model.Surprise;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The surprise card over the board (P-SUR-1). It shows the gift side, turns
 * over to show what happened, and waits for a click (or Space/Enter) before
 * the game goes on, so the player can read it.
 *
 * Like the question card, the screen opens it when the game reports a
 * surprise (Observer).
 */
final class SurpriseCard extends JComponent {
    private static final double W = 380;
    private static final double H = 400;

    private Player player;
    private Surprise surprise;
    private double turn;
    private float shown;
    private boolean readable;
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

    /** Shows the card for this surprise. {@code after} runs when the player closes it. */
    void open(Player player, Surprise surprise, Runnable after) {
        this.player = player;
        this.surprise = surprise;
        this.after = after;
        turn = 0;
        readable = false;
        setVisible(true);
        Sfx.get().play(Sfx.Sound.SURPRISE);
        Anim.run(220, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) t;
            repaint();
        }, () -> Anim.delay(450, () -> Anim.run(480, Anim.Ease.IN_OUT_CUBIC, t -> {
            turn = t;
            repaint();
        }, () -> readable = true)));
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
        g.setColor(new Color(3, 12, 14, (int) (150 * shown)));
        g.fillRect(0, 0, getWidth(), getHeight());

        g.translate(getWidth() / 2.0, getHeight() / 2.0);
        // the card turns round its middle: it gets thin, then shows the other side
        g.scale(Math.max(0.02, Math.abs(Math.cos(turn * Math.PI))) * (0.9 + 0.1 * shown), 0.9 + 0.1 * shown);
        RoundRectangle2D shape = new RoundRectangle2D.Double(-W / 2, -H / 2, W, H, 32, 32);
        g.setColor(new Color(0, 0, 0, 110));
        g.fill(new RoundRectangle2D.Double(-W / 2 + 4, -H / 2 + 12, W, H, 32, 32));
        if (turn < 0.5) {
            paintBack(g, shape);
        } else {
            paintFront(g, shape);
        }
        g.dispose();
    }

    private void paintBack(Graphics2D g, RoundRectangle2D shape) {
        Color violet = BoardView.SURPRISE_FILL;
        g.setPaint(new GradientPaint((float) (-W / 2), (float) (-H / 2), Theme.mix(violet, Color.WHITE, 0.15f),
                (float) (W / 2), (float) (H / 2), Theme.mix(violet, Color.BLACK, 0.35f)));
        g.fill(shape);
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.setStroke(new BasicStroke(2f));
        g.draw(new RoundRectangle2D.Double(-W / 2 + 14, -H / 2 + 14, W - 28, H - 28, 22, 22));
        Icons.draw(g, Icon.GIFT, -48, -70, 96, Color.WHITE);
        g.setFont(Theme.display(900, 24f));
        centered(g, "Surprise!", 70, Color.WHITE);
        g.setFont(Theme.ui(600, 13f));
        centered(g, player.name(), 98, Theme.alpha(Color.WHITE, 0.8f));
    }

    private void paintFront(Graphics2D g, RoundRectangle2D shape) {
        Color accent = isGood(surprise) ? Theme.GOLD : Theme.DANGER;
        g.setPaint(new GradientPaint(0, (float) (-H / 2), new Color(0x183A42), 0, (float) (H / 2), Theme.INK));
        g.fill(shape);
        g.setColor(Theme.alpha(accent, 0.8f));
        g.setStroke(new BasicStroke(2f));
        g.draw(shape);
        g.setColor(Theme.alpha(accent, 0.16f));
        g.fill(new Ellipse2D.Double(-66, -150, 132, 132));
        Icons.draw(g, iconFor(surprise), -36, -120, 72, accent);
        g.setFont(Theme.ui(600, 13f));
        centered(g, player.name() + "  ·  " + surprise.percent() + "% chance", -2, Theme.CHALK_FAINT);
        float size = 22f;
        g.setFont(Theme.display(900, size));
        while (g.getFontMetrics().stringWidth(surprise.title()) > W - 48 && size > 14f) {
            size -= 1f;
            g.setFont(Theme.display(900, size));
        }
        centered(g, surprise.title(), 34, Theme.CHALK);
        g.setFont(Theme.ui(500, 15f));
        wrapped(g, surprise.text(), 70, W - 60, Theme.CHALK_DIM);
        g.setFont(Theme.ui(600, 12.5f));
        centered(g, "Click or press Space to continue", (int) (H / 2 - 26), Theme.CHALK_FAINT);
    }

    private static void centered(Graphics2D g, String text, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, -fm.stringWidth(text) / 2f, y);
    }

    private static void wrapped(Graphics2D g, String text, int y, double width, Color color) {
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        String line = "";
        for (String word : text.split(" ")) {
            String test = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(test) > width && !line.isEmpty()) {
                g.drawString(line, -fm.stringWidth(line) / 2f, y);
                y += fm.getHeight() + 2;
                line = word;
            } else {
                line = test;
            }
        }
        if (!line.isEmpty()) {
            g.drawString(line, -fm.stringWidth(line) / 2f, y);
        }
    }
}
