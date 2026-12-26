package View.game;

import Model.Scar;
import View.ui.Theme;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * The 3D body of the alligator: points, triangles, its painted skin and the direction of every scale.
 * It lies straight, tail at x = 0 and nose at x = {@link #LENGTH}; y is its left side and z is up. One unit is one square.
 */
final class AlligatorModel {
    static final float LENGTH = 6.2f;
    /** The body is this much wider and higher than it was modelled, so it looks heavy next to the pieces. */
    static final float GIRTH = 1.5f;
    /** One unit of its length is this many squares on the board. */
    static final float SIZE = 1.18f;
    static final int LEVELS = 4;
    /** Where the cuts of every color begin: along the body and to its left. */
    private static final float[][] CUTS = {{3.75f, 0.45f}, {3.30f, 0.45f}, {2.80f, 0.42f}, {2.35f, 0.38f}};
    private static final float CUT_X = 0.28f;
    private static final float CUT_Y = -0.75f;
    private static final float CUT_WIDE = 0.034f;
    /** Only skin above this height is on the back. */
    private static final float BACK = 0.42f;
    private static final Color HEALED = new Color(0x8C6A58);
    static final int BODY = 0;
    /** Front left, front right, back left, back right. */
    static final int FIRST_LEG = 1;
    static final int JAW = 5;

    final int points;
    final float[] x;
    final float[] y;
    final float[] z;
    final float[] u;
    final float[] v;
    final byte[] bone;
    final float[] weight;
    final char[] corners;
    final int size;
    /** The skin in full size, then each time half as big: a small alligator takes a small one and has no grain. */
    final int[][] skin = new int[LEVELS][];
    final int[][] scales = new int[LEVELS][];

    private AlligatorModel(DataInputStream in) throws IOException {
        points = in.readInt();
        corners = new char[in.readInt() * 3];
        x = new float[points];
        y = new float[points];
        z = new float[points];
        u = new float[points];
        v = new float[points];
        bone = new byte[points];
        weight = new float[points];
        BufferedImage paint = DamascusArt.read("hunt/skin.jpg");
        size = paint.getWidth();
        skin[0] = paint.getRGB(0, 0, size, size, null, 0, size);
        for (int i = 0; i < skin[0].length; i++) {
            skin[0][i] = grade(skin[0][i]);
        }
        scales[0] = DamascusArt.read("hunt/normal.jpg").getRGB(0, 0, size, size, null, 0, size);
        for (int level = 1; level < LEVELS; level++) {
            skin[level] = half(skin[level - 1], size >> level - 1);
            scales[level] = half(scales[level - 1], size >> level - 1);
        }
        for (int i = 0; i < points; i++) {
            x[i] = in.readShort() / 5000f;
            y[i] = in.readShort() / 5000f * GIRTH;
            z[i] = in.readShort() / 5000f * GIRTH;
            u[i] = in.readUnsignedShort() / 65535f * (size - 1);
            v[i] = in.readUnsignedShort() / 65535f * (size - 1);
            bone[i] = in.readByte();
            weight[i] = in.readUnsignedByte() / 255f;
        }
        for (int i = 0; i < corners.length; i++) {
            corners[i] = in.readChar();
        }
    }

    /** Cuts the scars of the last hunt into the skin of the back, seen from above. */
    void cut(List<Scar> scars) {
        for (Scar scar : scars) {
            float[] at = CUTS[scar.color().ordinal()];
            int color = Theme.mix(Theme.mix(HEALED, Theme.player(scar.color()), 0.42f), Color.BLACK, 0.18f).getRGB();
            int many = scar.hits() < 3 ? 1 : scar.hits() < 6 ? 2 : 3;
            for (int i = 0; i < many; i++) {
                cut(at[0] + i * 0.15f, at[1] - i * 0.04f, color);
            }
        }
        for (int level = 1; level < LEVELS; level++) {
            skin[level] = half(skin[level - 1], size >> level - 1);
        }
    }

    /** One cut across the back. Every point of the skin near it is colored, triangle after triangle. */
    private void cut(float fromX, float fromY, int color) {
        for (int t = 0; t < corners.length; t += 3) {
            int a = corners[t];
            int b = corners[t + 1];
            int c = corners[t + 2];
            if (bone[a] != BODY || z[a] + z[b] + z[c] < 3 * BACK || Math.abs(x[a] - fromX) > 1) {
                continue;
            }
            float area = (u[b] - u[a]) * (v[c] - v[a]) - (v[b] - v[a]) * (u[c] - u[a]);
            if (Math.abs(area) < 1e-6f) {
                continue;
            }
            int v0 = (int) Math.floor(Math.min(v[a], Math.min(v[b], v[c])));
            int v1 = Math.min(size - 1, (int) Math.ceil(Math.max(v[a], Math.max(v[b], v[c]))));
            int u0 = (int) Math.floor(Math.min(u[a], Math.min(u[b], u[c])));
            int u1 = Math.min(size - 1, (int) Math.ceil(Math.max(u[a], Math.max(u[b], u[c]))));
            for (int q = v0; q <= v1; q++) {
                for (int p = u0; p <= u1; p++) {
                    float wa = ((u[b] - p) * (v[c] - q) - (v[b] - q) * (u[c] - p)) / area;
                    float wb = ((u[c] - p) * (v[a] - q) - (v[c] - q) * (u[a] - p)) / area;
                    float wc = 1 - wa - wb;
                    if (wa >= -0.02f && wb >= -0.02f && wc >= -0.02f) {
                        float deep = deep(wa * x[a] + wb * x[b] + wc * x[c] - fromX, wa * y[a] + wb * y[b] + wc * y[c] - fromY);
                        int at = q * size + p;
                        skin[0][at] = deep > 1 ? color : deep > 0 ? skin[0][at] >> 2 & 0x3F3F3F : skin[0][at];
                    }
                }
            }
        }
    }

    /** Over 1 in the middle of the cut, over 0 at its dark edge. It gets thin at both ends. */
    private static float deep(float dx, float dy) {
        float along = (dx * CUT_X + dy * CUT_Y) / (CUT_X * CUT_X + CUT_Y * CUT_Y);
        if (along <= 0 || along >= 1) {
            return 0;
        }
        float off = Math.abs(dx * CUT_Y - dy * CUT_X) / (float) Math.hypot(CUT_X, CUT_Y);
        float wide = CUT_WIDE * (float) Math.sin(Math.PI * along);
        return off < wide ? 2 : off < wide * 2 ? 1 : 0;
    }

    /** Deeper darks and richer gold than in the painting, because the light of the board is strong. */
    private static int grade(int color) {
        float r = (color >> 16 & 255) / 255f;
        float g = (color >> 8 & 255) / 255f;
        float b = (color & 255) / 255f;
        float grey = (r + g + b) / 3;
        float warm = Math.max(0, Math.min(1, (r - b) * 4f));
        float deep = Math.min(1, 0.42f + grey * 1.25f);
        float rich = 1 + 0.55f * warm;
        r = (grey + (r - grey) * rich) * deep * (0.80f + 0.32f * warm);
        g = (grey + (g - grey) * rich) * deep * (0.98f - 0.04f * warm);
        b = (grey + (b - grey) * rich) * deep * (0.84f - 0.25f * warm);
        return byteOf(r) << 16 | byteOf(g) << 8 | byteOf(b);
    }

    private static int byteOf(float part) {
        return Math.max(0, Math.min(255, Math.round(part * 255)));
    }

    private static int[] half(int[] from, int wide) {
        int w = wide / 2;
        int[] to = new int[w * w];
        for (int y = 0; y < w; y++) {
            for (int x = 0; x < w; x++) {
                int at = y * 2 * wide + x * 2;
                int color = 0;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int sum = (from[at] >> shift & 255) + (from[at + 1] >> shift & 255)
                            + (from[at + wide] >> shift & 255) + (from[at + wide + 1] >> shift & 255);
                    color |= sum / 4 << shift;
                }
                to[y * w + x] = color;
            }
        }
        return to;
    }

    static AlligatorModel load() {
        try (InputStream file = AlligatorModel.class.getResourceAsStream("/damascus/hunt/gator.mesh")) {
            if (file == null) {
                throw new IOException("Missing model hunt/gator.mesh");
            }
            return new AlligatorModel(new DataInputStream(new BufferedInputStream(file)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
