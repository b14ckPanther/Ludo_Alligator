package View.game;

import View.ui.Theme;

import javax.swing.JWindow;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.Transparency;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.VolatileImage;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * A see-through window over the desktop for what comes out of the game. Only what the painter draws can be seen.
 * It paints itself, because Swing wipes a see-through window before every picture, and then everything would flash.
 */
final class OverDesktop extends JWindow {
    private final transient Consumer<Graphics2D> painter;
    /** The next picture is finished here first, so the desktop is never seen through it. */
    private transient VolatileImage next;

    OverDesktop(Window game, Rectangle place, Consumer<Graphics2D> painter, Runnable onClick) {
        super(game);
        this.painter = painter;
        setFocusableWindowState(false); // the keys stay with the game
        setAlwaysOnTop(true);
        setBackground(new Color(0, true));
        setBounds(place);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                onClick.run();
            }
        });
    }

    /** Not on Linux: it says yes there, but without a compositor the window is black. */
    static boolean isPossible(Window window) {
        return !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux") && window.getGraphicsConfiguration().getDevice()
                .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
    }

    @Override
    public void paint(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.Src); // the old picture goes and the new one comes in one step
        int tries = 0;
        do {
            if (next == null || next.getWidth() != getWidth() || next.getHeight() != getHeight()
                    || next.validate(getGraphicsConfiguration()) == VolatileImage.IMAGE_INCOMPATIBLE) {
                next = getGraphicsConfiguration().createCompatibleVolatileImage(getWidth(), getHeight(),
                        Transparency.TRANSLUCENT);
                next.validate(getGraphicsConfiguration());
            }
            paintNext();
            g.drawImage(next, 0, 0, null);
        } while (next.contentsLost() && ++tries < 3);
        g.dispose();
    }

    private void paintNext() {
        Graphics2D g = next.createGraphics();
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setComposite(AlphaComposite.SrcOver);
        painter.accept(Theme.quality(g));
        g.dispose();
    }

    @Override
    public void dispose() {
        super.dispose();
        if (next != null) {
            next.flush();
            next = null;
        }
    }
}
