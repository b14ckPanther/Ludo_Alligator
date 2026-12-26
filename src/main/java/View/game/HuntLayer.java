package View.game;

import Model.Hunt;
import Model.Piece;
import Model.QuestionLevel;
import Model.Square;
import View.ui.Anim;
import View.ui.Quality;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Image;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * What The Hunt adds to the board: the alligator, water, broken squares, the dark, and the colors that say
 * how hard the question is on every square.
 *
 * <p>The alligator is one picture from above. It is cut into strips that are laid along the ring one by one,
 * so its body bends round the corners and its tail swings. Like the pieces, it is shown behind the model
 * while an animation runs.
 */
final class HuntLayer implements BoardLayer {
    /** Length of the animal in squares, and how far its nose is in front of its square. */
    private static final double LENGTH = 6.2;
    private static final double NOSE = 0.8;
    private static final int STRIPS = 60;
    private static final Color RED = new Color(0xFF2A1F);
    private static final Color EYES = new Color(0xFFB030);
    /** The dark is painted small and stretched: it has no sharp edges anyway. */
    private static final int DARK_SCALE = 6;

    private final BoardView view;
    private final Hunt hunt;
    private final List<Square> ring;
    private final BufferedImage[] strips = new BufferedImage[STRIPS];
    private double stripRatio;
    private final Set<Integer> water = new TreeSet<>();
    private final Set<Integer> holes = new TreeSet<>();
    private double waterRise = 1;
    private double breaking = 1;
    private double dark;
    /** Place of the alligator on the ring; it grows and shrinks without a jump at square 0. */
    private double head;
    private int facing = 1;
    /** 0 is under water, 1 is on the board. */
    private double up = 1;
    private double hurt;
    private double speed;
    private boolean busy;
    private boolean gone;
    private boolean levels;
    private BufferedImage night;
    private String nightOf = "";
    private VolatileImage nightOnCard;

    HuntLayer(BoardView view, Hunt hunt) {
        this.view = view;
        this.hunt = hunt;
        ring = hunt.ring();
        head = hunt.alligator();
        cut(HuntArt.alligator());
    }

