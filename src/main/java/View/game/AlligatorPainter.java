package View.game;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.function.DoubleFunction;
import java.util.stream.IntStream;

/**
 * Draws the 3D alligator into a picture: it bends the body along the ring, moves the legs and the jaw, and lights
 * every pixel with the warm light of the windows behind the board. A second small picture is its shadow.
 */
final class AlligatorPainter {
    /** How the body stands at one moment. {@code look} is how far the head turns to its left, in radians. */
    record Pose(DoubleFunction<Point2D.Double> way, double nose, double under, double step, double stride,
                double sway, double jaw, double look, double hurt, double breath) { }

    /** The four legs, the jaw, how far the head goes up and how deep the body lies. */
    private record Limbs(float[][] legs, float jawCos, float jawSin, double nod, float deep) { }

    /** One point of the model on its way to its place. The same one is used for all the points. */
    private static final class Spot {
        private float x;
        private float y;
        private float z;
        private float turnCos;
        private float turnSin;

        void take(AlligatorModel model, int i) {
            x = model.x[i];
            y = model.y[i];
            z = model.z[i];
            turnCos = 1;
            turnSin = 0;
        }
    }

    /** The part of the picture that one thread draws: the rows from {@code from} to {@code to}. */
    private record Band(int[] out, int wide, int from, int to, float hurt) { }

    private static final int BANDS = 4;
    private static final int JOINTS = 72;
    private static final int SHADOW_SCALE = 4;
    private static final int EDGE = 6;
    /** The picture is a little bigger than needed, so it is not made new for every step. */
    private static final int SPARE = 60;
    /** Here the neck begins to turn. */
    private static final float NECK = 4.3f;
    private static final float HINGE = 0.20f * AlligatorModel.GIRTH;
    /** The window light comes from behind the board, a little from the left. */
    private static final float[] SUN = unit(-0.42f, -0.62f, 0.66f);
    private static final float[] ROOM = unit(0.65f, 0.55f, 0.52f);
    private static final float[] LINEAR = new float[256];
    private static final byte[] SCREEN = new byte[4096];

    static {
        for (int i = 0; i < 256; i++) {
            LINEAR[i] = (float) Math.pow(i / 255.0, 2.2);
        }
        for (int i = 0; i < SCREEN.length; i++) {
            SCREEN[i] = (byte) Math.round(255 * Math.pow(i / (double) (SCREEN.length - 1), 1 / 2.2));
        }
    }

    private final AlligatorModel model;
    private final float[] px;
    private final float[] py;
    private final float[] depth;
    private final float[] height;
    private final float[] cos;
    private final float[] sin;
    private final float[] sx;
    private final float[] sy;
    private final float[][] joints = new float[JOINTS + 1][5];
    private final float[] eyes = new float[4];
    private float[] near = new float[0];
    private BufferedImage picture;
    private BufferedImage shadow;
    private byte[] mask = new byte[0];
    private byte[] soft = new byte[0];
    /** Where the pictures lie on the board view, in points, and how many pixels one point has. */
    private double left;
    private double top;
    private double shadowLeft;
    private double shadowTop;
    private double scale;

    AlligatorPainter(AlligatorModel model) {
        this.model = model;
        px = new float[model.points];
        py = new float[model.points];
        depth = new float[model.points];
        height = new float[model.points];
        cos = new float[model.points];
        sin = new float[model.points];
        sx = new float[model.points];
        sy = new float[model.points];
    }

