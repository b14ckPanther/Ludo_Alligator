package View;

import View.ui.Words;
import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.io.InputStream;

/**
 * "HOLD SPACE TO SKIP" over the intro, with a ring that fills while Space is held.
 *
 * <p>It asks to be drawn again only when it looks different. Every drawing of the hint also
 * draws the film behind it, so a hint that never rests makes the film slow.
 */
class SkipHint extends JComponent {
    /** How long Space must be held to skip. */
    static final long HOLD_NANOS = 700_000_000L;
    /** The hint is shown faintly for the first seconds, before any key is pressed. */
    static final long HINT_NANOS = 3_000_000_000L;
    /** Linux sends release + press pairs while a key repeats; a press this soon after a release is the same hold. */
    static final long REPEAT_GAP_NANOS = 90_000_000L;
    /** Closer than this can't be seen: the fade is over. */
    private static final double CLOSE = 0.004;
    private static final Color CHALK = new Color(0xF4EFE6);
    private static final Color TRACK = new Color(0xF4, 0xEF, 0xE6, 64);
    private static final Color PILL = new Color(6, 23, 27, 140);
    private static final String TEXT = "HOLD SPACE TO SKIP";
    private static final int DIAL = 22;
    private static final int RADIUS = 9;
    private static final int GAP = 10;
    private static final int LEFT = 10;
    private static final int RIGHT = 16;
    private static final int UP = 8;

    private long openedAt;
    private long holdStart = -1;
    private long releasedAt = -1;
    private double shown;
    private double opacity;

    SkipHint(long now) {
        openedAt = now;
        setFont(font());
        FontMetrics m = getFontMetrics(getFont());
        setSize(new Dimension(LEFT + DIAL + GAP + Words.width(m, TEXT) + RIGHT, UP + DIAL + UP));
    }

    private static Font font() {
        if (Words.rightToLeft()) {
            return View.ui.Theme.ui(700, 13f);
        }
        try (InputStream in = SkipHint.class.getResourceAsStream("/fonts/Unbounded-700.ttf")) {
            if (in != null) {
                return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(12f);
            }
        } catch (Exception ignored) {
            // the system font below
        }
        return new Font(Font.SANS_SERIF, Font.BOLD, 12);
    }

    /** The hint's first seconds count from the first frame of the film. */
    void restart(long now) {
        openedAt = now;
    }

    KeyListener keys() {
        return new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    press(System.nanoTime());
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE) {
                    release(System.nanoTime());
                }
            }
        };
    }

    void press(long now) {
        if (holdStart < 0) {
            holdStart = now;
        }
        releasedAt = -1; // auto-repeat, or a repeat pair on Linux: still the same hold
    }

    void release(long now) {
        if (holdStart >= 0) {
            releasedAt = now;
        }
    }

    /** Moves the ring and the fade on by one step. True once Space has been held long enough. */
    boolean tick(long now) {
        if (releasedAt >= 0 && now - releasedAt > REPEAT_GAP_NANOS) {
            holdStart = -1; // let go: start over next time
            releasedAt = -1;
        }
        double held = 0;
        if (holdStart >= 0) {
            long end = releasedAt >= 0 ? releasedAt : now; // after a release the time stops counting
            held = Math.min(1, (end - holdStart) / (double) HOLD_NANOS);
        }
        double ring = held > shown ? held : towards(shown, held, 0.2); // fills with the key, drains when let go
        double target = holdStart >= 0 ? 0.7 : now - openedAt < HINT_NANOS ? 0.4 : 0;
        double fade = towards(opacity, target, 0.15);
        if (ring != shown || fade != opacity) {
            shown = ring;
            opacity = fade;
            redraw();
        }
        return held >= 1 && releasedAt < 0;
    }

    /** With the whole film: drawn alone, the hint's place would already show the film's next frame. */
    private void redraw() {
        if (getParent() != null) {
            getParent().repaint();
        } else {
            repaint();
        }
    }

    /** A step of the way to the target, and the target itself once it is close. */
    private static double towards(double from, double target, double step) {
        double next = from + (target - from) * step;
        return Math.abs(target - next) < CLOSE ? target : next;
    }

    double opacity() {
        return opacity;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (opacity <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setComposite(AlphaComposite.SrcOver.derive((float) opacity));
        g.setColor(PILL);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());

        double x = LEFT + DIAL / 2.0 - RADIUS;
        double y = getHeight() / 2.0 - RADIUS;
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(TRACK);
        g.draw(new Ellipse2D.Double(x, y, 2 * RADIUS, 2 * RADIUS));
        g.setColor(CHALK);
        if (shown > 0) {
            g.draw(new Arc2D.Double(x, y, 2 * RADIUS, 2 * RADIUS, 90, -360 * shown, Arc2D.OPEN));
        }
        FontMetrics m = g.getFontMetrics();
        Words.draw(g, TEXT, LEFT + DIAL + GAP, (getHeight() - m.getHeight()) / 2 + m.getAscent());
        g.dispose();
    }
}
