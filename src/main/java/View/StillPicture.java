package View;

import View.ui.Anim;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import java.awt.AlphaComposite;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;

/**
 * A picture of the game that lies over it while the window changes its size. It only gets smaller or bigger with the
 * window, so nobody sees how everything under it finds its new place. Then it fades away.
 */
final class StillPicture extends JComponent {
    private static final int FADE_MILLIS = 260;

    private final JLayeredPane over;
    private final Container game;
    private BufferedImage picture;
    private Anim.Tween fading;
    private float alpha;

    StillPicture(JLayeredPane over, Container game) {
        this.over = over;
        this.game = game;
        setVisible(false);
        over.add(this, JLayeredPane.DRAG_LAYER);
    }

    /** Takes the picture and covers the game with it. */
    void cover() {
        stop();
        int w = game.getWidth();
        int h = game.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        double scale = getGraphicsConfiguration() == null ? 1 : getGraphicsConfiguration().getDefaultTransform().getScaleX();
        picture = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.scale(scale, scale);
        game.paint(g);
        g.dispose();
        alpha = 1;
        // as big as the screen from the beginning, so the edge of a growing window is never empty
        setSize(Toolkit.getDefaultToolkit().getScreenSize());
        setOpaque(true);
        setVisible(true);
    }

    /** Fades away; {@code done} runs when the game is seen again. */
    void uncover(Runnable done) {
        if (picture == null) {
            done.run();
            return;
        }
        setOpaque(false);
        fading = Anim.run(FADE_MILLIS, Anim.Ease.LINEAR, t -> {
            alpha = (float) (1 - t);
            repaint();
        }, () -> {
            stop();
            done.run();
        });
    }

    void stop() {
        if (fading != null) {
            fading.cancel();
            fading = null;
        }
        picture = null;
        setVisible(false);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (picture == null) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, 0, 0, over.getWidth(), over.getHeight(), null);
        g.dispose();
    }
}
