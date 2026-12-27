package View.screens;

import Model.PlayerColor;
import View.ui.GlowAtlas;
import View.ui.Kept;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The man of a color on his seat of the Setup screen, in front of the gate.
 * He breathes, smoke drifts round his legs and a lantern flickers behind him.
 */
final class SetupMan {
    /** The part of the gate picture behind each seat: left, top, width (0 to 1). Every seat sees another part. */
    private static final double[][] VIEWS = {{0.37, 0.16, 0.26}, {0.52, 0.18, 0.26}, {0.62, 0.18, 0.26}, {0.74, 0.16, 0.26}};
    private static final Map<Integer, BufferedImage> SOFT = new ConcurrentHashMap<>();
    private static final int FLAME = 0xFFA040;
    private static final int SMOKE = 0xD8924A;
    private static final int SPARK = 0xFFD9A0;

    /** The man in the size of the card, with his legs fading out. Made again when the size or the color changes. */
    private BufferedImage man;
    private String madeFor = "";

    /** What stands still: the wall and the light in the color of the player. */
    static void paintPlace(Graphics2D g, int seat, Color c, int w, int stage) {
        BufferedImage gate = DamascusGate.read("gate.jpg");
        double[] v = VIEWS[seat % VIEWS.length];
        double k = Math.max(w / (v[2] * gate.getWidth()), stage / (0.62 * gate.getHeight()));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        AffineTransform t = AffineTransform.getTranslateInstance(-v[0] * gate.getWidth() * k, -v[1] * gate.getHeight() * k);
        t.scale(k, k);
        g.drawImage(gate, t, null);
        g.setColor(new Color(12, 6, 3, 120));
        g.fillRect(0, 0, w, stage + 60);
        light(g, c.getRGB() & 0xFFFFFF, w / 2.0, stage * 0.5, w * 0.72, stage * 0.72, 0.62);
        // down to the fields it gets dark
        g.setPaint(new GradientPaint(0, stage * 0.62f, new Color(18, 9, 5, 0), 0, stage, new Color(18, 9, 5, 245)));
        g.fillRect(0, (int) (stage * 0.62), w, stage + 200); // to the end of the card, also of a low one
    }

    /**
     * What moves.
     *
     * @param time    seconds, or less than 0 when nothing may move
     * @param here    0 = still in the dark, 1 = he stands in his place
     * @param forward 0 to 1: a short step forward after a change
     */
    void paint(Graphics2D g, PlayerColor color, int seat, int w, int stage, double time, double here, double forward) {
        double t = Math.max(0, time) + seat * 1.3;
        double beat = 0.6 + 0.2 * Math.sin(t * 2.3) + 0.12 * Math.sin(t * 7.9) + 0.08 * Math.sin(t * 15.1);
        light(g, FLAME, w * 0.5, stage * 0.30, w * 0.5, w * 0.5, 0.34 * beat);
        smoke(g, w, stage, t, 0);

        prepare(color, stage, GlowAtlas.scale(g));
        double high = stage * HIGH;
        double k = high / man.getHeight();
        double breath = 1 + 0.006 * Math.sin(t * 1.6);
        double size = (0.9 + 0.1 * here) * (1 + 0.07 * forward);
        Graphics2D gm = (Graphics2D) g.create();
        SetupScreen.fade(gm, here * 1.4);
        gm.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        AffineTransform at = AffineTransform.getTranslateInstance(w / 2.0 + Math.sin(t * 0.7) * 0.8, TOP + high);
        at.scale(k * size, k * size * breath);
        at.translate(-man.getWidth() / 2.0, -man.getHeight());
        gm.drawImage(man, at, null);
        gm.dispose();

        smoke(g, w, stage, t, 1);
        for (int i = 0; i < 7; i++) {
            double life = (t * 0.11 + i * 0.143) % 1;
            double x = w * (0.12 + 0.76 * ((i * 0.37 + seat * 0.21) % 1)) + Math.sin(t * 0.8 + i * 2) * 6;
            light(g, SPARK, x, stage * (1 - 0.85 * life), 2.2 + i % 3, 2.2 + i % 3, Math.sin(life * Math.PI) * 0.8);
        }
    }

    /** Room over his head, and how tall he is: his legs go behind the fields. */
    private static final int TOP = 34;
    private static final double HIGH = 1.22;

    private void prepare(PlayerColor color, int stage, double scale) {
        // whole numbers: while the card grows into its place the man is stretched, not made again
        double pixels = Math.ceil(scale - 0.01);
        String key = color + "/" + stage + "/" + pixels;
        if (key.equals(madeFor)) {
            return;
        }
        madeFor = key;
        man = Kept.get("seat/" + key, () -> make(color, stage, pixels));
    }

    private static BufferedImage make(PlayerColor color, int stage, double pixels) {
        BufferedImage raw = DamascusGate.read(color.name().toLowerCase(Locale.ROOT) + ".png");
        int h = Math.max(1, (int) Math.round(stage * HIGH * pixels));
        int w = Math.max(1, raw.getWidth() * h / raw.getHeight());
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(raw, 0, 0, w, h, null);
        // a little more light on him than in the gate
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_ATOP, 0.10f));
        g.setColor(new Color(0xFFC890));
        g.fillRect(0, 0, w, h);
        // the legs fade before the fields begin
        double end = (stage - TOP) / (stage * HIGH);
        g.setComposite(AlphaComposite.DstIn);
        g.setPaint(new GradientPaint(0, (float) (h * (end - 0.22)), Color.BLACK, 0, (float) (h * end), new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return img;
    }

    private static void smoke(Graphics2D g, int w, int stage, double t, int layer) {
        for (int i = 0; i < 4; i++) {
            double life = (t * 0.06 + i * 0.25 + layer * 0.12) % 1;
            double x = w * (0.2 + 0.6 * ((i * 0.41 + layer * 0.3) % 1) + 0.1 * Math.sin(t * 0.3 + i));
            light(g, SMOKE, x, stage * (0.97 - 0.2 * life), w * (0.22 + 0.2 * life), w * (0.09 + 0.08 * life),
                    0.24 * Math.sin(life * Math.PI));
        }
    }

    private static void light(Graphics2D g, int rgb, double cx, double cy, double rx, double ry, double alpha) {
        BufferedImage picture = SOFT.computeIfAbsent(rgb, GlowAtlas::soft);
        GlowAtlas.of(picture).draw(g, cx - rx, cy - ry, rx * 2, ry * 2, alpha);
    }
}
