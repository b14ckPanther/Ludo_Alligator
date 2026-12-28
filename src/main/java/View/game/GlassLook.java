package View.game;

import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.stream.IntStream;

/**
 * Turns a picture into dark glass: only its edges shine in gold, and a little of the old color is left behind them.
 * The room and the pieces are turned once, so drawing them costs no more than the normal pictures.
 */
final class GlassLook {
    private static final float[] GOLD = {1f, 0.83f, 0.50f};
    private static final float[] STONE = {0.62f, 0.60f, 0.60f};

    private GlassLook() {
    }

    /**
     * The room as glass.
     *
     * @param board the corners of the board in pixels of the picture; the lines are bright only there
     * @param from  from this column on the glass gets clear, so the side panel keeps its light
     * @param to    from here on nothing of it is left
     */
    static BufferedImage room(BufferedImage room, Polygon board, int from, int to) {
        int w = room.getWidth();
        int h = room.getHeight();
        int[] in = pixels(copy(room, BufferedImage.TYPE_INT_RGB));
        float[] line = lines(in, w, h, Math.max(1, w / 1400));
        float[] glow = glow(line, w, h, Math.max(2, w / 260));
        BufferedImage made = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] out = pixels(made);
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < Math.min(w, to); x++) {
                int i = y * w + x;
                boolean on = board.contains(x, y);
                float[] tint = on ? GOLD : STONE;
                float e = on ? line[i] : line[i] * 0.22f;
                float soft = on ? glow[i] * 0.26f : glow[i] * 0.05f;
                int p = in[i];
                float grey = ((p >> 16 & 255) * 0.3f + (p >> 8 & 255) * 0.59f + (p & 255) * 0.11f) / 255f;
                int argb = 0;
                for (int c = 0; c < 3; c++) {
                    float old = (p >> 16 - 8 * c & 255) / 255f;
                    float base = on ? old * 0.17f : (old * 0.35f + grey * 0.65f) * 0.34f;
                    argb = argb << 8 | part(base + tint[c] * (e * 0.60f + soft));
                }
                float clear = x < from ? 1 : 1 - (x - from) / (float) (to - from);
                out[i] = part(clear) << 24 | argb;
            }
        });
        return copy(made, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    /** A piece as glass. What was clear around it stays clear. */
    static BufferedImage piece(BufferedImage piece) {
        int w = piece.getWidth();
        int h = piece.getHeight();
        int[] in = pixels(copy(piece, BufferedImage.TYPE_INT_ARGB));
        float[] line = lines(in, w, h, 1);
        BufferedImage made = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] out = pixels(made);
        for (int i = 0; i < in.length; i++) {
            float a = (in[i] >>> 24) / 255f;
            int argb = 0;
            for (int c = 0; c < 3; c++) {
                argb = argb << 8 | part((in[i] >> 16 - 8 * c & 255) / 255f * 0.42f + GOLD[c] * line[i] * 0.85f);
            }
            out[i] = part(a * (0.62f + 0.38f * line[i])) << 24 | argb;
        }
        return copy(made, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    /** How much of an edge there is at every place, 0 to 1. */
    private static float[] lines(int[] in, int w, int h, int reach) {
        float[] light = new float[in.length];
        for (int i = 0; i < in.length; i++) {
            int p = in[i];
            float a = (p >>> 24) == 0 && (p & 0xFFFFFF) == 0 ? 0 : 1;
            // the root lifts the dark parts, so lines in the shadow are found too
            light[i] = a * (float) Math.sqrt(((p >> 16 & 255) * 0.35f + (p >> 8 & 255) * 0.5f + (p & 255) * 0.15f) / 255f);
        }
        float[] out = new float[in.length];
        IntStream.range(reach, Math.max(reach, h - reach)).parallel().forEach(y -> {
            for (int x = reach; x < w - reach; x++) {
                int i = y * w + x;
                int up = i - reach * w;
                int down = i + reach * w;
                float gx = light[up + reach] + 2 * light[i + reach] + light[down + reach]
                        - light[up - reach] - 2 * light[i - reach] - light[down - reach];
                float gy = light[down - reach] + 2 * light[down] + light[down + reach]
                        - light[up - reach] - 2 * light[up] - light[up + reach];
                float e = ((float) Math.sqrt(gx * gx + gy * gy) - 0.24f) / 1.25f;
                out[i] = Math.max(0, Math.min(1, e));
            }
        });
        return out;
    }

    /** The light around the lines: two box blurs, each with a running sum. */
    private static float[] glow(float[] from, int w, int h, int r) {
        float[] a = from;
        for (int pass = 0; pass < 2; pass++) {
            float[] src = a;
            float[] across = new float[from.length];
            IntStream.range(0, h).parallel().forEach(y -> run(src, across, y * w, 1, w, r));
            float[] both = new float[from.length];
            IntStream.range(0, w).parallel().forEach(x -> run(across, both, x, w, h, r));
            a = both;
        }
        return a;
    }

    private static void run(float[] in, float[] out, int start, int step, int n, int r) {
        float sum = 0;
        for (int k = 0; k < Math.min(r, n); k++) {
            sum += in[start + k * step];
        }
        for (int k = 0; k < n; k++) {
            if (k + r < n) {
                sum += in[start + (k + r) * step];
            }
            out[start + k * step] = sum / (2 * r + 1);
            if (k - r >= 0) {
                sum -= in[start + (k - r) * step];
            }
        }
    }

    private static int part(float v) {
        return (int) (Math.max(0, Math.min(1, v)) * 255 + 0.5f);
    }

    private static int[] pixels(BufferedImage picture) {
        return ((DataBufferInt) picture.getRaster().getDataBuffer()).getData();
    }

    /** A picture whose pixels were taken directly is never kept on the graphics card, so it is copied. */
    private static BufferedImage copy(BufferedImage from, int type) {
        BufferedImage to = new BufferedImage(from.getWidth(), from.getHeight(), type);
        Graphics2D g = to.createGraphics();
        g.drawImage(from, 0, 0, null);
        g.dispose();
        return to;
    }
}
