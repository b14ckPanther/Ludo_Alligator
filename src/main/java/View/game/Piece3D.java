package View.game;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Small software renderer for the round 3D objects of the game: the pawns
 * and the trophy. Each object is a profile turned round the vertical axis
 * (like on a lathe). It is drawn once with real lighting into a picture and
 * the picture is reused, so the board stays fast.
 *
 * <p>Lighting: a key light from the top left, a weak fill light, a sky/ground
 * ambient and a mirror of a simple studio room. Colors are worked out in
 * linear light and then tone mapped, which gives the soft glossy look.
 */
public final class Piece3D {
    /** How far the camera looks down on the object. */
    private static final double TILT = Math.toRadians(34);
    private static final double COS = Math.cos(TILT);
    private static final double SIN = Math.sin(TILT);
    /** Every pixel is worked out from 3x3 samples, so edges are smooth. */
    private static final int SAMPLES = 3;
    private static final int SEGMENTS = 64;

    private static final double[] KEY = unit(-0.52, 0.72, 0.58);
    private static final double[] FILL = unit(0.85, 0.2, 0.35);
    private static final double[] BACK = unit(0.5, 0.55, -0.75);
    private static final double[] VIEW = {0, SIN, COS};
    private static final double[] HALF = unit(KEY[0] + VIEW[0], KEY[1] + VIEW[1], KEY[2] + VIEW[2]);

    // radius, height (bottom to top)
    private static final double[][] PAWN = {
        {0.98, 0.00}, {1.00, 0.07}, {0.97, 0.19}, {0.80, 0.29}, {0.58, 0.42}, {0.46, 0.70}, {0.38, 1.02},
        {0.35, 1.20}, {0.52, 1.28}, {0.52, 1.36}, {0.33, 1.43}, {0.38, 1.56}, {0.48, 1.76}, {0.46, 1.94},
        {0.34, 2.10}, {0.17, 2.19}, {0.0, 2.22}};
    private static final double[][] TROPHY = {
        {0.60, 0.00}, {0.62, 0.08}, {0.56, 0.16}, {0.30, 0.24}, {0.14, 0.38}, {0.11, 0.66}, {0.16, 0.86},
        {0.34, 1.00}, {0.62, 1.24}, {0.80, 1.60}, {0.87, 2.00}, {0.90, 2.18}, {0.84, 2.22}, {0.70, 2.12},
        {0.40, 2.02}, {0.0, 1.98}};
    private static final double[][] DISC = {
        {0.98, 0.00}, {1.00, 0.06}, {1.00, 0.20}, {0.96, 0.27}, {0.84, 0.30}, {0.74, 0.25}, {0.40, 0.25}, {0.0, 0.25}};

    private static final Map<String, Sprite> CACHE = new HashMap<>();

    private Piece3D() { }

    /** A finished picture. The middle of the object's foot is at (anchorX, anchorY); unit is pixels per model unit. */
    public record Sprite(BufferedImage image, double anchorX, double anchorY, double unit) { }

    private record Material(double metal, double gloss, double shine, double coat) { }

    private static final Material PLASTIC = new Material(0, 0.85, 70, 0.5);
    private static final Material GOLD = new Material(1, 1.0, 120, 0);

    /** A pawn in the given color. Its foot is 2 model units wide; unit says how many pixels that half width gets. */
    public static Sprite pawn(Color color, int unit) {
        return cached("pawn", PAWN, color, PLASTIC, unit);
    }

    /** A gold cup. */
    public static Sprite trophy(int unit) {
        return cached("trophy", TROPHY, new Color(0xFFC53D), GOLD, unit);
    }

    /** A flat round token, for places where a pawn would be too tall. */
    public static Sprite disc(Color color, int unit) {
        return cached("disc", DISC, color, PLASTIC, unit);
    }

    private static synchronized Sprite cached(String shape, double[][] profile, Color color, Material material, int unit) {
        unit = Math.max(3, unit);
        String key = shape + color.getRGB() + "@" + unit;
        Sprite sprite = CACHE.get(key);
        if (sprite == null) {
            if (CACHE.size() > 96) {
                CACHE.clear();
            }
            sprite = render(smooth(profile), color, material, unit);
            CACHE.put(key, sprite);
        }
        return sprite;
    }

    /**
     * Draws the sprite with the middle of its foot at (x, y). size is the
     * half width of the object in the units of g.
     */
    public static void draw(Graphics2D g, Sprite s, double x, double y, double size) {
        double k = size / s.unit();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.translate(x - s.anchorX() * k, y - s.anchorY() * k);
        g2.scale(k, k);
        g2.drawImage(s.image(), 0, 0, null);
        g2.dispose();
    }

    /** Height of the picture above the foot point, for the same size as in draw. */
    public static double heightAbove(Sprite s, double size) {
        return s.anchorY() * size / s.unit();
    }

