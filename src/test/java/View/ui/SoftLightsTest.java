package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lights, discs and still pictures. */
class SoftLightsTest {
    private final BufferedImage screen = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);

    @Test
    void aLightFromTheAtlasLooksLikeTheLightItself() {
        BufferedImage light = GlowAtlas.soft(0xFFB04A);
        BufferedImage wanted = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = wanted.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setComposite(AlphaComposite.SrcOver.derive(0.5f));
        g.drawImage(light, new AffineTransform(80.0 / 96, 0, 0, 80.0 / 96, 20, 20), null);
        g.dispose();
        Graphics2D s = screen.createGraphics();
        GlowAtlas.of(light).drawExactly(s, 20, 20, 80, 80, 0.5);
        s.dispose();
        assertTrue(DrawnOnceTest.difference(wanted, screen) <= 6);
    }

    @Test
    void aLightLeavesTheGraphicsAsTheyWere() {
        Graphics2D g = screen.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.translate(4, 5);
        GlowAtlas.of(GlowAtlas.soft(0xFFFFFF)).drawExactly(g, 1.5, 2.5, 20, 20, 1);
        assertEquals(RenderingHints.VALUE_INTERPOLATION_BICUBIC, g.getRenderingHint(RenderingHints.KEY_INTERPOLATION));
        assertEquals(AffineTransform.getTranslateInstance(4, 5), g.getTransform());
        g.dispose();
    }

    @Test
    void discsAndBarsAreAtTheirPlace() {
        Graphics2D g = Theme.quality(screen.createGraphics());
        SoftShapes.disc(g, Color.RED, 1, 60, 30, 20, 10);
        SoftShapes.whiteBar(g, 20, 80, 60, 0, 0, 10);
        g.dispose();
        assertEquals(Color.RED.getRGB(), screen.getRGB(60, 30));
        assertEquals(Color.BLACK.getRGB(), screen.getRGB(60, 45));
        assertEquals(Color.WHITE.getRGB(), screen.getRGB(50, 85));
        assertEquals(Color.BLACK.getRGB(), screen.getRGB(50, 95));
    }

    @Test
    void aStillPictureIsDrawnAgainOnlyWhenSomethingChanged() {
        StillFrame still = new StillFrame();
        AtomicInteger drawn = new AtomicInteger();
        Graphics2D g = screen.createGraphics();
        for (String now : new String[]{"Red", "Red", "Blue", "Blue", "Blue"}) {
            still.paint(g, 50, 50, now, p -> drawn.incrementAndGet());
        }
        g.dispose();
        assertEquals(2, drawn.get());
    }
}
