package View.game;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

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
