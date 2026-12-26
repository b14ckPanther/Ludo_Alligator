package View.game;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Image;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;

/** A picture that changes often, kept in the memory of the graphics card too: from there it is stretched fast. */
final class CardPicture {
    private VolatileImage card;

    /** The same picture for drawing on this screen. {@code changed} says that it was painted since the last time. */
    Image of(BufferedImage picture, GraphicsConfiguration screen, boolean changed) {
        if (screen.getDevice().getType() != GraphicsDevice.TYPE_RASTER_SCREEN) {
            return picture; // it is drawn into a picture, not on a screen
        }
        // asked only once: the card says one time that it lost the picture, and then it is empty
        int state = card == null ? VolatileImage.IMAGE_INCOMPATIBLE : card.validate(screen);
        boolean fresh = state == VolatileImage.IMAGE_INCOMPATIBLE || card.getWidth() != picture.getWidth()
                || card.getHeight() != picture.getHeight();
        if (fresh) {
            card = screen.createCompatibleVolatileImage(picture.getWidth(), picture.getHeight(),
                    Transparency.TRANSLUCENT);
            card.validate(screen);
        }
        if (fresh || changed || state != VolatileImage.IMAGE_OK) {
            Graphics2D g = card.createGraphics();
            g.setComposite(AlphaComposite.Src);
            g.drawImage(picture, 0, 0, null);
            g.dispose();
        }
        return card.contentsLost() ? picture : card;
    }
}
