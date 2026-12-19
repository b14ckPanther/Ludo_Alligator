package View.ui;

import javax.swing.JPanel;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Wraps one component and lets it come in: it fades in while it slides the
 * last few pixels into place. It can also run a band of light over the
 * component from time to time (used on the Start button).
 */
public final class Reveal extends JPanel {
    private double t = 1;
    private double sheen = -1;
    private final int dx;
    private final int dy;

    /** dx, dy: where the component starts, in pixels away from its place. */
    public Reveal(Component content, int dx, int dy) {
        super(new BorderLayout());
        this.dx = dx;
        this.dy = dy;
        setOpaque(false);
        add(content, BorderLayout.CENTER);
    }

    /** Hides the content, waits and then lets it come in. */
    public void play(int delayMillis) {
        if (Anim.reducedMotion()) {
            return;
        }
        t = 0;
        repaint();
        Anim.delay(delayMillis, () -> Anim.run(520, Anim.Ease.OUT_EXPO, v -> {
            t = v;
            repaint();
        }));
    }

    /** One band of light from left to right. */
    public void shine() {
        if (Anim.reducedMotion() || t < 1) {
            return;
        }
        Anim.run(900, Anim.Ease.IN_OUT_CUBIC, v -> {
            sheen = v;
            repaint();
        }, () -> {
            sheen = -1;
            repaint();
        });
    }

    @Override
    public void paint(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        if (t < 1) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(t)));
            g.translate(dx * (1 - t), dy * (1 - t));
        }
        super.paint(g);
        if (sheen >= 0) {
            int w = getWidth();
            int h = getHeight();
            g.clip(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, h, h));
            double x = -h * 1.5 + sheen * (w + h * 3);
            Path2D band = new Path2D.Double();
            band.moveTo(x, h);
            band.lineTo(x + h * 0.7, 0);
            band.lineTo(x + h * 1.3, 0);
            band.lineTo(x + h * 0.6, h);
            band.closePath();
            g.setColor(Theme.alpha(java.awt.Color.WHITE, (float) (0.55 * Math.sin(sheen * Math.PI))));
            g.fill(band);
        }
        g.dispose();
    }
}
