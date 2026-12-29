package View.game;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.VolatileImage;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The pieces that stand still, kept side by side in one picture on the graphics card. A piece is drawn there once and
 * is then copied, pixel for pixel, until it moves. Most pieces stand most of the time, and stretching each of them
 * and its shadow again in every frame was half of the work of the board.
 */
final class StandingPieces {
    /** Places in the picture: all the pieces of a game. */
    private static final int ROW = 4;
    private static final int PLACES = ROW * ROW;

    /** One piece as it stands now. */
    private static final class Place {
        private final int number;
        private Object look;
        private AffineTransform screen;
        /** Where it is on the screen, in pixels; null while it is not in the picture. */
        private Rectangle kept;

        private Place(int number) {
            this.number = number;
        }
    }

    private final Map<Object, Place> places = new HashMap<>();
    private VolatileImage picture;
    /** Pixels of the screen for one point, and the sides of one place in points. */
    private int sharp;
    private int side;

    /**
     * Draws a piece with {@code painter}, or copies it if it is the same as in the frame before.
     *
     * @param piece whose place in the picture this is
     * @param look  everything that changes how the piece looks or where it stands
     * @param area  where the painter draws, in the coordinates of {@code g}
     */
    void paint(Graphics2D g, Object piece, Object look, Rectangle2D area, Consumer<Graphics2D> painter) {
        AffineTransform screen = g.getTransform();
        Place place = places.get(piece);
        if (place == null && places.size() < PLACES) {
            place = new Place(places.size());
            places.put(piece, place);
        }
        if (place == null || !isPlain(g, screen)) {
            painter.accept(g);
            return;
        }
        if (!look.equals(place.look) || !screen.equals(place.screen)) {
            // it moves: keep it when the next frame finds it at the same place
            place.look = look;
            place.screen = screen;
            place.kept = null;
            painter.accept(g);
            return;
        }
        if (!isReady(g.getDeviceConfiguration(), area) || place.kept == null && !keep(place, g, area, painter)) {
            painter.accept(g);
            return;
        }
        copy(g, place);
        if (picture.contentsLost()) {
            forget();
            painter.accept(g);
        }
    }

    /** Only on the screen, with whole pixels for a point. */
    private boolean isPlain(Graphics2D g, AffineTransform screen) {
        GraphicsConfiguration config = g.getDeviceConfiguration();
        double scale = config.getDefaultTransform().getScaleX();
        return config.getDevice().getType() == GraphicsDevice.TYPE_RASTER_SCREEN && scale == Math.rint(scale)
                && g.getComposite() instanceof AlphaComposite all && all.getAlpha() == 1
                && screen.getShearX() == 0 && screen.getShearY() == 0;
    }

    /** Makes the picture when it is not there, is too small, or was lost by the card. */
    private boolean isReady(GraphicsConfiguration config, Rectangle2D area) {
        int scale = (int) config.getDefaultTransform().getScaleX();
        int needed = (int) Math.ceil(Math.max(area.getWidth(), area.getHeight())) + 4;
        if (picture == null || scale != sharp || needed > side || picture.validate(config) != VolatileImage.IMAGE_OK) {
            forget();
            sharp = scale;
            side = Math.max(side, needed + needed / 8);
            picture = config.createCompatibleVolatileImage(side * ROW, side * ROW, Transparency.TRANSLUCENT);
            return picture.validate(config) != VolatileImage.IMAGE_INCOMPATIBLE && picture.getCapabilities(config).isAccelerated();
        }
        return true;
    }

    private boolean keep(Place place, Graphics2D g, Rectangle2D area, Consumer<Graphics2D> painter) {
        Rectangle on = g.getTransform().createTransformedShape(area).getBounds();
        on.grow(1, 1);
        if (on.width > side * sharp || on.height > side * sharp) {
            return false;
        }
        Graphics2D p = picture.createGraphics();
        p.clipRect(x(place), y(place), side, side);
        // whole pixels: without smooth edges the card clears them itself
        p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        p.setComposite(AlphaComposite.Src);
        p.setColor(new Color(0, 0, 0, 0));
        p.fillRect(x(place), y(place), side, side);
        p.setComposite(AlphaComposite.SrcOver);
        p.setRenderingHints(g.getRenderingHints());
        p.setTransform(AffineTransform.getTranslateInstance(x(place) * sharp - on.x, y(place) * sharp - on.y));
        p.transform(g.getTransform());
        painter.accept(p);
        p.dispose();
        place.kept = on;
        return true;
    }

    private void copy(Graphics2D g, Place place) {
        Graphics2D c = (Graphics2D) g.create();
        c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        c.setTransform(new AffineTransform(sharp, 0, 0, sharp, place.kept.x, place.kept.y));
        c.drawImage(picture, 0, 0, side, side, x(place), y(place), x(place) + side, y(place) + side, null);
        c.dispose();
    }

    private int x(Place place) {
        return place.number % ROW * side;
    }

    private int y(Place place) {
        return place.number / ROW * side;
    }

    /** Lets go of the picture; it is made again when it is needed. */
    void forget() {
        if (picture != null) {
            picture.flush();
            picture = null;
        }
        places.values().forEach(place -> place.kept = null);
    }
}
