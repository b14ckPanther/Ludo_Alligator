package View;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.image.VolatileImage;

/**
 * Shows a film that is drawn at its own size, made bigger to fill the whole screen.
 *
 * <p>JavaFX hands every frame over to Swing as a picture. At the size of the screen that picture
 * is too big to make and copy in time on a slower computer, so the film stays {@link #WIDTH} x
 * {@link #HEIGHT}, as it was made, and only the last step to the window makes it bigger.
 */
class FilmScreen extends JComponent {
    static final int WIDTH = 1280;
    static final int HEIGHT = 720;
    private static final int HINT_RIGHT = 36;
    private static final int HINT_BOTTOM = 32;

    private final JComponent film;
    private final SkipHint hint;
    private VolatileImage onCard;

    /** The film must call {@link #repaint()} of this component, not its own, when it has a new frame. */
    FilmScreen(JComponent film, SkipHint hint) {
        this.film = film;
        this.hint = hint;
        setOpaque(true);
        setBackground(Color.BLACK); // until the first frame
        add(hint);
        add(film);
    }

    @Override
    public void doLayout() {
        film.setBounds(0, 0, WIDTH, HEIGHT);
        hint.setLocation(getWidth() - HINT_RIGHT - hint.getWidth(), getHeight() - HINT_BOTTOM - hint.getHeight());
    }

    /** Fills the window with the film, cutting the sides (or top and bottom) instead of stretching it. */
    static AffineTransform cover(int width, int height) {
        double scale = Math.max(width / (double) WIDTH, height / (double) HEIGHT);
        AffineTransform t = AffineTransform.getTranslateInstance((width - WIDTH * scale) / 2,
                (height - HEIGHT * scale) / 2);
        t.scale(scale, scale);
        return t;
    }

    /**
     * Every frame is a new picture, and the processor would stretch it. So it is copied to the graphics card
     * as it is, and the card stretches it. It looks the same.
     */
    private void paintFilm(Graphics2D big) {
        GraphicsConfiguration screen = big.getDeviceConfiguration();
        if (screen.getDevice().getType() != GraphicsDevice.TYPE_RASTER_SCREEN) {
            film.paint(big);
            return;
        }
        if (onCard == null || onCard.validate(screen) == VolatileImage.IMAGE_INCOMPATIBLE) {
            onCard = screen.createCompatibleVolatileImage(WIDTH, HEIGHT, Transparency.OPAQUE);
            onCard.validate(screen);
        }
        Graphics2D copy = onCard.createGraphics();
        film.paint(copy);
        copy.dispose();
        if (onCard.contentsLost()) {
            film.paint(big);
        } else {
            big.drawImage(onCard, 0, 0, null);
        }
    }

    @Override
    public void removeNotify() {
        super.removeNotify();
        if (onCard != null) {
            onCard.flush();
            onCard = null;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    @Override
    protected void paintChildren(Graphics g) {
        Graphics2D big = (Graphics2D) g.create();
        big.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        big.transform(cover(getWidth(), getHeight()));
        paintFilm(big);
        big.dispose();
        Graphics small = g.create(hint.getX(), hint.getY(), hint.getWidth(), hint.getHeight());
        hint.paint(small);
        small.dispose();
    }
}
