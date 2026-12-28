package View.game;

import View.ui.Settings.Board;
import View.ui.Settings.Weather;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * The light of a weather on the picture of a room: a blue night for rain, grey for snow, orange dust for sand. The
 * picture is colored once, so it costs nothing while the game runs. The board itself changes only a little, so every
 * square stays easy to read.
 */
final class WeatherLook {
    private static final int NOISE_W = 680;
    private static final int NOISE_H = 425;
    /** Where the wall ends and the table begins, and the open gate, in parts of the picture. */
    static final double WALL = 0.3205;
    static final double[] GATE = {0.113, 0.305};
    private static final double[][] LAMPS = {{0.1694, 0.247}, {0.4608, 0.2169}};

    private final BufferedImage plain;
    private final Weather kind;
    private final Board room;
    private final double left;
    private final double top;
    private final double wide;
    private float[] cloud;
    private float[] frost;

    /** All lengths are in pixels of the picture. */
    WeatherLook(BufferedImage plain, Weather kind, Board room, double left, double top, double wide) {
        this.plain = plain;
        this.kind = kind;
        this.room = room;
        this.left = left;
        this.top = top;
        this.wide = wide;
    }

    BufferedImage picture() {
        int w = plain.getWidth();
        int h = plain.getHeight();
        // from a copy: a picture whose pixels were taken directly is never kept on the graphics card again
        int[] in = pixels(copy(plain));
        BufferedImage made = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] out = pixels(made);
        cloud = switch (kind) {
            case SAND -> noise(21, 1.1, 3.5);
            case SNOW -> noise(11, 5, 4);
            default -> noise(8, 1.6, 2.2);
        };
        frost = kind == Weather.SNOW ? noise(13, 7, 7) : null;
        IntStream.range(0, h).parallel().forEach(y -> {
            float[] p = new float[3];
            float[] a = new float[3];
            double v = (y - top) / (wide / 1.6);
            for (int x = 0; x < w; x++) {
                int rgb = in[y * w + x];
                p[0] = (rgb >> 16 & 255) / 255f;
                p[1] = (rgb >> 8 & 255) / 255f;
                p[2] = (rgb & 255) / 255f;
                color(p, a, (x - left) / wide, v, (double) x / w, (double) y / h);
                out[y * w + x] = part(a[0]) << 16 | part(a[1]) << 8 | part(a[2]);
            }
        });
        return copy(made);
    }

    private static int part(float v) {
        return (int) (Math.max(0, Math.min(1, v)) * 255 + 0.5f);
    }

    private static int[] pixels(BufferedImage picture) {
        return ((DataBufferInt) picture.getRaster().getDataBuffer()).getData();
    }

    private static BufferedImage copy(BufferedImage from) {
        BufferedImage to = new BufferedImage(from.getWidth(), from.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = to.createGraphics();
        g.drawImage(from, 0, 0, null);
        g.dispose();
        return to;
    }

    private void color(float[] p, float[] a, double u, double v, double nx, double ny) {
        double board = board(u, v);
        double wall = 1 - step(WALL - 0.02, WALL + 0.02, v);
        float grey = (p[0] + p[1] + p[2]) / 3;
        if (room == Board.COFFEEHOUSE) {
            inside(p, a, grey, board);
            return;
        }
        double gate = room == Board.SUNSET
                ? step(GATE[0] - 0.006, GATE[0] + 0.006, u) * (1 - step(GATE[1] - 0.006, GATE[1] + 0.006, u)) * wall : 0;
        double c = at(cloud, nx, ny);
        switch (kind) {
            case RAIN, THUNDER -> {
                boolean storm = kind == Weather.THUNDER;
                if (storm || room == Board.SUNSET) {
                    grade(p, a, grey, 0.42, 0.58, 1.05, 0.62, 0.45);
                } else {
                    grade(p, a, grey, 0.55, 0.78, 1.25, 0.72, 0.55);
                }
                onBoard(p, a, grey, board, 0.82, 0.90, 1.10, storm ? 0.82 : 0.86, 0.92);
                double sky = Math.pow(grey, 1.25) * (0.65 + 0.5 * c);
                mix(a, sky * 0.62, sky * 0.74, sky * 1.15, gate);
                lamps(p, a, u, v);
            }
            case SNOW -> {
                grade(p, a, grey, 0.72, 0.86, 1.18, 0.80, 0.42);
                onBoard(p, a, grey, board, 0.92, 0.97, 1.08, 0.95, 0.92);
                double sky = Math.pow(grey, 0.72);
                mix(a, sky * 0.86, sky * 0.95, sky * 1.10, gate);
                snow(a, u, v, board, c, at(frost, nx, ny));
                mix(a, 0.62, 0.70, 0.82, wall * 0.16);
                lamps(p, a, u, v);
            }
            case SAND -> {
                grade(p, a, grey, 1.12, 0.93, 0.62, 0.98, 0.72);
                double dust = Math.min(0.88, wall * (0.42 + 0.45 * c) + (1 - wall) * 0.17 * c + (1 - board) * 0.12);
                double light = 0.55 + 0.6 * c;
                mix(a, 0.80 * light, 0.52 * light, 0.24 * light, dust);
                if (room == Board.SUNSET) {
                    double sun = pool(u, v, 0.1973, 0.1084, 0.045, 0.06);
                    add(a, 0.60 * sun, 0.38 * sun, 0.12 * sun);
                }
            }
            default -> System.arraycopy(p, 0, a, 0, 3);
        }
        if (room == Board.SUNSET && kind != Weather.SAND) {
            // the eye of the alligator keeps its color
            double eye = Math.min(1, pool(u, v, 0.6965, 0.1349, 0.0166, 0.0157) * 1.3 * Math.min(1, p[0] * 1.5));
            mix(a, p[0] * 1.25, p[1] * 1.25, p[2] * 1.25, eye);
        }
    }

    /** In the coffeehouse the weather stays outside: only the light in the room changes. */
    private void inside(float[] p, float[] a, float grey, double board) {
        switch (kind) {
            case SAND -> grade(p, a, grey, 1.10, 0.95, 0.72, 0.92, 0.80);
            case SNOW -> grade(p, a, grey, 0.86, 0.95, 1.18, 0.96, 0.66);
            default -> grade(p, a, grey, 0.72, 0.87, 1.22, 0.80, 0.68);
        }
        onBoard(p, a, grey, board, 0.93, 0.97, 1.05, 0.94, 0.95);
    }

    /** Snow on the edge of the board and on the wall behind it, and a little frost on the squares. */
    private static void snow(float[] a, double u, double v, double board, double c, double f) {
        double field = step(0.340, 0.352, v) * (1 - step(0.905, 0.917, v))
                * step(0, 0.008, u - (0.119 - (v - 0.347) * 0.160)) * (1 - step(0, 0.008, u - (0.611 + (v - 0.347) * 0.141)));
        double lies = clamp((c - 0.42) * 4) * board * (1 - field) * 0.42;
        double ledge = step(0.290, 0.312, v) * (1 - step(0.334, 0.350, v)) * (1 - board);
        double white = Math.min(0.9, lies + clamp((c - 0.45) * 4) * ledge * 0.8 + clamp((f - 0.62) * 4) * board * 0.22);
        mix(a, 0.86, 0.91, 1.0, white);
    }

    /** The lanterns of the courtyard burn on. */
    private void lamps(float[] p, float[] a, double u, double v) {
        if (room == Board.COURTYARD) {
            for (double[] lamp : LAMPS) {
                double k = pool(u, v, lamp[0], lamp[1], 0.0715, 0.1325) * 0.55;
                add(a, p[0] * k, p[1] * k, p[2] * k);
            }
        }
    }

    // ------------------------------------------------------------------ colors

    private static void grade(float[] p, float[] a, float grey, double r, double g, double b, double gain, double color) {
        a[0] = (float) ((grey + (p[0] - grey) * color) * r * gain);
        a[1] = (float) ((grey + (p[1] - grey) * color) * g * gain);
        a[2] = (float) ((grey + (p[2] - grey) * color) * b * gain);
    }

    private static void onBoard(float[] p, float[] a, float grey, double much, double r, double g, double b, double gain,
                                double color) {
        mix(a, (grey + (p[0] - grey) * color) * r * gain, (grey + (p[1] - grey) * color) * g * gain,
                (grey + (p[2] - grey) * color) * b * gain, much);
    }

    private static void mix(float[] a, double r, double g, double b, double much) {
        a[0] += (float) ((r - a[0]) * much);
        a[1] += (float) ((g - a[1]) * much);
        a[2] += (float) ((b - a[2]) * much);
    }

    private static void add(float[] a, double r, double g, double b) {
        a[0] += (float) r;
        a[1] += (float) g;
        a[2] += (float) b;
    }

    // ------------------------------------------------------------------ places

    /** 1 on the board with its frame, 0 round it. */
    private static double board(double u, double v) {
        double k = v - 0.3157;
        return step(-0.003, 0.003, k) * step(-0.003, 0.003, u - (0.0964 - k * 0.1515))
                * (1 - step(-0.003, 0.003, u - (0.631 + k * 0.159)));
    }

    private static double pool(double u, double v, double x, double y, double rx, double ry) {
        double dx = (u - x) / rx;
        double dy = (v - y) / ry;
        double d = dx * dx + dy * dy;
        return d > 9 ? 0 : Math.exp(-d);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double step(double from, double to, double v) {
        double t = clamp((v - from) / (to - from));
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------ clouds

    /** Soft clouds between 0 and 1. */
    static float[] noise(int seed, double across, double down) {
        Random random = new Random(seed);
        float[] sum = new float[NOISE_W * NOISE_H];
        double much = 1;
        for (int k = 3; k <= 48; k *= 2) {
            int cols = Math.max(2, (int) (k * across));
            int rows = Math.max(2, (int) (k * down));
            float[] grid = new float[(cols + 1) * (rows + 1)];
            for (int i = 0; i < grid.length; i++) {
                grid[i] = random.nextFloat();
            }
            for (int y = 0; y < NOISE_H; y++) {
                double gy = (double) y / NOISE_H * rows;
                int j = (int) gy;
                double ty = step(0, 1, gy - j);
                for (int x = 0; x < NOISE_W; x++) {
                    double gx = (double) x / NOISE_W * cols;
                    int i = (int) gx;
                    double tx = step(0, 1, gx - i);
                    int o = j * (cols + 1) + i;
                    double up = grid[o] + (grid[o + 1] - grid[o]) * tx;
                    double low = grid[o + cols + 1] + (grid[o + cols + 2] - grid[o + cols + 1]) * tx;
                    sum[y * NOISE_W + x] += (float) ((up + (low - up) * ty) * much);
                }
            }
            much *= 0.55;
        }
        float least = Float.MAX_VALUE;
        float most = 0;
        for (float f : sum) {
            least = Math.min(least, f);
            most = Math.max(most, f);
        }
        for (int i = 0; i < sum.length; i++) {
            sum[i] = (sum[i] - least) / (most - least);
        }
        return sum;
    }

    /** The cloud at this place, from 0 to 1 over the whole picture. */
    private static double at(float[] field, double nx, double ny) {
        double x = nx * (NOISE_W - 1.001);
        double y = ny * (NOISE_H - 1.001);
        int i = (int) x;
        int j = (int) y;
        double tx = x - i;
        double ty = y - j;
        int o = j * NOISE_W + i;
        double up = field[o] + (field[o + 1] - field[o]) * tx;
        double low = field[o + NOISE_W] + (field[o + NOISE_W + 1] - field[o + NOISE_W]) * tx;
        return up + (low - up) * ty;
    }
}
