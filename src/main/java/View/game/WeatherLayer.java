package View.game;

import View.ui.Settings;
import View.ui.Settings.Weather;
import View.ui.Sfx;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;

/**
 * What falls and sounds while there is weather over the board. Everything is a small picture that was made before, and
 * where it is follows from the time alone, so there is nothing to keep and very little to draw. The colors of the room
 * come from {@link WeatherLook}. In the coffeehouse nothing falls: the weather is outside and sounds far away.
 */
final class WeatherLayer {
    /** With "Changing" one comes after the other; null is a clear sky. */
    static final List<Weather> ROUND = java.util.Arrays.asList(Weather.RAIN, Weather.THUNDER, Weather.RAIN, null,
            Weather.SNOW, null, Weather.SAND, null);
    static final double STAYS = 60;
    /** In the show every weather comes once, and quickly. */
    private static final List<Weather> SHOWN = List.of(Weather.RAIN, Weather.THUNDER, Weather.SNOW, Weather.SAND);
    private static final double SHOWN_FOR = 9;
    static final double FADES = 4;
    /** The game is seen as it is for a moment before the first weather comes. */
    static final double FIRST = 2;
    /** A sound of nine seconds begins again before it ends, so there is never a gap. */
    private static final double SOUND_EVERY = 7.4;
    private static final double FLASH = 0.9;
    private static final double[][] BOLT_WALK = {{0.70, 0.02, 21}, {0.52, 0.02, 34}, {0.80, 0.02, 55}};

    private final List<Weather> round;
    private final double stays;
    private final boolean changing;
    private final boolean inside;
    private final Settings.Board room;
    private final Random random = new Random(24);
    private final double[][] drops = new double[260][];
    private int turn;
    private Weather before;
    private Weather now;
    /** How far the new weather is there, from 0 to 1. */
    private double there;
    /** Nothing falls before the room has its new colors. */
    private boolean waiting = true;
    private double time;
    private double until;
    private double nextSound;
    private double startsIn = FIRST;
    /** The first sound of a weather is softer, so it comes slowly. */
    private boolean soft = true;
    private double flashAt = -9;
    private double nextFlash = 5;
    private double thunderAt = Double.MAX_VALUE;
    private int flashes;

    private final BufferedImage[] rain = {streak(46, 0.10, 0.85), streak(46, 0.10, 0.34)};
    private final BufferedImage[] storm = {streak(62, 0.26, 0.80), streak(62, 0.26, 0.36)};
    private final BufferedImage dust = streak(70, 1.42, 0.34);
    private final BufferedImage flake = flake();
    private final BufferedImage[] rings = rings();
    private final BufferedImage light = light();
    private BufferedImage haze;
    private volatile BufferedImage[] bolts = {};

    WeatherLayer(Weather chosen, Settings.Board room) {
        this(chosen == Weather.CHANGING ? ROUND : List.of(chosen), STAYS, room);
    }

    private WeatherLayer(List<Weather> round, double stays, Settings.Board room) {
        this.round = round;
        this.stays = stays;
        changing = round.size() > 1;
        now = round.get(0);
        until = stays;
        inside = room == Settings.Board.COFFEEHOUSE;
        this.room = room;
        for (int i = 0; i < drops.length; i++) {
            drops[i] = new double[]{random.nextDouble(), random.nextDouble(), random.nextDouble(), random.nextDouble() * 7};
        }
    }

    /** Rain, thunder, snow and sand, one after the other. */
    static WeatherLayer show(Settings.Board room) {
        return new WeatherLayer(SHOWN, SHOWN_FOR, room);
    }

    /** How long the whole round of the show takes, in seconds. */
    static double showSeconds() {
        return FIRST + SHOWN.size() * SHOWN_FOR;
    }

    /** True once the first weather may come. While {@code busy}, for example in the opening flight, it waits. */
    boolean mayStart(double dt, boolean busy) {
        if (startsIn > 0) {
            startsIn = busy ? FIRST : startsIn - dt;
        }
        return startsIn <= 0;
    }

    boolean isChanging() {
        return changing;
    }

    /** The weather that is there or comes now; null is a clear sky. */
    Weather now() {
        return now;
    }

    /** The room begins to change to the new weather. */
    void begin() {
        waiting = false;
    }

    double there() {
        return there;
    }

    /** True while the light of the whole room changes. */
    boolean isBusy() {
        return !waiting && there < 1 || time - flashAt < FLASH;
    }

