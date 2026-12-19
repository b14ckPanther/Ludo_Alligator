package View.ui;

import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * A very small 3D renderer for the solid shapes of the menu (the pawns and the die).
 * It fills triangles into an image with a depth buffer and works out the light
 * for every pixel, so round shapes look smooth and shiny like painted plastic.
 * The light is fixed to the camera: a strong light from the upper left, soft
 * light from the sky, and a thin bright edge all around.
 */
public final class Render3D {
    /** Direction to the main light (x right, y down, z towards the viewer). */
    private static final double[] KEY = unit(-0.46, -0.68, 0.57);
    /** Halfway between the light and the viewer, for the bright spot. */
    private static final double[] HALF = unit(KEY[0], KEY[1], KEY[2] + 1);

    // buffers kept between calls (the renderer is only used on the Swing thread)
    private static int[] colors = new int[0];
    private static float[] depths = new float[0];

    private Render3D() { }

    /** A shape made of triangles. Every corner has a place and the direction its surface looks. */
    public record Mesh(float[] at, float[] normal, int[] triangles) { }

    /** The color (rgb) of a point of the shape, so one shape can have more than one color. */
    public interface Paint {
        int at(double x, double y, double z);
    }

    /**
     * A shape that is round when seen from above, like something made on a lathe.
     * The profile is its outline from bottom to top as {radius, height} pairs.
     */
    public static Mesh lathe(double[][] profile, int segments) {
        int rings = profile.length;
        float[] at = new float[rings * segments * 3];
        float[] normal = new float[rings * segments * 3];
        for (int i = 0; i < rings; i++) {
            double[] before = profile[Math.max(0, i - 1)];
            double[] after = profile[Math.min(rings - 1, i + 1)];
            double dr = after[0] - before[0];
            double dz = after[1] - before[1];
            double len = Math.max(1e-9, Math.hypot(dr, dz));
            for (int s = 0; s < segments; s++) {
                double angle = 2 * Math.PI * s / segments;
                int k = (i * segments + s) * 3;
                at[k] = (float) (profile[i][0] * Math.cos(angle));
                at[k + 1] = (float) (profile[i][0] * Math.sin(angle));
                at[k + 2] = (float) profile[i][1];
                normal[k] = (float) (dz / len * Math.cos(angle));
                normal[k + 1] = (float) (dz / len * Math.sin(angle));
                normal[k + 2] = (float) (-dr / len);
            }
        }
        int[] triangles = new int[(rings - 1) * segments * 6];
        int t = 0;
        for (int i = 0; i < rings - 1; i++) {
            for (int s = 0; s < segments; s++) {
                int a = i * segments + s;
                int b = i * segments + (s + 1) % segments;
                int c = a + segments;
                int d = b + segments;
                triangles[t++] = a;
                triangles[t++] = b;
                triangles[t++] = c;
                triangles[t++] = b;
                triangles[t++] = d;
                triangles[t++] = c;
            }
        }
        return new Mesh(at, normal, triangles);
    }

    /** A cube with round edges and corners. half is half its side, round the radius of the edges. */
    public static Mesh roundedBox(double half, double round, int steps) {
        // more points on the round edges than on the flat middle
        double[] along = new double[steps * 2 + 2];
        for (int i = 0; i <= steps; i++) {
            along[i] = -half + round * i / steps;
            along[along.length - 1 - i] = half - round * i / steps;
        }
        int side = along.length;
        float[] at = new float[6 * side * side * 3];
        float[] normal = new float[at.length];
        int[] triangles = new int[6 * (side - 1) * (side - 1) * 6];
        int t = 0;
        double inner = half - round;
        for (int face = 0; face < 6; face++) {
            int axis = face / 2;
            double sign = face % 2 == 0 ? 1 : -1;
            for (int i = 0; i < side; i++) {
                for (int j = 0; j < side; j++) {
                    double[] p = new double[3];
                    p[axis] = sign * half;
                    p[(axis + 1) % 3] = along[i];
                    p[(axis + 2) % 3] = along[j];
                    double[] core = new double[3];
                    double[] out = new double[3];
                    for (int k = 0; k < 3; k++) {
                        core[k] = Math.max(-inner, Math.min(inner, p[k]));
                        out[k] = p[k] - core[k];
                    }
                    double[] n = unit(out[0], out[1], out[2]);
                    int v = ((face * side + i) * side + j) * 3;
                    for (int k = 0; k < 3; k++) {
                        at[v + k] = (float) (core[k] + n[k] * round);
                        normal[v + k] = (float) n[k];
                    }
                }
            }
            for (int i = 0; i < side - 1; i++) {
                for (int j = 0; j < side - 1; j++) {
                    int a = (face * side + i) * side + j;
                    int b = a + 1;
                    int c = a + side;
                    int d = c + 1;
                    triangles[t++] = a;
                    triangles[t++] = b;
                    triangles[t++] = c;
                    triangles[t++] = b;
                    triangles[t++] = d;
                    triangles[t++] = c;
                }
            }
        }
        return new Mesh(at, normal, triangles);
    }

