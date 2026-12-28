package View.ui;

import Model.Power;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** The pictures of the powers: the small guardian of glass that comes onto the board, and its round sign. */
public final class PowerArt {
    private static final Map<Power, BufferedImage> SIGNS = new EnumMap<>(Power.class);

    private PowerArt() { }

    /** The guardian without a background. It is read again for every game, so a normal game keeps no memory for it. */
    public static BufferedImage guardian(Power power) {
        return read(name(power) + ".png");
    }

    private static String name(Power power) {
        return power.color().name().toLowerCase(Locale.ROOT);
    }

    private static BufferedImage read(String file) {
        try {
            return ImageIO.read(PowerArt.class.getResource("/damascus/powers/" + file));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture " + file, e);
        }
    }

    /** The head of the guardian in a ring of brass. */
    public static void sign(Graphics2D g0, Power power, double x, double y, double r) {
        BufferedImage head = SIGNS.computeIfAbsent(power, p -> read("sign-" + name(p) + ".jpg"));
        Graphics2D g = Theme.quality(g0);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        Ellipse2D ring = new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r);
        Graphics2D inside = (Graphics2D) g.create();
        inside.clip(ring);
        double k = 2 * r / head.getWidth();
        inside.drawImage(head, new AffineTransform(k, 0, 0, k, x - r, y - r), null);
        inside.dispose();
        g.setColor(Theme.mix(DamascusCard.BRASS, Color.WHITE, 0.2f));
        g.setStroke(new BasicStroke((float) Math.max(1.8, r * 0.09)));
        g.draw(ring);
        double out = r + 3;
        g.setColor(Theme.alpha(Theme.player(power.color()), 0.9f));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Ellipse2D.Double(x - out, y - out, 2 * out, 2 * out));
        g.dispose();
    }
}