    /** True when the room must get the colors of another weather. */
    boolean update(double dt) {
        time += dt;
        if (!waiting) {
            there = Math.min(1, there + dt / FADES);
        }
        sound();
        if (now == Weather.THUNDER && time > nextFlash) {
            flashAt = time;
            thunderAt = time + 0.5 + random.nextDouble() * 0.8;
            nextFlash = time + 9 + random.nextDouble() * 8;
            flashes++;
        }
        if (changing && time > until) {
            turn = (turn + 1) % round.size();
            until = time + stays;
            fadeSounds();
            before = now;
            now = round.get(turn);
            there = 0;
            waiting = true;
            nextSound = time + 0.5;
            nextFlash = time + 5;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ sound

    static String soundOf(Weather weather) {
        return switch (weather) {
            case RAIN, THUNDER -> "weather/rain";
            case SNOW -> "weather/wind";
            default -> "weather/sand";
        };
    }

    private void sound() {
        double far = inside ? 0.45 : 1;
        if (now != null && !waiting && time >= nextSound) {
            nextSound = time + SOUND_EVERY;
            Sfx.get().playClip(soundOf(now), (float) ((now == Weather.SNOW ? 0.14 : 0.16) * far * (soft ? 0.5 : 1)));
            soft = false;
        }
        if (time >= thunderAt) {
            thunderAt = Double.MAX_VALUE;
            Sfx.get().playClip("weather/thunder-" + flashes % 2, (float) (0.4 * far));
        }
    }

    /** The board rests: the sound dies away, and begins again when the game goes on. */
    void fadeSounds() {
        for (String name : List.of("weather/rain", "weather/wind", "weather/sand", "weather/thunder-0", "weather/thunder-1")) {
            Sfx.get().fadeClip(name);
        }
        nextSound = 0;
        soft = true;
        thunderAt = Double.MAX_VALUE;
    }

    // ------------------------------------------------------------------ painting

    /** How strong this weather is seen now. */
    private double much(Weather weather) {
        return (weather == now ? there : 0) + (weather == before ? 1 - there : 0);
    }

    /** Lightning: the light in the whole room, and behind the open gate the bolt itself. */
    void paintLight(Graphics2D g, int w, int h, double left, double top, double wide) {
        double k = flash(time - flashAt);
        if (k <= 0.01) {
            return;
        }
        Composite old = g.getComposite();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setComposite(AlphaComposite.SrcOver.derive((float) (k * (inside ? 0.16 : 0.34))));
        g.drawImage(light, (int) (left - wide * 0.4), (int) (top - wide * 0.35), (int) (wide * 1.25), (int) (wide * 1.1), null);
        if (bolts.length > 0) {
            BufferedImage bolt = bolts[flashes % bolts.length];
            double high = wide / 1.6 * WeatherLook.WALL;
            double across = (WeatherLook.GATE[1] - WeatherLook.GATE[0]) * wide;
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, k * 1.2)));
            g.drawImage(bolt, new AffineTransform(across / bolt.getWidth(), 0, 0, high / bolt.getHeight(),
                    left + WeatherLook.GATE[0] * wide, top), null);
        }
        g.setComposite(old);
    }

    /** Up at once and slowly down, and once more: never a quick flicker. */
    static double flash(double t) {
        if (t < 0 || t > FLASH) {
            return 0;
        }
        double end = Math.min(1, (FLASH - t) / 0.2);
        return Math.min(1, Math.min(1, t / 0.04) * Math.exp(-t * 7) + (t > 0.36 ? 0.7 * Math.exp(-(t - 0.36) * 6) : 0)) * end;
    }

    /** The drops that hit the board and the table, under the pieces. */
    void paintUnder(Graphics2D g, double left, double top, double wide) {
        double much = Math.min(1, much(Weather.RAIN) + much(Weather.THUNDER));
        if (inside || much <= 0) {
            return;
        }
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) (much * 0.8)));
        for (int i = 0; i < 90; i++) {
            double t = time / 0.55 + drops[i][3];
            long cycle = (long) t;
            // another place for every drop
            double u = part(drops[i][0] + cycle * 0.6180339);
            double v = part(drops[i][1] + cycle * 0.7548776);
            BufferedImage ring = rings[(int) ((t - cycle) * rings.length)];
            double size = wide * (0.009 + 0.018 * v);
            draw(g, ring, left + u * wide * 0.75, top + (0.36 + 0.64 * v) * wide / 1.6, size / ring.getWidth());
        }
        g.setComposite(old);
    }

    private static double part(double v) {
        return v - Math.floor(v);
    }

    private static void draw(Graphics2D g, BufferedImage picture, double x, double y, double scale) {
        g.drawImage(picture, new AffineTransform(scale, 0, 0, scale, x - picture.getWidth() * scale / 2,
                y - picture.getHeight() * scale / 2), null);
    }

    /** What falls in front of the pieces. {@code wall} is where the wall ends, {@code unit} 1 for the usual window. */
    void paintOver(Graphics2D g, double w, double h, double wall, double unit) {
        if (inside) {
            return;
        }
        Composite old = g.getComposite();
        for (Weather weather : new Weather[]{before == now ? null : before, now}) {
            double much = weather == null ? 0 : much(weather);
            if (much <= 0.01) {
                continue;
            }
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, much)));
            switch (weather) {
                case RAIN -> fall(g, rain, 0.10, 1350 * unit, w, h, wall, unit);
                case THUNDER -> fall(g, storm, 0.26, 1650 * unit, w, h, wall, unit);
                case SNOW -> snow(g, w, h, unit);
                default -> sand(g, w, h, unit, much);
            }
        }
        g.setComposite(old);
    }

    private void fall(Graphics2D g, BufferedImage[] streaks, double lean, double speed, double w, double h, double wall,
                      double unit) {
        double way = h + 120 * unit;
        for (double[] d : drops) {
            double y = part(d[1] + time * speed * (0.8 + d[2] * 0.4) / way) * way - 60 * unit;
            double x = part(d[0]) * (w + h * lean) - h * lean + y * lean;
            // clear against the wall, faint over the squares
            draw(g, y < wall ? streaks[0] : streaks[1], x, y, unit * (0.6 + 0.6 * d[2]));
        }
    }

    private void snow(Graphics2D g, double w, double h, double unit) {
        for (int i = 0; i < 170; i++) {
            double[] d = drops[i];
            // many far away, some near, very few just before the eyes
            double size = i < 120 ? 2.6 + 2.2 * d[2] : i < 162 ? 5 + 4 * d[2] : 14 + 10 * d[2];
            double way = h + 40 * unit;
            double y = part(d[1] + time * (22 + size * 6) * unit / way) * way - 20 * unit;
            double x = part(d[0] + time * 0.006) * (w + 60 * unit) - 30 * unit
                    + Math.sin(time * 0.7 + d[3]) * (8 + size) * unit;
            draw(g, flake, x, y, size * unit / flake.getWidth());
        }
    }

    private void sand(Graphics2D g, double w, double h, double unit, double much) {
        if (haze == null) {
            haze = haze();
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, much * 0.55)));
        double along = part(time / 26) * w * 2;
        for (int i = 0; i < 2; i++) {
            g.drawImage(haze, (int) (along - i * w * 2), 0, (int) (w * 2) + 1, (int) (h * 0.8), null);
        }
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, much)));
        for (int i = 0; i < 150; i++) {
            double[] d = drops[i];
            double way = w + 160 * unit;
            double x = part(d[0] + time * (520 + 380 * d[2]) * unit / way) * way - 80 * unit;
            draw(g, dust, x, d[1] * h + Math.sin(time * 1.3 + d[3]) * 14 * unit, unit * (0.5 + 0.7 * d[2]));
        }
    }

    // ------------------------------------------------------------------ the small pictures

    /** A thin line that is soft at both ends. */
    private static BufferedImage streak(int length, double lean, double strong) {
        int w = (int) Math.ceil(Math.abs(Math.sin(lean)) * length) + 6;
        int h = (int) Math.ceil(Math.cos(lean) * length) + 6;
        BufferedImage picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = smooth(picture);
        Color color = lean > 1 ? new Color(255, 205, 130) : new Color(190, 212, 245);
        double dx = Math.sin(lean) * length;
        double dy = Math.cos(lean) * length;
        for (int i = 0; i < 12; i++) {
            double k = (i + 0.5) / 12;
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(),
                    (int) (255 * strong * Math.sin(k * Math.PI) * (0.4 + 0.6 * k))));
            g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(3 + dx * i / 12, 3 + dy * i / 12, 3 + dx * (i + 1) / 12, 3 + dy * (i + 1) / 12));
        }
        g.dispose();
        return picture;
    }

    private static BufferedImage flake() {
        return round(28, new Color(245, 249, 255), 0.35f);
    }

    /** The blue light of lightning. */
    private static BufferedImage light() {
        return round(160, new Color(176, 198, 255), 0.30f);
    }

    private static BufferedImage round(int size, Color color, float full) {
        BufferedImage picture = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = smooth(picture);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(size / 2.0, size / 2.0), size / 2f, new float[]{0, full, 1},
                new Color[]{color, new Color(color.getRed(), color.getGreen(), color.getBlue(), 210),
                        new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fillRect(0, 0, size, size);
        g.dispose();
        return picture;
    }

    /** A ring in the water that grows and goes. */
    private static BufferedImage[] rings() {
        BufferedImage[] all = new BufferedImage[8];
        for (int i = 0; i < all.length; i++) {
            BufferedImage picture = new BufferedImage(64, 28, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = smooth(picture);
            double k = (i + 1.0) / all.length;
            g.setColor(new Color(205, 226, 255, (int) (215 * (1 - k * 0.9))));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(32 - 29 * k, 14 - 11 * k, 58 * k, 22 * k));
            g.dispose();
            all[i] = picture;
        }
        return all;
    }

    /** Clouds of sand; the right end goes on at the left one. */
    private static BufferedImage haze() {
        int w = 340;
        int h = 106;
        float[] cloud = WeatherLook.noise(22, 1.2, 3);
        BufferedImage picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double side = Math.min(1, x / 90.0);
                double a = cloud[y * 4 * 680 + x] * side + cloud[y * 4 * 680 + x + 339] * (1 - side);
                double strong = Math.max(0, a - 0.35) * 1.3 * Math.min(1, (h - y) / 60.0);
                picture.setRGB(x, y, (int) (Math.min(1, strong) * 220) << 24 | 0xD69350);
            }
        }
        return picture;
    }

    private static Graphics2D smooth(BufferedImage picture) {
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    // ------------------------------------------------------------------ the bolts

    /** Draws the bolts for the open gate, only where the sky is seen in the picture of the room. */
    void makeBolts(BufferedImage plain, double left, double top, double wide) {
        if (room != Settings.Board.SUNSET || bolts.length > 0) {
            return;
        }
        int x0 = (int) (left + WeatherLook.GATE[0] * wide);
        int y0 = Math.max(0, (int) top);
        int w = Math.min(plain.getWidth() - x0, (int) ((WeatherLook.GATE[1] - WeatherLook.GATE[0]) * wide));
        int h = (int) (wide / 1.6 * WeatherLook.WALL + top) - y0;
        if (w < 8 || h < 8) {
            return;
        }
        float[] sky = sky(plain, x0, y0, w, h);
        BufferedImage[] made = new BufferedImage[BOLT_WALK.length];
        for (int i = 0; i < made.length; i++) {
            BufferedImage bolt = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = smooth(bolt);
            Path2D.Double way = new Path2D.Double();
            walk(way, new Random((long) BOLT_WALK[i][2]), BOLT_WALK[i][0] * w, BOLT_WALK[i][1] * h, h * 0.75, w, 0);
            for (int k = 0; k < 6; k++) {
                // wide and faint to thin and white
                float[] line = {0.16f, 0.09f, 0.05f, 0.028f, 0.014f, 0.007f};
                int[] strong = {16, 26, 44, 84, 190, 255};
                g.setColor(k > 3 ? new Color(238, 243, 255, strong[k]) : new Color(130, 160, 255, strong[k]));
                g.setStroke(new BasicStroke(line[k] * w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(way);
            }
            g.dispose();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int p = bolt.getRGB(x, y);
                    bolt.setRGB(x, y, (int) ((p >>> 24) * Math.min(1, sky[y * w + x] * 1.5 + 0.06)) << 24 | p & 0xFFFFFF);
                }
            }
            made[i] = bolt;
        }
        bolts = made;
    }

    private static void walk(Path2D way, Random r, double x, double y, double to, double w, int depth) {
        way.moveTo(x, y);
        while (y < to) {
            x += (r.nextDouble() - 0.5) * w * 0.14;
            y += (0.4 + r.nextDouble() * 0.5) * w * 0.09;
            way.lineTo(x, y);
            if (depth == 0 && r.nextDouble() < 0.25) {
                walk(way, r, x, y, Math.min(to, y + w * (0.15 + 0.2 * r.nextDouble())), w, 1);
                way.moveTo(x, y);
            }
        }
    }

    /** 1 where the evening sky is seen, 0 on the houses and the doors, with soft edges. */
    private static float[] sky(BufferedImage plain, int x0, int y0, int w, int h) {
        float[] is = new float[w * h];
        int[] line = plain.getRGB(x0, y0, w, h, null, 0, w);
        for (int i = 0; i < is.length; i++) {
            int r = line[i] >> 16 & 255;
            int g = line[i] >> 8 & 255;
            int b = line[i] & 255;
            is[i] = r - b > 71 && r + g + b > 230 ? 1 : 0;
        }
        int far = Math.max(1, w / 90);
        float[] soft = new float[is.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sum = 0;
                int n = 0;
                for (int j = Math.max(0, y - far); j <= Math.min(h - 1, y + far); j++) {
                    for (int i = Math.max(0, x - far); i <= Math.min(w - 1, x + far); i++) {
                        sum += is[j * w + i];
                        n++;
                    }
                }
                soft[y * w + x] = Math.min(1, sum / n * 1.4f);
            }
        }
        return soft;
    }
}
