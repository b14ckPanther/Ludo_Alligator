package View.game;

import View.ui.DamascusCard;
import View.ui.Theme;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/** The pictures of The Hunt. They are read when a hunt opens and are not kept after it. */
public final class HuntArt {
    private HuntArt() {
    }

    /** The painted alligator of the setup screen, from above, its nose to the right. */
    public static BufferedImage alligator() {
        return DamascusArt.read("hunt/alligator.png");
    }

    /** Its head in a red ring, like the faces of the players. */
    static void medallion(Graphics2D g0, double cx, double cy, double r) {
        Graphics2D g = Theme.quality(g0);
        Ellipse2D ring = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        g.setPaint(new GradientPaint(0, (float) (cy - r), new Color(0x8E1D16), 0, (float) (cy + r), new Color(0x2A0A07)));
        g.fill(ring);
        BufferedImage all = alligator();
        int size = (int) (all.getWidth() * 0.21);
        BufferedImage head = all.getSubimage(all.getWidth() - size, 0, size, all.getHeight());
        double k = r * 2.1 / size;
        Graphics2D gi = (Graphics2D) g.create();
        gi.clip(ring);
        gi.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        gi.translate(cx, cy);
        gi.rotate(-Math.PI / 2);
        gi.drawImage(head, new AffineTransform(k, 0, 0, k, -r * 1.2, -head.getHeight() * k / 2), null);
        gi.dispose();
        g.setStroke(new BasicStroke((float) Math.max(1.4, r * 0.08)));
        g.setColor(DamascusCard.BRASS);
        g.draw(ring);
        g.dispose();
    }

    /** The ending that only a perfect hunt shows. */
    static BufferedImage secretEnding() {
        return DamascusArt.read("hunt/ending.jpg");
    }
}