    /**
     * Draws a shape into a new image with a see-through background.
     *
     * @param turn    3 by 3 numbers (row after row) that turn the shape towards the camera
     * @param scale   pixels for one unit of the shape
     * @param cx      where the middle of the shape lands in the image
     * @param samples how many times finer than the image the shape is worked out (smooth edges)
     */
    public static BufferedImage render(Mesh mesh, double[] turn, double scale, int width, int height,
                                       double cx, double cy, Paint paint, int samples) {
        int w = width * samples;
        int h = height * samples;
        if (colors.length < w * h) {
            colors = new int[w * h];
            depths = new float[w * h];
        }
        Arrays.fill(depths, 0, w * h, Float.NEGATIVE_INFINITY);
        double sc = scale * samples;
        float[] at = mesh.at();
        float[] nrm = mesh.normal();
        int count = at.length / 3;
        // every corner seen from the camera: place on the image, depth and surface direction
        float[] seen = new float[count * 6];
        for (int i = 0; i < count; i++) {
            double x = at[i * 3];
            double y = at[i * 3 + 1];
            double z = at[i * 3 + 2];
            double nx = nrm[i * 3];
            double ny = nrm[i * 3 + 1];
            double nz = nrm[i * 3 + 2];
            seen[i * 6] = (float) ((turn[0] * x + turn[1] * y + turn[2] * z) * sc + cx * samples);
            seen[i * 6 + 1] = (float) ((turn[3] * x + turn[4] * y + turn[5] * z) * sc + cy * samples);
            seen[i * 6 + 2] = (float) (turn[6] * x + turn[7] * y + turn[8] * z);
            seen[i * 6 + 3] = (float) (turn[0] * nx + turn[1] * ny + turn[2] * nz);
            seen[i * 6 + 4] = (float) (turn[3] * nx + turn[4] * ny + turn[5] * nz);
            seen[i * 6 + 5] = (float) (turn[6] * nx + turn[7] * ny + turn[8] * nz);
        }
        int[] tri = mesh.triangles();
        for (int t = 0; t < tri.length; t += 3) {
            int a = tri[t];
            int b = tri[t + 1];
            int c = tri[t + 2];
            double ax = seen[a * 6];
            double ay = seen[a * 6 + 1];
            double bx = seen[b * 6];
            double by = seen[b * 6 + 1];
            double px = seen[c * 6];
            double py = seen[c * 6 + 1];
            double area = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
            if (Math.abs(area) < 1e-9) {
                continue;
            }
            int x0 = Math.max(0, (int) Math.floor(Math.min(ax, Math.min(bx, px))));
            int x1 = Math.min(w - 1, (int) Math.ceil(Math.max(ax, Math.max(bx, px))));
            int y0 = Math.max(0, (int) Math.floor(Math.min(ay, Math.min(by, py))));
            int y1 = Math.min(h - 1, (int) Math.ceil(Math.max(ay, Math.max(by, py))));
            for (int y = y0; y <= y1; y++) {
                double sy = y + 0.5;
                for (int x = x0; x <= x1; x++) {
                    double sx = x + 0.5;
                    // how close the pixel is to each of the three corners (they add up to 1)
                    double wa = ((bx - sx) * (py - sy) - (by - sy) * (px - sx)) / area;
                    double wb = ((px - sx) * (ay - sy) - (py - sy) * (ax - sx)) / area;
                    double wc = 1 - wa - wb;
                    if (wa < -1e-6 || wb < -1e-6 || wc < -1e-6) {
                        continue;
                    }
                    float depth = (float) (wa * seen[a * 6 + 2] + wb * seen[b * 6 + 2] + wc * seen[c * 6 + 2]);
                    int at2 = y * w + x;
                    if (depth <= depths[at2]) {
                        continue; // something nearer is already drawn here
                    }
                    depths[at2] = depth;
                    double nx = wa * seen[a * 6 + 3] + wb * seen[b * 6 + 3] + wc * seen[c * 6 + 3];
                    double ny = wa * seen[a * 6 + 4] + wb * seen[b * 6 + 4] + wc * seen[c * 6 + 4];
                    double nz = wa * seen[a * 6 + 5] + wb * seen[b * 6 + 5] + wc * seen[c * 6 + 5];
                    int base = paint.at(wa * at[a * 3] + wb * at[b * 3] + wc * at[c * 3],
                            wa * at[a * 3 + 1] + wb * at[b * 3 + 1] + wc * at[c * 3 + 1],
                            wa * at[a * 3 + 2] + wb * at[b * 3 + 2] + wc * at[c * 3 + 2]);
                    colors[at2] = lit(base, nx, ny, nz);
                }
            }
        }
        return shrink(w, h, width, height, samples);
    }

