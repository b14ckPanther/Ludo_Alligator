package View.game;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.VolatileImage;
import java.util.Arrays;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * One picture turns to dust and blows away, and another one was under it all
 * the time. The edge starts at the lower left, glows like paper that burns
 * through, and wipes to the upper right. Every grain has the color of the
 * place it came from.
 *
 * <p>Any moment between 0 and {@link #SECONDS} can be drawn, in any order. So
 * the same thing played from the end to the start brings the picture back.
 *
 * <p>Only the thin edge and the grains are worked out again for every frame.
 * Everything else is copied from the two pictures in pieces of
 * {@link #TILE} x {@link #TILE} pixels.
 */
final class Dust {
    static final double SECONDS = 1.55;
    /** The edge needs this long to cross the picture. */
    private static final double WIPE = 1.05;
    private static final int TILE = 32;
    /** One grain for this many pixels. */
    private static final int ROOM = 19;
    /** Bigger windows are worked out with fewer pixels than they have. */
    private static final double MOST_PIXELS = 1_600_000;
    /** Half as wide as the edge between the two pictures. */
    private static final float EDGE = 0.006f;
    private static final int LIGHTS = 1024;
    private static final int SOFT = 8;
    private static final int SPARK = 260;
    private static final int RAYS = 9;

    private final OnCard goneCard;
    private final OnCard underCard;
    private final OnCard overCard;
    private final OnCard cloudCard;
    private final int w;
    private final int h;
    private final int[] gonePixels;
    private final int[] underPixels;
    /** When the edge comes to each pixel, from 0 to 1. */
    private final float[] when;
    private final int across;
    private final int down;
    /** The first and the last moment in every piece. */
    private final float[] first;
    private final float[] last;
    /** The glow before the edge and the shadow behind it, by how far it is. */
    private final int[] glow = new int[LIGHTS];
    private final int[] shade = new int[LIGHTS];

    private final int grains;
    private final float[] x;
    private final float[] y;
    private final float[] born;
    private final float[] life;
    private final float[] dx;
    private final float[] dy;
    private final int[] color;

    private final BufferedImage over;
    private final int[] pixels;
    private final BufferedImage cloud;
    private final int[] cloudPixels;
    private final float[][] mist;

    Dust(BufferedImage gone, BufferedImage under, int width, int height) {
        this(gone, under, new Way(width, height));
    }

    /** Both pictures have the same size, and as many pixels as the screen has there. */
    Dust(BufferedImage gone, BufferedImage under, Way way) {
        goneCard = new OnCard(gone);
        underCard = new OnCard(under);
        w = way.w;
        h = way.h;
        when = way.when;
        across = way.across;
        down = way.down;
        first = way.first;
        last = way.last;
        gonePixels = pixels(gone);
        underPixels = pixels(under);
        for (int i = 0; i < LIGHTS; i++) {
            double d = i / (double) LIGHTS * 0.25;
            double heat = Math.exp(-d / 0.035);
            glow[i] = argb(0.55 * heat, 0.42 * heat, 0.31 * heat, 0.13 * heat);
            shade[i] = argb(0.35 * Math.exp(-d / 0.05), 0, 0, 0);
        }
        grains = w * h / ROOM;
        x = new float[grains];
        y = new float[grains];
        born = new float[grains];
        life = new float[grains];
        dx = new float[grains];
        dy = new float[grains];
        color = new int[grains];
        grind();
        over = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        pixels = ((DataBufferInt) over.getRaster().getDataBuffer()).getData();
        cloud = new BufferedImage(w / SOFT + 1, h / SOFT + 1, BufferedImage.TYPE_INT_ARGB_PRE);
        cloudPixels = ((DataBufferInt) cloud.getRaster().getDataBuffer()).getData();
        overCard = new OnCard(over);
        cloudCard = new OnCard(cloud);
        mist = new float[4][cloudPixels.length];
    }

    private int[] pixels(BufferedImage from) {
        BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, 0, 0, w, h, null);
        g.dispose();
        return ((DataBufferInt) small.getRaster().getDataBuffer()).getData();
    }

    /** Where the edge is after this many seconds. */
    static double front(double t) {
        double u = Math.max(0, Math.min(1, t / WIPE));
        // after the last corner it goes on, so its shadow leaves the picture too
        return -0.03 + 1.08 * u * u * (3 - 2 * u) + Math.max(0, t - WIPE) * 0.6;
    }

    private void grind() {
        // the moment in which the edge comes to a place, found by looking it up
        float[] fronts = new float[601];
        for (int i = 0; i < fronts.length; i++) {
            fronts[i] = (float) front(i / 600.0 * WIPE);
        }
        Noise turn = new Noise(11, 300);
        Random random = new Random(5);
        double scale = w / 1440.0;
        for (int i = 0; i < grains; i++) {
            int col = random.nextInt(w);
            int row = random.nextInt(h);
            int found = Arrays.binarySearch(fronts, when[row * w + col]);
            double at = Math.min(600, found < 0 ? -found - 1 : found) / 600.0 * WIPE;
            x[i] = col;
            y[i] = row;
            born[i] = (float) (at - 0.03 + random.nextDouble() * 0.08);
            life[i] = (float) Math.min(SECONDS - 0.02 - born[i], 0.12 + Math.pow(0.2 + random.nextDouble() * 0.42, 1.2));
            double angle = -0.45 + 0.9 * (turn.at(col / scale, row / scale) * 2 - 1);
            double speed = (60 - Math.log(1 - random.nextDouble()) * 210) * scale;
            dx[i] = (float) (Math.cos(angle) * speed * 1.9);
            dy[i] = (float) (Math.sin(angle) * speed * 1.5);
            color[i] = gonePixels[row * w + col];
        }
    }

    /** Draws the moment {@code t} over the whole place of width x height. */
    void paint(Graphics2D g, double t, int width, int height) {
        float edge = (float) front(t);
        GraphicsConfiguration screen = g.getDeviceConfiguration();
        g.drawImage(goneCard.of(screen, false), 0, 0, width, height, null);
        drawUnder(g, underCard.of(screen, false), edge, width, height);
        drawEdge(edge);
        drawGrains((float) t);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(overCard.of(screen, true), 0, 0, width, height, null);
        g.drawImage(cloudCard.of(screen, true), 0, 0, cloud.getWidth() * SOFT * width / w, cloud.getHeight() * SOFT * height / h, null);
    }

    /** The parts where the edge is long over come sharp from the picture that was under. */
    private void drawUnder(Graphics2D g, Image under, float edge, int width, int height) {
        for (int ty = 0; ty < down; ty++) {
            for (int tx = 0; tx < across; tx++) {
                int from = tx;
                while (tx < across && last[ty * across + tx] < edge - EDGE) {
                    tx++;
                }
                if (tx > from) {
                    int x1 = from * TILE * width / w;
                    int x2 = Math.min(width, tx * TILE * width / w);
                    int y1 = ty * TILE * height / h;
                    int y2 = Math.min(height, (ty + 1) * TILE * height / h);
                    double sx = under.getWidth(null) / (double) width;
                    double sy = under.getHeight(null) / (double) height;
                    g.drawImage(under, x1, y1, x2, y2, (int) Math.round(x1 * sx), (int) Math.round(y1 * sy),
                            (int) Math.round(x2 * sx), (int) Math.round(y2 * sy), null);
                }
            }
        }
    }

    private void drawEdge(float edge) {
        IntStream.range(0, down).parallel().forEach(ty -> {
            for (int tx = 0; tx < across; tx++) {
                boolean over = last[ty * across + tx] < edge - EDGE;
                boolean mixed = !over && first[ty * across + tx] <= edge + EDGE;
                int right = Math.min(w, (tx + 1) * TILE);
                for (int row = ty * TILE; row < Math.min(h, (ty + 1) * TILE); row++) {
                    for (int at = row * w + tx * TILE; at < row * w + right; at++) {
                        float d = when[at] - edge;
                        int light = (int) (Math.abs(d) * (LIGHTS / 0.25f));
                        int lit = light >= LIGHTS ? 0 : d > 0 ? glow[light] : shade[light];
                        if (mixed) {
                            float part = Math.max(0, Math.min(1, d / (EDGE * 2) + 0.5f));
                            pixels[at] = onto(lit, blend(underPixels[at], gonePixels[at], part));
                        } else {
                            pixels[at] = lit;
                        }
                    }
                }
            }
        });
    }

    private void drawGrains(float t) {
        for (float[] part : mist) {
            Arrays.fill(part, 0);
        }
        int cw = cloud.getWidth();
        for (int i = 0; i < grains; i++) {
            float age = t - born[i];
            if (age <= 0 || age >= life[i]) {
                continue;
            }
            float k = age / life[i];
            float gone = age * (1 - 0.35f * k);
            float gx = x[i] + dx[i] * gone;
            float gy = y[i] + dy[i] * gone - 120 * k * k * age;
            if (gx < 0 || gy < 0 || gx >= w - 1 || gy >= h - 1) {
                continue;
            }
            float clear = (float) (Math.pow(1 - k, 1.3) * Math.min(1, age / 0.03));
            float own = 1.25f * (1 - 0.75f * k);
            float gold = 0.8f * (0.45f + 0.55f * k);
            float r = Math.min(1, (color[i] >> 16 & 255) / 255f * own + gold);
            float gr = Math.min(1, (color[i] >> 8 & 255) / 255f * own + gold * 0.74f);
            float b = Math.min(1, (color[i] & 255) / 255f * own + gold * 0.32f);
            int at = (int) gy * w + (int) gx;
            dot(at, clear * 0.8f, r, gr, b);
            dot(at + 1, clear * 0.5f, r, gr, b);
            dot(at + w, clear * 0.5f, r, gr, b);
            if (i % SPARK == 0) {
                spark((int) gx, (int) gy, clear);
            }
            int soft = (int) gy / SOFT * cw + (int) gx / SOFT;
            mist[0][soft] += clear;
            mist[1][soft] += clear * r;
            mist[2][soft] += clear * gr;
            mist[3][soft] += clear * b;
        }
        for (float[] part : mist) {
            soften(part, cw);
        }
        for (int i = 0; i < cloudPixels.length; i++) {
            float a = Math.min(0.55f, mist[0][i] * 0.16f);
            float part = mist[0][i] < 1e-4f ? 0 : a / mist[0][i];
            cloudPixels[i] = argb(a, mist[1][i] * part, mist[2][i] * part, mist[3][i] * part);
        }
    }

    /** One grain in {@link #SPARK} catches the light: a small bright star. */
    private void spark(int px, int py, float clear) {
        int at = py * w + px;
        for (int i = -RAYS; i <= RAYS; i++) {
            float a = 1 - Math.abs(i) / (RAYS + 1f);
            a *= a * clear;
            if (px + i >= 0 && px + i < w) {
                dot(at + i, a, 1, 0.93f, 0.74f);
            }
            if (py + i >= 0 && py + i < h) {
                dot(at + i * w, a, 1, 0.93f, 0.74f);
            }
        }
        for (int row = Math.max(0, py - 2); row <= Math.min(h - 1, py + 2); row++) {
            for (int col = Math.max(0, px - 2); col <= Math.min(w - 1, px + 2); col++) {
                double far = Math.hypot(row - py, col - px);
                dot(row * w + col, (float) Math.max(0, 1 - far / 3) * clear, 1, 0.96f, 0.84f);
            }
        }
    }

    private void dot(int at, float a, float r, float g, float b) {
        pixels[at] = onto(argb(a, r * a, g * a, b * a), pixels[at]);
    }

    /** Spreads every number over the ones next to it, twice in each direction. */
    private static void soften(float[] f, int wide) {
        for (int times = 0; times < 2; times++) {
            for (int step : new int[]{1, wide}) {
                float before = 0;
                for (int i = step; i < f.length - step; i++) {
                    float now = f[i];
                    f[i] = (step == 1 ? before : f[i - step]) * 0.3f + now * 0.4f + f[i + step] * 0.3f;
                    before = now;
                }
            }
        }
    }

    // ------------------------------------------------------------------ colors, all with the clear part already in them

    private static int argb(double a, double r, double g, double b) {
        return (int) (a * 255) << 24 | (int) (r * 255) << 16 | (int) (g * 255) << 8 | (int) (b * 255);
    }

    private static int blend(int a, int b, float part) {
        int k = (int) (part * 256);
        int l = 256 - k;
        return 0xFF000000 | ((a >> 16 & 255) * l + (b >> 16 & 255) * k >> 8) << 16
                | ((a >> 8 & 255) * l + (b >> 8 & 255) * k >> 8) << 8 | (a & 255) * l + (b & 255) * k >> 8;
    }

    private static int onto(int top, int below) {
        int rest = 255 - (top >>> 24);
        if (rest == 255) {
            return below;
        }
        return (top >>> 24) + (below >>> 24) * rest / 255 << 24
                | Math.min(255, (top >> 16 & 255) + (below >> 16 & 255) * rest / 255) << 16
                | Math.min(255, (top >> 8 & 255) + (below >> 8 & 255) * rest / 255) << 8
                | Math.min(255, (top & 255) + (below & 255) * rest / 255);
    }

    /**
     * The way of the edge over a window of this size. It doesn't need the pictures,
     * so it can be worked out before they are there.
     */
    static final class Way {
        private final int w;
        private final int h;
        private final float[] when;
        private final int across;
        private final int down;
        private final float[] first;
        private final float[] last;

        Way(int width, int height) {
            double k = Math.min(1, Math.sqrt(MOST_PIXELS / ((double) width * height)));
            w = Math.max(1, (int) (width * k));
            h = Math.max(1, (int) (height * k));
            when = new float[w * h];
            across = (w + TILE - 1) / TILE;
            down = (h + TILE - 1) / TILE;
            first = new float[across * down];
            last = new float[across * down];
            order();
        }

        /** One stroke from the lower left to the upper right, with a torn edge. */
        private void order() {
            Noise wide = new Noise(1, 190);
            Noise middle = new Noise(2, 60);
            Noise fine = new Noise(3, 15);
            double scale = w / 1440.0;
            IntStream.range(0, h).parallel().forEach(row -> {
                double v = row / (double) h;
                double bend = (1 - v) * 0.20 + 0.05 * Math.sin(v * 3.1);
                for (int col = 0; col < w; col++) {
                    double px = col / scale;
                    double py = row / scale;
                    when[row * w + col] = (float) (col * 0.80 / w + bend + 0.10 * wide.at(px, py)
                            + 0.05 * middle.at(px, py) + 0.024 * fine.at(px, py));
                }
            });
            float low = Float.MAX_VALUE;
            float high = -Float.MAX_VALUE;
            for (float f : when) {
                low = Math.min(low, f);
                high = Math.max(high, f);
            }
            float from = low;
            float all = Math.max(1e-6f, high - low);
            IntStream.range(0, down).parallel().forEach(ty -> {
                for (int tx = 0; tx < across; tx++) {
                    float a = 1;
                    float b = 0;
                    for (int row = ty * TILE; row < Math.min(h, (ty + 1) * TILE); row++) {
                        for (int col = tx * TILE; col < Math.min(w, (tx + 1) * TILE); col++) {
                            int at = row * w + col;
                            when[at] = (when[at] - from) / all;
                            a = Math.min(a, when[at]);
                            b = Math.max(b, when[at]);
                        }
                    }
                    first[ty * across + tx] = a;
                    last[ty * across + tx] = b;
                }
            });
        }
    }

    /** Lets the graphics card forget the pictures. */
    void close() {
        for (OnCard card : new OnCard[]{goneCard, underCard, overCard, cloudCard}) {
            card.forget();
        }
    }

    /**
     * A copy of a picture on the graphics card, pixel for pixel. The card makes it as big as the screen;
     * without this the processor would do that in every frame, which is far too slow for a big sharp screen.
     */
    private static final class OnCard {
        private final BufferedImage picture;
        private VolatileImage copy;
        private boolean exact;

        OnCard(BufferedImage picture) {
            this.picture = picture;
        }

        /** The copy, or the picture itself where there is no graphics card. */
        Image of(GraphicsConfiguration screen, boolean changed) {
            if (screen == null || screen.getDevice().getType() != GraphicsDevice.TYPE_RASTER_SCREEN) {
                return picture;
            }
            int state = copy == null ? VolatileImage.IMAGE_INCOMPATIBLE : copy.validate(screen);
            if (state == VolatileImage.IMAGE_INCOMPATIBLE) {
                forget();
                // on a sharp screen one point has more than one pixel, also in this copy
                double sharp = Math.max(1, screen.getDefaultTransform().getScaleX());
                int width = (int) Math.ceil(picture.getWidth() / sharp);
                int height = (int) Math.ceil(picture.getHeight() / sharp);
                copy = screen.createCompatibleVolatileImage(width, height, picture.getTransparency());
                copy.validate(screen);
                exact = width * sharp == picture.getWidth() && height * sharp == picture.getHeight();
            }
            if (!copy.getCapabilities(screen).isAccelerated()) {
                return picture;
            }
            if (changed || state != VolatileImage.IMAGE_OK) {
                Graphics2D g = copy.createGraphics();
                g.setTransform(new AffineTransform()); // its own pixels, not the points of a sharp screen
                g.setComposite(AlphaComposite.Src);
                if (!exact) {
                    g.drawImage(picture, 1, 1, null); // no empty line at the right and at the bottom
                }
                g.drawImage(picture, 0, 0, null);
                g.dispose();
            }
            return copy;
        }

        void forget() {
            if (copy != null) {
                copy.flush();
                copy = null;
            }
        }
    }

    /** Smooth hills between 0 and 1; {@code size} is how far it is from one to the next. */
    private static final class Noise {
        private static final int SIDE = 64;
        private final float[] heights = new float[SIDE * SIDE];
        private final double size;

        Noise(int seed, double size) {
            Random random = new Random(seed);
            for (int i = 0; i < heights.length; i++) {
                heights[i] = random.nextFloat();
            }
            this.size = size;
        }

        double at(double px, double py) {
            double gx = px / size;
            double gy = py / size;
            int ix = (int) gx;
            int iy = (int) gy;
            double fx = smooth(gx - ix);
            double fy = smooth(gy - iy);
            double top = height(ix, iy) * (1 - fx) + height(ix + 1, iy) * fx;
            double low = height(ix, iy + 1) * (1 - fx) + height(ix + 1, iy + 1) * fx;
            return top * (1 - fy) + low * fy;
        }

        private float height(int ix, int iy) {
            return heights[(iy & SIDE - 1) * SIDE + (ix & SIDE - 1)];
        }

        private static double smooth(double f) {
            return f * f * (3 - 2 * f);
        }
    }
}