    private static float[] unit(float x, float y, float z) {
        float d = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / d, y / d, z / d};
    }

    BufferedImage picture() {
        return picture;
    }

    BufferedImage shadow() {
        return shadow;
    }

    double left() {
        return left;
    }

    double top() {
        return top;
    }

    double shadowLeft() {
        return shadowLeft;
    }

    double shadowTop() {
        return shadowTop;
    }

    double scale() {
        return scale;
    }

    double shadowScale() {
        return scale / SHADOW_SCALE;
    }

    /** The two eyes on the board view: x, y, x, y. */
    float[] eyes() {
        return eyes;
    }

    /**
     * Draws the alligator in this pose.
     *
     * @param camera what {@link Projection#withHeight} gives
     * @param pixels pixels for one point of the view
     */
    void draw(Pose pose, double[][] camera, double pixels) {
        scale = pixels;
        bend(pose);
        move(pose, camera);
        float[] box = box(px, py);
        left = Math.floor(box[0]) - EDGE;
        top = Math.floor(box[1]) - EDGE;
        int w = Math.max(1, (int) Math.ceil((box[2] - left + EDGE) * scale));
        int h = Math.max(1, (int) Math.ceil((box[3] - top + EDGE) * scale));
        if (picture == null || picture.getWidth() < w || picture.getHeight() < h) {
            picture = new BufferedImage(w + SPARE, h + SPARE, BufferedImage.TYPE_INT_ARGB_PRE);
            near = new float[picture.getWidth() * picture.getHeight()];
        }
        int[] out = ((DataBufferInt) picture.getRaster().getDataBuffer()).getData();
        int wide = picture.getWidth();
        int high = picture.getHeight();
        IntStream.range(0, BANDS).parallel().forEach(band -> {
            int from = high * band / BANDS;
            int to = high * (band + 1) / BANDS;
            Arrays.fill(out, from * wide, to * wide, 0);
            Arrays.fill(near, from * wide, to * wide, Float.MAX_VALUE);
            paint(new Band(out, wide, from, to, (float) pose.hurt()));
        });
        smoothEdge(out, wide, high);
        castShadow((float) (1 - pose.under()));
    }

    // ------------------------------------------------------------------ the body moves

    /** The backbone: place and direction of every joint from the tail to the nose. */
    private void bend(Pose pose) {
        for (int i = 0; i <= JOINTS; i++) {
            double s = i / (double) JOINTS;
            double u = pose.nose() - AlligatorModel.LENGTH * AlligatorModel.SIZE * (1 - s);
            Point2D.Double p = pose.way().apply(u);
            joints[i][0] = (float) p.x;
            joints[i][1] = (float) p.y;
        }
        for (int i = 0; i <= JOINTS; i++) {
            direction(i);
        }
        // the tail swings most, the head almost not
        for (int i = 0; i <= JOINTS; i++) {
            double s = i / (double) JOINTS;
            double swing = Math.sin(pose.step() - s * 5.2) * pose.sway() * (Math.pow(1 - s, 1.4) * 1.9 + 0.10);
            joints[i][0] += (float) (joints[i][3] * swing);
            joints[i][1] -= (float) (joints[i][2] * swing);
        }
        for (int i = 0; i <= JOINTS; i++) {
            direction(i);
        }
    }

    private void direction(int i) {
        float[] a = joints[Math.max(0, i - 1)];
        float[] b = joints[Math.min(JOINTS, i + 1)];
        float dx = b[0] - a[0];
        float dy = b[1] - a[1];
        float d = Math.max(1e-6f, (float) Math.sqrt(dx * dx + dy * dy));
        joints[i][2] = dx / d;
        joints[i][3] = dy / d;
    }

    private void move(Pose pose, double[][] m) {
        Limbs limbs = limbs(pose);
        Spot p = new Spot();
        for (int i = 0; i < model.points; i++) {
            p.take(model, i);
            moveLimb(p, model.bone[i], model.weight[i], limbs);
            turnHead(p, model.bone[i], pose, limbs.nod());
            p.z -= limbs.deep();
            place(p, i, m);
        }
        placeEyes(pose, limbs, m);
    }

    /** How the legs stand and how far the jaw is open in this pose. */
    private static Limbs limbs(Pose pose) {
        float[][] legs = new float[4][];
        for (int leg = 0; leg < 4; leg++) {
            // a leg goes together with the one across
            double phase = pose.step() + (leg == 0 || leg == 3 ? 0 : Math.PI);
            double turn = Math.sin(phase) * 0.48 * pose.stride() * (leg % 2 == 0 ? 1 : -1);
            double lift = Math.max(0, Math.cos(phase)) * 0.16 * pose.stride();
            legs[leg] = new float[]{(float) Math.cos(turn), (float) Math.sin(turn), (float) lift,
                leg < 2 ? 4.50f : 3.12f, (leg % 2 == 0 ? 0.27f : -0.27f) * AlligatorModel.GIRTH};
        }
        return new Limbs(legs, (float) Math.cos(pose.jaw()), (float) Math.sin(pose.jaw()), pose.jaw() * 0.55,
                (float) (pose.under() * 1.15));
    }

    /** Moves a point of the jaw or of a leg with its bone. */
    private static void moveLimb(Spot p, int bone, float weight, Limbs limbs) {
        if (bone == AlligatorModel.JAW) {
            float dx = p.x - 5.08f;
            float dz = p.z - HINGE;
            p.x = 5.08f + dx * limbs.jawCos() + dz * limbs.jawSin();
            p.z = HINGE - dx * limbs.jawSin() + dz * limbs.jawCos();
        } else if (bone != AlligatorModel.BODY) {
            float[] leg = limbs.legs()[bone - AlligatorModel.FIRST_LEG];
            float dx = p.x - leg[3];
            float dy = p.y - leg[4];
            p.x += (dx * leg[0] - dy * leg[1] - dx) * weight;
            p.y += (dx * leg[1] + dy * leg[0] - dy) * weight;
            p.z += leg[2] * weight;
            p.turnCos = 1 + (leg[0] - 1) * weight;
            p.turnSin = leg[1] * weight;
        }
    }

    /** Turns the head to where it looks, lifts it when the jaw opens, and lets the body breathe. */
    private static void turnHead(Spot p, int bone, Pose pose, double nod) {
        if (p.x > NECK && (bone == AlligatorModel.BODY || bone == AlligatorModel.JAW)) {
            double turn = pose.look() * smooth((p.x - NECK) / 1.0);
            p.turnCos = (float) Math.cos(turn);
            p.turnSin = (float) Math.sin(turn);
            float dx = p.x - NECK;
            p.x = NECK + dx * p.turnCos - p.y * p.turnSin;
            p.y = dx * p.turnSin + p.y * p.turnCos;
        }
        if (p.x > 4.75f && nod > 0.001) {
            // the head goes up when the jaw opens
            float part = Math.min(1, (p.x - 4.75f) / 0.5f);
            p.z += (float) ((p.x - 4.75f) * Math.sin(nod) * part);
        }
        if (p.x > 2.4f && p.x < 5f && bone == AlligatorModel.BODY) {
            p.z *= 1 + (float) (pose.breath() * 0.035 * Math.sin((p.x - 2.4) / 2.6 * Math.PI));
        }
    }

    /** Lays a point along the backbone and finds where it is on the view, and its shadow too. */
    private void place(Spot p, int i, double[][] m) {
        float x = p.x;
        float y = p.y;
        float z = p.z;
        float at = Math.max(0, Math.min(JOINTS - 0.001f, x / AlligatorModel.LENGTH * JOINTS));
        int j = (int) at;
        float k = at - j;
        float[] a = joints[j];
        float[] b = joints[j + 1];
        float over = Math.max(0, x - AlligatorModel.LENGTH);
        float fx = a[2] + (b[2] - a[2]) * k;
        float fy = a[3] + (b[3] - a[3]) * k;
        float gx = a[0] + (b[0] - a[0]) * k + fy * y + fx * over;
        float gy = a[1] + (b[1] - a[1]) * k - fx * y + fy * over;
        double w = m[2][0] * gx + m[2][1] * gy + m[2][2] * z + m[2][3];
        px[i] = (float) ((m[0][0] * gx + m[0][1] * gy + m[0][2] * z + m[0][3]) / w);
        py[i] = (float) ((m[1][0] * gx + m[1][1] * gy + m[1][2] * z + m[1][3]) / w);
        depth[i] = (float) w;
        height[i] = z;
        cos[i] = fx * p.turnCos + fy * p.turnSin;
        sin[i] = fy * p.turnCos - fx * p.turnSin;
        float low = Math.max(0, z);
        float shX = gx - SUN[0] / SUN[2] * low * 0.8f;
        float shY = gy - SUN[1] / SUN[2] * low * 0.8f;
        double sw = m[2][0] * shX + m[2][1] * shY + m[2][3];
        sx[i] = (float) ((m[0][0] * shX + m[0][1] * shY + m[0][3]) / sw);
        sy[i] = (float) ((m[1][0] * shX + m[1][1] * shY + m[1][3]) / sw);
    }

    private void placeEyes(Pose pose, Limbs limbs, double[][] m) {
        for (int side = 0; side < 2; side++) {
            float wide = (side == 0 ? 0.19f : -0.19f) * AlligatorModel.GIRTH;
            float cosLook = (float) Math.cos(pose.look());
            float sinLook = (float) Math.sin(pose.look());
            float x = NECK + 1.11f * cosLook - wide * sinLook;
            float y = 1.11f * sinLook + wide * cosLook;
            int j = (int) (x / AlligatorModel.LENGTH * JOINTS);
            float gx = joints[j][0] + joints[j][3] * y;
            float gy = joints[j][1] - joints[j][2] * y;
            float z = 0.51f * AlligatorModel.GIRTH - limbs.deep() + (float) (0.6 * Math.sin(limbs.nod()));
            double w = m[2][0] * gx + m[2][1] * gy + m[2][2] * z + m[2][3];
            eyes[side * 2] = (float) ((m[0][0] * gx + m[0][1] * gy + m[0][2] * z + m[0][3]) / w);
            eyes[side * 2 + 1] = (float) ((m[1][0] * gx + m[1][1] * gy + m[1][2] * z + m[1][3]) / w);
        }
    }

    private static double smooth(double t) {
        double k = Math.max(0, Math.min(1, t));
        return k * k * (3 - 2 * k);
    }

    private static float[] box(float[] xs, float[] ys) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < xs.length; i++) {
            box[0] = Math.min(box[0], xs[i]);
            box[1] = Math.min(box[1], ys[i]);
            box[2] = Math.max(box[2], xs[i]);
            box[3] = Math.max(box[3], ys[i]);
        }
        return box;
    }

    // ------------------------------------------------------------------ pixels

    private void paint(Band band) {
        char[] corners = model.corners;
        for (int t = 0; t < corners.length; t += 3) {
            int a = corners[t];
            int b = corners[t + 1];
            int c = corners[t + 2];
            if (height[a] <= 0 && height[b] <= 0 && height[c] <= 0) {
                continue; // under the board
            }
            triangle(band, a, b, c);
        }
    }

    /** Fills the pixels of one triangle that are nearer than what is there. */
    private void triangle(Band band, int a, int b, int c) {
        float s = (float) scale;
        float ox = (float) left;
        float oy = (float) top;
        float ax = (px[a] - ox) * s;
        float ay = (py[a] - oy) * s;
        float bx = (px[b] - ox) * s;
        float by = (py[b] - oy) * s;
        float cx = (px[c] - ox) * s;
        float cy = (py[c] - oy) * s;
        float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (area >= -1e-4f) {
            return; // it looks away
        }
        int y0 = Math.max(band.from(), (int) Math.ceil(Math.min(ay, Math.min(by, cy)) - 0.5f));
        int y1 = Math.min(band.to() - 1, (int) Math.floor(Math.max(ay, Math.max(by, cy)) - 0.5f));
        int x0 = Math.max(0, (int) Math.ceil(Math.min(ax, Math.min(bx, cx)) - 0.5f));
        int x1 = Math.min(band.wide() - 1, (int) Math.floor(Math.max(ax, Math.max(bx, cx)) - 0.5f));
        float one = 1 / area;
        // how many points of the skin fall on one pixel here
        float skinArea = Math.abs((model.u[b] - model.u[a]) * (model.v[c] - model.v[a])
                - (model.v[b] - model.v[a]) * (model.u[c] - model.u[a])) / -area;
        int level = skinArea < 2 ? 0 : skinArea < 8 ? 1 : skinArea < 32 ? 2 : 3;
        for (int y = y0; y <= y1; y++) {
            float yy = y + 0.5f;
            for (int x = x0; x <= x1; x++) {
                float xx = x + 0.5f;
                float wa = ((bx - xx) * (cy - yy) - (by - yy) * (cx - xx)) * one;
                float wb = ((cx - xx) * (ay - yy) - (cy - yy) * (ax - xx)) * one;
                float wc = 1 - wa - wb;
                if (wa < 0 || wb < 0 || wc < 0) {
                    continue;
                }
                float d = wa * depth[a] + wb * depth[b] + wc * depth[c];
                int at = y * band.wide() + x;
                if (d >= near[at] || wa * height[a] + wb * height[b] + wc * height[c] < 0) {
                    continue;
                }
                near[at] = d;
                band.out()[at] = light(wa * model.u[a] + wb * model.u[b] + wc * model.u[c],
                        wa * model.v[a] + wb * model.v[b] + wc * model.v[c],
                        wa * cos[a] + wb * cos[b] + wc * cos[c], wa * sin[a] + wb * sin[b] + wc * sin[c],
                            band.hurt(), level);
            }
        }
    }

    /** The color of one point of the skin. The direction of its scale is turned with the body first. */
    private int light(float u, float v, float turnCos, float turnSin, float hurt, int level) {
        int at = ((int) (v + 0.5f) >> level) * (model.size >> level) + ((int) (u + 0.5f) >> level);
        int n = model.scales[level][at];
        float mx = ((n >> 16 & 255) - 127.5f) / 127.5f;
        float my = ((n >> 8 & 255) - 127.5f) / 127.5f;
        float nz = ((n & 255) - 127.5f) / 127.5f;
        float nx = mx * turnCos + my * turnSin;
        float ny = mx * turnSin - my * turnCos;
        float sun = Math.max(0, nx * SUN[0] + ny * SUN[1] + nz * SUN[2]);
        float room = Math.max(0, nx * ROOM[0] + ny * ROOM[1] + nz * ROOM[2]);
        float sky = 0.5f + 0.5f * nz;
        // the camera looks from the front, high up: y 0.62, z 0.78
        float facing = Math.max(0, ny * 0.62f + nz * 0.78f);
        float shineX = nx * -0.24f + ny * 0f + nz * 0.97f;
        float shine = Math.max(0, shineX);
        shine *= shine;
        shine *= shine;
        shine *= shine;
        shine *= shine;
        float rim = 1 - facing;
        rim = rim * rim * rim * (0.35f + sun);
        // two tones with a short step between them, as in the drawn scenes
        float tone = sun < 0.30f ? sun * 0.55f : sun > 0.48f ? 0.42f + (sun - 0.48f) * 1.05f
                : 0.165f + (sun - 0.30f) * 1.417f;
        int c = model.skin[level][at];
        float r = LINEAR[c >> 16 & 255];
        float g = LINEAR[c >> 8 & 255];
        float b = LINEAR[c & 255];
        float red = r * (3.9f * tone + 0.42f * room + 0.26f * sky) + 0.070f * shine + 0.30f * rim;
        float green = g * (2.9f * tone + 0.38f * room + 0.24f * sky) + 0.044f * shine + 0.150f * rim;
        float blue = b * (1.7f * tone + 0.40f * room + 0.24f * sky) + 0.018f * shine + 0.040f * rim;
        red += hurt * (0.55f + red);
        return 0xFF000000 | tone(red) << 16 | tone(green) << 8 | tone(blue);
    }

    private static int tone(float light) {
        float l = light * 1.6f;
        l = l * (1 + l * 0.12f) / (1 + l * 0.55f);
        return SCREEN[Math.max(0, Math.min(SCREEN.length - 1, (int) (l * (SCREEN.length - 1))))] & 255;
    }

    /** A thin ink line round the body, as in the drawn scenes. Its outer pixels are half see-through: no stairs. */
    private static void smoothEdge(int[] out, int wide, int high) {
        for (int y = 1; y < high - 1; y++) {
            for (int at = y * wide + 1; at < (y + 1) * wide - 1; at++) {
                if (out[at] >>> 24 != 255) {
                    continue;
                }
                int c = out[at];
                if (y > 1 && y < high - 2 && (out[at - 2] == 0 || out[at + 2] == 0 || out[at - 2 * wide] == 0
                        || out[at + 2 * wide] == 0)) {
                    c = 0xFF000000 | (c >> 2 & 0x3F3F3F) + (c >> 3 & 0x1F1F1F);
                    out[at] = c;
                }
                int open = open(out, at, wide);
                if (open > 0) {
                    int k = 256 - open * 62;
                    out[at] = 254 * k >> 8 << 24 | (c >> 16 & 255) * k >> 8 << 16 | (c >> 8 & 255) * k >> 8 << 8
                            | (c & 255) * k >> 8;
                }
            }
        }
    }

    /** How many of the four pixels next to this one are empty. */
    private static int open(int[] out, int at, int wide) {
        return (out[at - 1] == 0 ? 1 : 0) + (out[at + 1] == 0 ? 1 : 0) + (out[at - wide] == 0 ? 1 : 0)
                + (out[at + wide] == 0 ? 1 : 0);
    }

    // ------------------------------------------------------------------ shadow

    private void castShadow(float strength) {
        double s = shadowScale();
        float[] box = box(sx, sy);
        int border = 12;
        shadowLeft = Math.floor(box[0] - border / s);
        shadowTop = Math.floor(box[1] - border / s);
        int w = (int) Math.ceil((box[2] - shadowLeft) * s) + border;
        int h = (int) Math.ceil((box[3] - shadowTop) * s) + border;
        if (shadow == null || shadow.getWidth() < w || shadow.getHeight() < h) {
            shadow = new BufferedImage(w + 16, h + 16, BufferedImage.TYPE_INT_ARGB_PRE);
            mask = new byte[shadow.getWidth() * shadow.getHeight()];
            soft = new byte[mask.length];
        }
        int wide = shadow.getWidth();
        int high = shadow.getHeight();
        Arrays.fill(mask, (byte) 0);
        char[] corners = model.corners;
        for (int t = 0; t < corners.length; t += 3) {
            int a = corners[t];
            int b = corners[t + 1];
            int c = corners[t + 2];
            if (height[a] <= 0 && height[b] <= 0 && height[c] <= 0) {
                continue;
            }
            fill(wide, high, (float) ((sx[a] - shadowLeft) * s), (float) ((sy[a] - shadowTop) * s),
                    (float) ((sx[b] - shadowLeft) * s), (float) ((sy[b] - shadowTop) * s),
                    (float) ((sx[c] - shadowLeft) * s), (float) ((sy[c] - shadowTop) * s));
        }
        for (int pass = 0; pass < 2; pass++) {
            blur(mask, soft, wide, high, 1, wide);
            blur(soft, mask, high, wide, wide, 1);
        }
        int[] out = ((DataBufferInt) shadow.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < out.length; i++) {
            int alpha = (int) ((mask[i] & 255) * 0.82f * strength);
            out[i] = alpha << 24 | (3 * alpha / 255) << 16;
        }
    }

    private void fill(int wide, int high, float ax, float ay, float bx, float by, float cx, float cy) {
        int y0 = Math.max(0, (int) Math.floor(Math.min(ay, Math.min(by, cy))));
        int y1 = Math.min(high - 1, (int) Math.ceil(Math.max(ay, Math.max(by, cy))));
        int x0 = Math.max(0, (int) Math.floor(Math.min(ax, Math.min(bx, cx))));
        int x1 = Math.min(wide - 1, (int) Math.ceil(Math.max(ax, Math.max(bx, cx))));
        float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        float way = area < 0 ? -1 : 1;
        for (int y = y0; y <= y1; y++) {
            float yy = y + 0.5f;
            for (int x = x0; x <= x1; x++) {
                float xx = x + 0.5f;
                if (((bx - ax) * (yy - ay) - (by - ay) * (xx - ax)) * way >= 0
                        && ((cx - bx) * (yy - by) - (cy - by) * (xx - bx)) * way >= 0
                        && ((ax - cx) * (yy - cy) - (ay - cy) * (xx - cx)) * way >= 0) {
                    mask[y * wide + x] = (byte) 255;
                }
            }
        }
    }

    /** One soft pass along the lines; {@code next} is the step inside a line and {@code line} from line to line. */
    private static void blur(byte[] from, byte[] to, int length, int lines, int next, int line) {
        int r = 3;
        for (int l = 0; l < lines; l++) {
            int start = l * line;
            int sum = 0;
            for (int i = 0; i < r; i++) {
                sum += from[start + i * next] & 255;
            }
            for (int i = 0; i < length; i++) {
                sum += i + r < length ? from[start + (i + r) * next] & 255 : 0;
                sum -= i - r - 1 >= 0 ? from[start + (i - r - 1) * next] & 255 : 0;
                to[start + i * next] = (byte) (sum / (2 * r + 1));
            }
        }
    }
}
