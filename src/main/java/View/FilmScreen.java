package View;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;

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
        film.paint(big);
        big.dispose();
        Graphics small = g.create(hint.getX(), hint.getY(), hint.getWidth(), hint.getHeight());
        hint.paint(small);
        small.dispose();
    }
}
