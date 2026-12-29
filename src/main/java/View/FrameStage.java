package View;

import View.ui.Anim;
import View.ui.Backdrop;
import View.ui.Theme;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.swing.JPanel;

/** The content of the window: paints the background, then the screen, and the way through the gate between two screens. */
final class FrameStage extends JPanel {
    private static final BufferedImage GATE_LIGHT = light();
    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "next-screen");
        t.setDaemon(true);
        return t;
    });
    private static final int OUT_MILLIS = 260;
    private static final int IN_MILLIS = 340;
    final Backdrop backdrop = new Backdrop(this::repaint);
    /** The old screen, on the graphics card; null when nothing is on the way. */
    private VolatileImage picture;
    /** True in the first half of the way, when only the old screen is seen. */
    private boolean leaving;
    /** True when the camera goes through the gate, false when only the content of the room changes. */
    private boolean gate;
    private double way;
    private Runnable arrive;
    private Anim.Tween tween;
    /** The new screen, drawn ahead on its own thread. */
    private Future<?> drawn;

    FrameStage() {
        super(new BorderLayout());
        setOpaque(true);
        setBackground(Theme.INK);
    }

    /** A picture of the screen as it is now. */
    VolatileImage pictureOf(Screen screen) {
        VolatileImage image = createVolatileImage(screen.getWidth(), screen.getHeight());
        if (image != null) {
            Graphics2D g = image.createGraphics();
            g.setColor(Theme.INK);
            g.fillRect(0, 0, screen.getWidth(), screen.getHeight());
            screen.paint(g);
            g.dispose();
        }
        return image;
    }

    /** Goes from the old screen to the next one; {@code open} runs when the next one can be seen. */
    void walk(VolatileImage old, boolean throughGate, Screen next, Runnable open) {
        picture = old;
        gate = throughGate;
        leaving = true;
        way = 0;
        validate();
        drawn = PAINTER.submit(() -> drawAhead(next));
        arrive = () -> {
            arrive = null;
            waitUntilDrawn();
            leaving = false;
            way = 0;
            open.run();
        };
        if (gate) {
            tween = Anim.run(OUT_MILLIS, Anim.Ease.LINEAR, this::move, this::inTheLight);
        } else {
            inTheLight();
        }
    }

    /** The light stays, and still moves, until the new screen is drawn. */
    private void inTheLight() {
        if (drawn.isDone()) {
            arrive.run();
            fadeIn();
            return;
        }
        tween = Anim.delay(12, () -> {
            repaint();
            inTheLight();
        });
    }

    /**
     * Lets the next screen make its big pictures on this thread. What is
     * drawn goes to one single pixel, but it is a pixel of the graphics
     * card: a picture that was drawn a few times is kept there.
     */
    private void drawAhead(Screen screen) {
        GraphicsConfiguration window = getGraphicsConfiguration();
        VolatileImage pixel = window.createCompatibleVolatileImage(1, 1);
        for (int i = 0; i < 3; i++) {
            Graphics2D g = pixel.createGraphics();
            g.setTransform(window.getDefaultTransform());
            screen.ahead(g);
            paintLight(g, 800, 500, 1);
            g.dispose();
        }
        pixel.flush();
    }

    /** Before the first walk the light is put on the graphics card. */
    void warmLight() {
        if (getGraphicsConfiguration() != null && !GraphicsEnvironment.isHeadless()) {
            PAINTER.submit(() -> drawAhead(new Screen() { }));
        }
    }

    private void waitUntilDrawn() {
        try {
            drawn.get();
        } catch (ExecutionException e) {
            // then the window draws it as it always did
            System.err.println("Drawing ahead: " + e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void fadeIn() {
        tween = Anim.run(IN_MILLIS, Anim.Ease.OUT_CUBIC, this::move, this::end);
    }

    private void move(double t) {
        way = t;
        repaint();
    }

    private void end() {
        if (picture != null) {
            picture.flush();
            picture = null;
        }
        leaving = false;
        tween = null;
        repaint();
    }

    /** Ends the walk at once, because another screen is asked for. */
    void arriveNow() {
        if (tween == null) {
            return;
        }
        tween.cancel();
        if (arrive != null) {
            arrive.run();
        }
        end();
    }

    /** While something is on the way every repaint of a screen starts here, so it can't show too early. */
    @Override
    protected boolean isPaintingOrigin() {
        return picture != null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Component screen = getComponentCount() > 0 ? getComponent(0) : null;
        if (leaving || screen instanceof Screen s && s.coversBackdrop()) {
            return; // hidden anyway
        }
        Graphics2D g2 = (Graphics2D) g.create();
        backdrop.paint(g2, getWidth(), getHeight());
        g2.dispose();
    }

    @Override
    protected void paintChildren(Graphics g0) {
        if (picture == null) {
            super.paintChildren(g0);
            return;
        }
        int w = getWidth();
        int h = getHeight();
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (leaving) {
            // the camera walks forward, into the light of the gate
            double k = gate ? 1 + 0.55 * way * way : 1;
            int pw = (int) (picture.getWidth() * k);
            int ph = (int) (picture.getHeight() * k);
            g.drawImage(picture, (w - pw) / 2, (h - ph) / 2, pw, ph, null);
            if (gate) {
                paintLight(g, w, h, Math.min(1, way * way * 1.02));
            }
        } else {
            super.paintChildren(g0);
            if (gate) {
                paintLight(g, w, h, 1 - way);
            } else {
                g.setComposite(AlphaComposite.SrcOver.derive((float) (1 - way)));
                g.drawImage(picture, 0, 0, null);
            }
        }
        g.dispose();
    }

    /** The light of the gate over the whole window: warm in the middle, night at the sides. */
    private static void paintLight(Graphics2D g, int w, int h, double alpha) {
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(alpha)));
        g.drawImage(GATE_LIGHT, 0, 0, w, h, null);
    }

    /** Small, because a soft light looks the same when it is made bigger. */
    private static BufferedImage light() {
        BufferedImage image = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new RadialGradientPaint(160, 104, 210, new float[]{0f, 0.22f, 0.6f, 1f},
                new Color[]{new Color(0xFFDFA0), new Color(0xD98F38), new Color(0x4A2610), new Color(0x120A05)}));
        g.fillRect(0, 0, 320, 200);
        g.dispose();
        return image;
    }
}