    private void cut(BufferedImage whole) {
        int w = whole.getWidth();
        int h = whole.getHeight();
        stripRatio = h / (double) w;
        for (int i = 0; i < STRIPS; i++) {
            int from = i * w / STRIPS;
            int to = Math.min(w, (i + 1) * w / STRIPS + 3); // the strips overlap a little, so no gap is seen
            strips[i] = new BufferedImage(to - from, h, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = strips[i].createGraphics();
            g.drawImage(whole, -from, 0, null);
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ what happens

    /** Runs along this path. It turns round first if it looked the other way. */
    void run(List<Integer> path, boolean fleeing, Runnable done) {
        int steps = path.size() - 1;
        if (steps == 0) {
            done.run();
            return;
        }
        int way = Math.floorMod(path.get(1) - path.get(0), ring.size()) == 1 ? 1 : -1;
        Runnable go = () -> {
            double from = head;
            animate(Math.min(1700, 260 + steps * (fleeing ? 90 : 120)), Anim.Ease.IN_OUT_CUBIC, t -> {
                head = from + way * steps * t;
                speed = Math.sin(Math.PI * t);
            }, () -> {
                head = path.get(steps);
                speed = 0;
                done.run();
            });
        };
        if (way == facing) {
            go.run();
        } else {
            under(() -> facing = way, go);
        }
    }

    /** Goes under and comes up on another square. */
    void dive(int to, Runnable done) {
        under(() -> head = to, done);
    }

    private void under(Runnable meanwhile, Runnable done) {
        animate(260, Anim.Ease.LINEAR, t -> up = 1 - t, () -> {
            meanwhile.run();
            animate(300, Anim.Ease.OUT_CUBIC, t -> up = t, done);
        });
    }

    /** Colors the squares near the alligator while somebody rolls or picks. */
    void showLevels(boolean on) {
        levels = on;
        view.refresh();
    }

    void hit() {
        Anim.run(700, Anim.Ease.LINEAR, t -> hurt = 1 - t);
    }

    void flood(Set<Integer> squares, Runnable done) {
        water.addAll(squares);
        animate(900, Anim.Ease.OUT_CUBIC, t -> waterRise = t, done);
    }

    void breakSquares(Set<Integer> squares, Runnable done) {
        holes.addAll(squares);
        animate(1100, Anim.Ease.OUT_CUBIC, t -> {
            breaking = t;
            dark = t;
        }, done);
    }

    /** It is beaten: it sinks for good, and the light comes back. */
    void sink(Runnable done) {
        double wasDark = dark;
        animate(1300, Anim.Ease.IN_OUT_CUBIC, t -> {
            up = 1 - t;
            dark = wasDark * (1 - t);
        }, () -> {
            gone = true;
            done.run();
        });
    }

    private void animate(int millis, Anim.Ease ease, java.util.function.DoubleConsumer step, Runnable done) {
        busy = true;
        view.wake();
        Anim.run(millis, ease, t -> {
            step.accept(t);
            view.refresh();
        }, () -> {
            step.accept(1);
            busy = false;
            view.refresh();
            done.run();
        });
    }

    @Override
    public boolean isBusy() {
        return busy || hurt > 0;
    }

    /** The middle of a square of the ring. */
    Point2D.Double point(int square) {
        Square s = ring.get(Math.floorMod(square, ring.size()));
        return new Point2D.Double(s.col() + 0.5, s.row() + 0.5);
    }

    Point2D.Double headPoint() {
        return along(head);
    }

    // ------------------------------------------------------------------ painting

    @Override
    public void paintUnder(Graphics2D g0) {
        Graphics2D g = (Graphics2D) g0.create();
        double t = view.time();
        paintLevels(g, t);
        for (int square : water) {
            paintWater(g, square, t);
        }
        for (int square : holes) {
            paintHole(g, square);
        }
        if (!gone) {
            paintAlligator(g, t);
        }
        g.dispose();
    }

    /** While a player rolls or picks: red squares give a hard question, yellow medium, the others easy. */
    private void paintLevels(Graphics2D g, double t) {
        if (busy || gone || !levels) {
            return;
        }
        float beat = (float) (0.75 + 0.25 * Math.sin(t * 3));
        g.setStroke(new BasicStroke((float) (view.cell() * 0.07)));
        for (int i = 0; i < ring.size(); i++) {
            int far = hunt.distance(i);
            if (far == 0 || far > Hunt.MIDDLE || holes.contains(i)) {
                continue;
            }
            Square s = ring.get(i);
            Color c = hunt.levelAt(i) == QuestionLevel.HARD ? RED : Theme.level(hunt.levelAt(i));
            Shape square = view.lay(new Rectangle2D.Double(s.col() + 0.07, s.row() + 0.07, 0.86, 0.86));
            g.setColor(Theme.alpha(c, 0.34f * beat));
            g.fill(square);
            g.setColor(Theme.alpha(c, 0.85f * beat));
            g.draw(square);
        }
    }

    private void paintWater(Graphics2D g, int square, double t) {
        Square s = ring.get(square);
        Shape cell = view.lay(new Rectangle2D.Double(s.col(), s.row(), 1, 1));
        g.setColor(Theme.alpha(new Color(0x07303F), (float) (0.80 * waterRise)));
        g.fill(cell);
        Shape old = g.getClip();
        g.clip(cell);
        g.setStroke(new BasicStroke((float) (view.cell() * 0.045), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int line = 0; line < 4; line++) {
            Path2D.Double wave = new Path2D.Double();
            double y = s.row() + (line + 0.5) / 4;
            for (int i = 0; i <= 8; i++) {
                double x = s.col() + i / 8.0;
                double dy = 0.06 * Math.sin(x * 7 + t * 1.8 + line * 2.1);
                if (i == 0) {
                    wave.moveTo(x, y + dy);
                } else {
                    wave.lineTo(x, y + dy);
                }
            }
            g.setColor(Theme.alpha(line % 2 == 0 ? new Color(0x5FC6D8) : new Color(0xF0B84C),
                    (float) (waterRise * (0.35 + 0.2 * Math.sin(t * 1.3 + line + square)))));
            g.draw(view.lay(wave));
        }
        g.setClip(old);
    }

    private void paintHole(Graphics2D g, int square) {
        Square s = ring.get(square);
        Random r = new Random(square * 31L);
        double cx = s.col() + 0.5;
        double cy = s.row() + 0.5;
        double[][] edge = new double[11][];
        Path2D.Double hole = new Path2D.Double();
        for (int i = 0; i < edge.length; i++) {
            double a = i * 2 * Math.PI / edge.length;
            double d = (0.36 + r.nextDouble() * 0.12) * breaking;
            edge[i] = new double[]{cx + Math.cos(a) * d, cy + Math.sin(a) * d};
            if (i == 0) {
                hole.moveTo(edge[i][0], edge[i][1]);
            } else {
                hole.lineTo(edge[i][0], edge[i][1]);
            }
        }
        hole.closePath();
        g.setColor(new Color(6, 3, 2, 245));
        g.fill(view.lay(hole));
        g.setStroke(new BasicStroke((float) (view.cell() * 0.05), BasicStroke.CAP_ROUND, BasicStroke.JOIN_MITER));
        g.setColor(new Color(0x6B4526));
        g.draw(view.lay(hole));
        g.setColor(new Color(20, 10, 5, 220));
        g.setStroke(new BasicStroke((float) (view.cell() * 0.03)));
        for (int i = 0; i < edge.length; i += 2) {
            Path2D.Double crack = new Path2D.Double();
            crack.moveTo(edge[i][0], edge[i][1]);
            crack.lineTo(cx + (edge[i][0] - cx) * 1.4 + r.nextDouble() * 0.06, cy + (edge[i][1] - cy) * 1.4);
            g.draw(view.lay(crack));
        }
    }

    /** A point on the ring between the squares, with the corners rounded off. */
    private Point2D.Double along(double at) {
        double x = 0;
        double y = 0;
        for (int i = -2; i <= 2; i++) {
            double u = at + i * 0.32;
            int square = (int) Math.floor(u);
            Point2D.Double a = point(square);
            Point2D.Double b = point(square + 1);
            x += Anim.lerp(a.x, b.x, u - square) / 5;
            y += Anim.lerp(a.y, b.y, u - square) / 5;
        }
        return new Point2D.Double(x, y);
    }

    private void paintAlligator(Graphics2D g, double t) {
        if (up <= 0.01) {
            return;
        }
        boolean moves = Quality.particles();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Composite old = g.getComposite();
        double half = LENGTH * stripRatio / 2 * (0.6 + 0.4 * up);
        double swing = moves ? 0.05 + 0.13 * speed : 0;
        double beat = t * (2.2 + 9 * speed);
        // a soft shadow first, then the animal, from the tail to the nose
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < STRIPS; i++) {
                double s0 = i / (double) STRIPS;
                double s1 = (i + 1) / (double) STRIPS;
                Point2D.Double a = body(s0, swing, beat);
                Point2D.Double b = body(s1, swing, beat);
                double dx = b.x - a.x;
                double dy = b.y - a.y;
                double d = Math.max(1e-6, Math.hypot(dx, dy));
                // the side of the picture that is up when the nose points to the right
                double nx = dy / d * half;
                double ny = -dx / d * half;
                if (pass == 0) {
                    Path2D.Double shade = new Path2D.Double();
                    double k = 0.62 * Math.min(1, 0.25 + s0 * 1.6);
                    shade.moveTo(a.x + nx * k + 0.10, a.y + ny * k + 0.12);
                    shade.lineTo(b.x + nx * k + 0.10, b.y + ny * k + 0.12);
                    shade.lineTo(b.x - nx * k + 0.10, b.y - ny * k + 0.12);
                    shade.lineTo(a.x - nx * k + 0.10, a.y - ny * k + 0.12);
                    shade.closePath();
                    g.setColor(new Color(0, 0, 0, (int) (120 * up)));
                    g.fill(view.lay(shade));
                } else {
                    BufferedImage strip = strips[i];
                    Point2D.Double p0 = view.at(a.x + nx, a.y + ny);
                    Point2D.Double p1 = view.at(b.x + nx, b.y + ny);
                    Point2D.Double p2 = view.at(a.x - nx, a.y - ny);
                    double w = strip.getWidth() - (i < STRIPS - 1 ? 3 : 0);
                    double h = strip.getHeight();
                    g.setComposite(AlphaComposite.SrcOver.derive((float) up));
                    g.drawImage(strip, new AffineTransform((p1.x - p0.x) / w, (p1.y - p0.y) / w,
                            (p2.x - p0.x) / h, (p2.y - p0.y) / h, p0.x, p0.y), null);
                }
            }
            g.setComposite(old);
        }
        if (hurt > 0) {
            Point2D.Double c = along(head - facing * 0.8);
            g.setColor(Theme.alpha(new Color(0xFF3B30), (float) (0.55 * hurt)));
            g.fill(view.disc(c.x, c.y, 1.1 + (1 - hurt) * 0.8));
        }
    }

    /** A point of the backbone: s is 0 at the tip of the tail and 1 at the nose. */
    private Point2D.Double body(double s, double swing, double beat) {
        double u = head + facing * (NOSE - LENGTH * (1 - s));
        Point2D.Double p = along(u);
        Point2D.Double q = along(u + facing * 0.08);
        double dx = q.x - p.x;
        double dy = q.y - p.y;
        double d = Math.max(1e-6, Math.hypot(dx, dy));
        double out = Math.sin(beat - s * 5) * swing * (1.25 - s) * 2;
        return new Point2D.Double(p.x - dy / d * out, p.y + dx / d * out);
    }

    /** The lanterns are out: only the squares round the pieces and the eyes of the alligator are seen. */
    @Override
    public void paintOver(Graphics2D g0) {
        if (dark <= 0.01) {
            return;
        }
        Graphics2D over = (Graphics2D) g0.create();
        if (Quality.particles()) {
            boolean isNew = paintNight();
            over.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            over.drawImage(onCard(over.getDeviceConfiguration(), isNew), 0, 0, view.getWidth(), view.getHeight(), null);
        } else {
            // low graphics: the same dark everywhere costs almost nothing
            over.setColor(new Color(3, 2, 6, (int) (110 * dark)));
            over.fillRect(0, 0, view.getWidth(), view.getHeight());
        }
        if (!gone) {
            paintEyes(over);
        }
        over.dispose();
    }

    /** The dark with its lights. It is only painted again when a light has moved. */
    private boolean paintNight() {
        int w = Math.max(1, view.getWidth() / DARK_SCALE);
        int h = Math.max(1, view.getHeight() / DARK_SCALE);
        List<Point2D.Double> lights = new ArrayList<>();
        for (Piece piece : view.table.pieces()) {
            if (!view.table.isHidden(piece)) {
                lights.add(view.pointOf(piece));
            }
        }
        lights.add(along(head));
        String now = w + "/" + h + "/" + dark + "/" + view.at(0, 0) + lights;
        if (now.equals(nightOf)) {
            return false;
        }
        nightOf = now;
        if (night == null || night.getWidth() != w || night.getHeight() != h) {
            night = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        }
        Graphics2D g = night.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.setColor(new Color(3, 2, 6, (int) (205 * dark)));
        g.fillRect(0, 0, w, h);
        g.setComposite(AlphaComposite.DstOut);
        for (Point2D.Double p : lights.subList(0, lights.size() - 1)) {
            light(g, p, 2.3, 0.95f);
        }
        light(g, lights.get(lights.size() - 1), 1.7, 0.6f);
        g.dispose();
        return true;
    }

    /** The same picture in the memory of the graphics card: stretching it over the board is fast from there. */
    private Image onCard(GraphicsConfiguration screen, boolean isNew) {
        if (screen.getDevice().getType() != GraphicsDevice.TYPE_RASTER_SCREEN) {
            return night; // it is drawn into a picture, not on a screen
        }
        boolean fresh = nightOnCard == null || nightOnCard.getWidth() != night.getWidth()
                || nightOnCard.getHeight() != night.getHeight()
                || nightOnCard.validate(screen) == VolatileImage.IMAGE_INCOMPATIBLE;
        if (fresh) {
            nightOnCard = screen.createCompatibleVolatileImage(night.getWidth(), night.getHeight(),
                    Transparency.TRANSLUCENT);
        }
        if (fresh || isNew || nightOnCard.validate(screen) != VolatileImage.IMAGE_OK) {
            Graphics2D g = nightOnCard.createGraphics();
            g.setComposite(AlphaComposite.Src);
            g.drawImage(night, 0, 0, null);
            g.dispose();
        }
        return nightOnCard.contentsLost() ? night : nightOnCard;
    }

    private void light(Graphics2D g, Point2D.Double at, double squares, float strength) {
        Point2D.Double p = view.at(at.x, at.y);
        float r = (float) Math.max(2, view.cellAt(at.x, at.y) * squares / DARK_SCALE);
        float x = (float) (p.x / DARK_SCALE);
        float y = (float) (p.y / DARK_SCALE);
        g.setPaint(new RadialGradientPaint(x, y, r, new float[]{0f, 0.45f, 1f},
                new Color[]{Theme.alpha(Color.BLACK, strength), Theme.alpha(Color.BLACK, strength * 0.7f),
                        Theme.alpha(Color.BLACK, 0f)}));
        g.fill(new Rectangle2D.Double(x - r, y - r, r * 2, r * 2));
    }

    private void paintEyes(Graphics2D g) {
        Point2D.Double c = body(0.88, 0, 0);
        Point2D.Double n = body(0.93, 0, 0);
        double d = Math.max(1e-6, c.distance(n));
        double nx = -(n.y - c.y) / d * 0.16;
        double ny = (n.x - c.x) / d * 0.16;
        for (int side = -1; side <= 1; side += 2) {
            for (int glow = 3; glow >= 0; glow--) {
                g.setColor(Theme.alpha(glow == 0 ? Color.WHITE : EYES, (float) (dark * up * (glow == 0 ? 0.9 : 0.22))));
                g.fill(view.disc(c.x + nx * side, c.y + ny * side, 0.035 + glow * 0.05));
            }
        }
    }
}
