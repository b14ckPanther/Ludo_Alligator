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
    private BufferedImage shown;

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

    /**
     * Stretches a picture of a film over this place. A picture that is seen only once would be stretched by the
     * processor; so it is copied to the card pixel by pixel, and the card stretches it. It looks the same.
     */
    void stretch(Graphics2D g, BufferedImage picture, int x, int y, int w, int h) {
        GraphicsConfiguration screen = g.getDeviceConfiguration();
        double sharp = screen.getDefaultTransform().getScaleX();
        int wide = (int) (picture.getWidth() / sharp);
        int high = (int) (picture.getHeight() / sharp);
        // only when every pixel of the picture gets exactly one pixel on the card
        if (screen.getDevice().getType() != GraphicsDevice.TYPE_RASTER_SCREEN || wide * sharp != picture.getWidth()
                || high * sharp != picture.getHeight()) {
            g.drawImage(picture, x, y, w, h, null);
            return;
        }
        int state = card == null ? VolatileImage.IMAGE_INCOMPATIBLE : card.validate(screen);
        if (state == VolatileImage.IMAGE_INCOMPATIBLE || card.getWidth() != wide || card.getHeight() != high) {
            letGo();
            card = screen.createCompatibleVolatileImage(wide, high, picture.getTransparency());
            card.validate(screen);
        }
        if (picture != shown || state != VolatileImage.IMAGE_OK) {
            Graphics2D copy = card.createGraphics();
            copy.scale(1 / sharp, 1 / sharp);
            copy.setComposite(AlphaComposite.Src);
            copy.drawImage(picture, 0, 0, null);
            copy.dispose();
            shown = picture;
        }
        g.drawImage(card.contentsLost() ? picture : card, x, y, w, h, null);
    }

    /** Gives the memory on the card back. */
    void letGo() {
        if (card != null) {
            card.flush();
            card = null;
        }
        shown = null;
    }
}