    // ------------------------------------------------------------------ mesh

    /** Rounds the corner points of a profile into a smooth curve (Catmull-Rom). */
    private static double[][] smooth(double[][] p) {
        List<double[]> out = new ArrayList<>();
        int steps = 6;
        for (int i = 0; i < p.length - 1; i++) {
            double[] a = p[Math.max(0, i - 1)];
            double[] b = p[i];
            double[] c = p[i + 1];
            double[] d = p[Math.min(p.length - 1, i + 2)];
            for (int s = 0; s < steps; s++) {
                double t = s / (double) steps;
                out.add(new double[]{Math.max(0, spline(a[0], b[0], c[0], d[0], t)), spline(a[1], b[1], c[1], d[1], t)});
            }
        }
        out.add(p[p.length - 1]);
        return out.toArray(new double[0][]);
    }

    private static double spline(double a, double b, double c, double d, double t) {
        return 0.5 * ((2 * b) + (-a + c) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (-a + 3 * b - 3 * c + d) * t * t * t);
    }

    private static Sprite render(double[][] prof, Color color, Material m, int unit) {
        double maxR = 0;
        double maxY = 0;
        for (double[] p : prof) {
            maxR = Math.max(maxR, p[0]);
            maxY = Math.max(maxY, p[1]);
        }
        int pad = 2;
        int w = (int) Math.ceil(maxR * 2 * unit) + pad * 2;
        int h = (int) Math.ceil((maxY * COS + maxR * SIN * 2) * unit) + pad * 2;
        int bw = w * SAMPLES;
        int bh = h * SAMPLES;
        double s = unit * SAMPLES;
        double cx = bw / 2.0;
        double footY = bh - (pad + maxR * SIN * unit) * SAMPLES;

        int rings = prof.length;
        // outward direction of the surface at every ring, in the profile plane
        double[] nr = new double[rings];
        double[] ny = new double[rings];
        for (int i = 0; i < rings; i++) {
            double[] a = prof[Math.max(0, i - 1)];
            double[] b = prof[Math.min(rings - 1, i + 1)];
            double dr = b[0] - a[0];
            double dy = b[1] - a[1];
            double len = Math.max(1e-9, Math.hypot(dr, dy));
            nr[i] = dy / len;
            ny[i] = -dr / len;
        }
        // vertex: screen x, screen y, depth, normal x y z, height 0..1
        double[][][] v = new double[rings][SEGMENTS + 1][];
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j <= SEGMENTS; j++) {
                double a = j * 2 * Math.PI / SEGMENTS;
                double ca = Math.cos(a);
                double sa = Math.sin(a);
                double x = prof[i][0] * ca;
                double y = prof[i][1];
                double z = prof[i][0] * sa;
                v[i][j] = new double[]{cx + x * s, footY - (y * COS - z * SIN) * s, y * SIN + z * COS,
                        nr[i] * ca, ny[i], nr[i] * sa, y / maxY};
            }
        }

        float[] depth = new float[bw * bh];
        java.util.Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        float[] rgb = new float[bw * bh * 3];
        boolean[] hit = new boolean[bw * bh];
        double[] base = {linear(color.getRed()), linear(color.getGreen()), linear(color.getBlue())};
        Frame f = new Frame(bw, bh, depth, rgb, hit, base, m);
        for (int i = 0; i < rings - 1; i++) {
            for (int j = 0; j < SEGMENTS; j++) {
                f.triangle(v[i][j], v[i][j + 1], v[i + 1][j]);
                f.triangle(v[i][j + 1], v[i + 1][j + 1], v[i + 1][j]);
            }
        }

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int n = SAMPLES * SAMPLES;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double r = 0;
                double g = 0;
                double b = 0;
                int count = 0;
                for (int sy = 0; sy < SAMPLES; sy++) {
                    for (int sx = 0; sx < SAMPLES; sx++) {
                        int at = (y * SAMPLES + sy) * bw + x * SAMPLES + sx;
                        if (hit[at]) {
                            r += rgb[at * 3];
                            g += rgb[at * 3 + 1];
                            b += rgb[at * 3 + 2];
                            count++;
                        }
                    }
                }
                if (count > 0) {
                    int alpha = 255 * count / n;
                    img.setRGB(x, y, alpha << 24 | screen(r / count) << 16 | screen(g / count) << 8 | screen(b / count));
                }
            }
        }
        return new Sprite(img, w / 2.0, footY / SAMPLES, unit);
    }

    /** The picture being drawn: fills triangles and keeps only the nearest surface at each sample. */
    private static final class Frame {
        final int w;
        final int h;
        final float[] depth;
        final float[] rgb;
        final boolean[] hit;
        final double[] base;
        final Material m;

        Frame(int w, int h, float[] depth, float[] rgb, boolean[] hit, double[] base, Material m) {
            this.w = w;
            this.h = h;
            this.depth = depth;
            this.rgb = rgb;
            this.hit = hit;
            this.base = base;
            this.m = m;
        }

        void triangle(double[] a, double[] b, double[] c) {
            double area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
            if (Math.abs(area) < 1e-9) {
                return;
            }
            int x0 = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
            int x1 = (int) Math.min(w - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
            int y0 = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
            int y1 = (int) Math.min(h - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    double px = x + 0.5;
                    double py = y + 0.5;
                    double wa = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) / area;
                    double wb = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) / area;
                    double wc = 1 - wa - wb;
                    if (wa < -1e-6 || wb < -1e-6 || wc < -1e-6) {
                        continue;
                    }
                    float z = (float) (wa * a[2] + wb * b[2] + wc * c[2]);
                    int at = y * w + x;
                    if (z <= depth[at]) {
                        continue;
                    }
                    depth[at] = z;
                    hit[at] = true;
                    shade(wa * a[3] + wb * b[3] + wc * c[3], wa * a[4] + wb * b[4] + wc * c[4],
                            wa * a[5] + wb * b[5] + wc * c[5], wa * a[6] + wb * b[6] + wc * c[6], at * 3);
                }
            }
        }

        /** Color of one point of the surface from its direction (nx, ny, nz) and its height. */
        private void shade(double nx, double ny, double nz, double height, int at) {
            double len = Math.max(1e-9, Math.sqrt(nx * nx + ny * ny + nz * nz));
            nx /= len;
            ny /= len;
            nz /= len;
            double nv = nx * VIEW[0] + ny * VIEW[1] + nz * VIEW[2];
            if (nv < 0) {
                // the back of a thin edge: light it like the front
                nx = -nx;
                ny = -ny;
                nz = -nz;
                nv = -nv;
            }
            double key = Math.max(0, nx * KEY[0] + ny * KEY[1] + nz * KEY[2]);
            double fill = Math.max(0, nx * FILL[0] + ny * FILL[1] + nz * FILL[2]);
            double back = Math.max(0, nx * BACK[0] + ny * BACK[1] + nz * BACK[2]);
            double sky = ny * 0.5 + 0.5;
            // darker near the table, where less light gets in
            double open = 0.62 + 0.38 * Math.min(1, height * 2.2);
            double edge = Math.pow(1 - nv, 3);

            // direction of the mirror picture
            double rx = 2 * nv * nx - VIEW[0];
            double ry = 2 * nv * ny - VIEW[1];
            double rz = 2 * nv * nz - VIEW[2];
            double horizon = Math.exp(-ry * ry * 9);
            double lamp = Math.pow(Math.max(0, rx * KEY[0] + ry * KEY[1] + rz * KEY[2]), 26);
            double strip = Math.exp(-Math.pow((rx - 0.75) * 3.2, 2)) * Math.max(0, 1 - Math.abs(ry) * 1.3);
            double spec = Math.pow(Math.max(0, nx * HALF[0] + ny * HALF[1] + nz * HALF[2]), m.shine()) * m.gloss();

            for (int c = 0; c < 3; c++) {
                double warm = c == 0 ? 1.0 : c == 1 ? 0.96 : 0.9;
                double cool = c == 0 ? 0.8 : c == 1 ? 0.9 : 1.0;
                double ambient = (0.10 + 0.24 * sky * cool) * open;
                double light = ambient + key * 1.35 * warm + fill * 0.22 * cool + back * 0.3;
                double room = (ry > 0 ? 0.25 + 0.5 * ry * cool : 0.1) + horizon * 0.55 + lamp * 3.2 * warm + strip * 0.9;
                double f0 = 0.04 + (base[c] - 0.04) * m.metal();
                double mirror = f0 + (1 - f0) * edge;
                double value = base[c] * (1 - m.metal()) * light
                        + room * mirror * (m.metal() + m.coat() * (1 - m.metal())) * (m.metal() > 0 ? 1.5 : 1)
                        + spec * 1.6
                        + edge * back * 0.5 * base[c];
                rgb[at + c] = (float) value;
            }
        }
    }

    // ------------------------------------------------------------------ color

    private static double[] unit(double x, double y, double z) {
        double len = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / len, y / len, z / len};
    }

    private static double linear(int channel) {
        return Math.pow(channel / 255.0, 2.2);
    }

    /** Linear light to a screen value 0-255, with a film-like curve so bright spots don't burn out. */
    private static int screen(double x) {
        x = Math.max(0, x * 0.95);
        double mapped = x * (2.51 * x + 0.03) / (x * (2.43 * x + 0.59) + 0.14);
        return (int) Math.round(Math.pow(Math.min(1, Math.max(0, mapped)), 1 / 2.2) * 255);
    }
}