    /** The color of a surface that looks in direction (nx, ny, nz), with all the lights on it. */
    private static int lit(int base, double nx, double ny, double nz) {
        double len = Math.max(1e-9, Math.sqrt(nx * nx + ny * ny + nz * nz));
        nx /= len;
        ny /= len;
        nz /= len;
        double towards = nx * KEY[0] + ny * KEY[1] + nz * KEY[2];
        double soft = towards * 0.5 + 0.5;
        double sky = -ny * 0.5 + 0.5;
        double light = 0.26 + 0.24 * sky + 0.62 * (0.55 * Math.max(0, towards) + 0.45 * soft * soft);
        // the bright spot of the main light
        double spot = Math.pow(Math.max(0, nx * HALF[0] + ny * HALF[1] + nz * HALF[2]), 70) * 0.85;
        // a wide soft light above is mirrored in the top of round shapes
        double mirrorUp = -2 * nz * ny;
        double mirror = smooth(0.45, 0.8, mirrorUp) * 0.14;
        // surfaces seen from the side catch light from behind
        double edge = Math.pow(1 - Math.max(0, nz), 3) * 0.34;
        double white = spot + mirror + edge * 0.7;
        int r = (int) Math.min(255, ((base >> 16) & 255) * light + 255 * white);
        int g = (int) Math.min(255, ((base >> 8) & 255) * light + 255 * white);
        int b = (int) Math.min(255, (base & 255) * light + 255 * white * 1.04);
        return (r << 16) | (g << 8) | b;
    }

    /** Makes the image smaller by the number of samples; half covered pixels get see-through edges. */
    private static BufferedImage shrink(int w, int h, int width, int height, int samples) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] out = new int[width * height];
        int all = samples * samples;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                int hit = 0;
                for (int j = 0; j < samples; j++) {
                    int row = (y * samples + j) * w + x * samples;
                    for (int i = 0; i < samples; i++) {
                        if (depths[row + i] != Float.NEGATIVE_INFINITY) {
                            int c = colors[row + i];
                            r += (c >> 16) & 255;
                            g += (c >> 8) & 255;
                            b += c & 255;
                            hit++;
                        }
                    }
                }
                if (hit > 0) {
                    out[y * width + x] = ((255 * hit / all) << 24) | ((r / hit) << 16) | ((g / hit) << 8) | (b / hit);
                }
            }
        }
        image.setRGB(0, 0, width, height, out, 0, width);
        return image;
    }

    private static double smooth(double from, double to, double v) {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static double[] unit(double x, double y, double z) {
        double len = Math.sqrt(x * x + y * y + z * z);
        return len < 1e-12 ? new double[]{0, 0, 0} : new double[]{x / len, y / len, z / len};
    }
}
