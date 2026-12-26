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
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * What The Hunt adds to the board: the alligator, water, broken squares, the dark, and the colors that say
 * how hard the question is on every square.
 *
 * <p>The alligator is a 3D body that {@link AlligatorPainter} bends along the ring and lights. Like the pieces, it is
 * shown behind the model while an animation runs.
 */
final class HuntLayer implements BoardLayer {
    /** How far its nose is in front of its square. */
    private static final double NOSE = 0.75;
    private static final double JAW_OPEN = 0.62;
    private static final int STRIKE_MS = 420;
    private static final Color RED = new Color(0xFF2A1F);
    private static final Color EYES = new Color(0xFFB030);
    /** The dark is painted small and stretched: it has no sharp edges anyway. */
    private static final int DARK_SCALE = 6;

    private final BoardView view;
    private final Hunt hunt;
    private final List<Square> ring;
    private final AlligatorPainter alligator;
    private final CardPicture bodyOnCard = new CardPicture();
    private final CardPicture shadowOnCard = new CardPicture();
    private String bodyOf = "";
    /** How far the mouth is open, in radians. */
    private double jaw;
    /** Goes from 0 to 1 while the cut of a right answer is seen. */
    private double strike = 1;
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
    private final CardPicture nightOnCard = new CardPicture();

    HuntLayer(BoardView view, Hunt hunt) {
        this.view = view;
        this.hunt = hunt;
        ring = hunt.ring();
        head = hunt.alligator();
        alligator = new AlligatorPainter(AlligatorModel.load());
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
            animate(Math.min(1900, 320 + steps * (fleeing ? 100 : 130)), Anim.Ease.IN_OUT_CUBIC, t -> {
                head = from + way * steps * t;
                speed = Math.sin(Math.PI * t);
                jaw = fleeing ? 0 : JAW_OPEN * Anim.clamp01((t - 0.35) / 0.4);
            }, () -> {
                head = path.get(steps);
                speed = 0;
                if (fleeing) {
                    done.run();
                } else {
                    // the bite
                    animate(120, Anim.Ease.LINEAR, t -> jaw = JAW_OPEN * (1 - t), done);
                }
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
        Anim.run(STRIKE_MS, Anim.Ease.LINEAR, t -> strike = t);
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
        for (int i = -3; i <= 3; i++) {
            double u = at + i * 0.3;
            int square = (int) Math.floor(u);
            Point2D.Double a = point(square);
            Point2D.Double b = point(square + 1);
            x += Anim.lerp(a.x, b.x, u - square) / 7;
            y += Anim.lerp(a.y, b.y, u - square) / 7;
        }
        return new Point2D.Double(x, y);
    }

    private void paintAlligator(Graphics2D g, double t) {
        if (up <= 0.01) {
            return;
        }
        boolean lively = Quality.particles();
        // while it only lies there, thirty pictures a second are enough
        double now = !lively ? 0 : busy || hurt > 0 ? t : Math.floor(t * 30) / 30;
        double pixels = Math.min(2, Math.max(1, g.getTransform().getScaleX()));
        double[][] camera = view.camera3D();
        String key = head + "/" + facing + "/" + up + "/" + jaw + "/" + hurt + "/" + now + "/" + pixels + "/"
                + Arrays.deepToString(camera);
        boolean changed = !key.equals(bodyOf);
        if (changed) {
            bodyOf = key;
            double roar = Math.max(jaw, hurt * 0.45);
            alligator.draw(new AlligatorPainter.Pose(this::along, head + facing * NOSE, facing, 1 - up,
                    head * facing * 5.4 + now * 1.5, speed, lively ? 0.035 + 0.075 * speed : 0, roar,
                    hurt * hurt * 0.8, lively ? Math.sin(now * 1.9) : 0), camera, pixels);
        }
        Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        put(g, shadowOnCard, alligator.shadow(), alligator.shadowLeft(), alligator.shadowTop(),
                alligator.shadowScale(), changed);
        if (up < 1) {
            paintRipples(g);
        }
        put(g, bodyOnCard, alligator.picture(), alligator.left(), alligator.top(), alligator.scale(), changed);
        if (dark <= 0.01) {
            paintEyes(g, 0.55);
        }
        if (old != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
        }
    }

    private static void put(Graphics2D g, CardPicture card, BufferedImage picture, double x, double y, double scale,
                            boolean changed) {
        AffineTransform at = AffineTransform.getTranslateInstance(x, y);
        at.scale(1 / scale, 1 / scale);
        g.drawImage(card.of(picture, g.getDeviceConfiguration(), changed), at, null);
    }

    /** Rings round the body while it goes under or comes up. */
    private void paintRipples(Graphics2D g) {
        double strong = Math.sin(Math.PI * up);
        g.setStroke(new BasicStroke((float) (view.cell() * 0.035)));
        for (int i = 0; i < 6; i++) {
            Point2D.Double p = along(head + facing * (NOSE - 0.5 - i * 0.9));
            for (int ring = 0; ring < 2; ring++) {
                g.setColor(Theme.alpha(ring == 0 ? new Color(0xF3C566) : Color.WHITE, (float) (strong * 0.4)));
                g.draw(view.disc(p.x, p.y, 0.35 + (1 - up) * 0.5 + ring * 0.22));
            }
        }
    }

    /** Two fast cuts across the head, thin at both ends. */
    private void paintStrike(Graphics2D g) {
        Point2D.Double at = view.at(headPoint().x, headPoint().y);
        double size = view.cell() * 2.3;
        for (int cut = 0; cut < 2; cut++) {
            double t = Anim.clamp01(strike * 1.5 - cut * 0.35);
            if (t <= 0 || t >= 1) {
                continue;
            }
            double grow = Math.min(1, t * 4);
            double thick = size * 0.075 * (1 - t);
            double angle = cut == 0 ? -0.62 : 0.55;
            for (int layer = 0; layer < 2; layer++) {
                double fat = layer == 0 ? thick * 2.1 : thick;
                Path2D.Double blade = new Path2D.Double();
                blade.moveTo(-size, 0);
                blade.quadTo(0, -size * 0.22 - fat, -size + 2 * size * grow, 0);
                blade.quadTo(0, -size * 0.22 + fat, -size, 0);
                AffineTransform place = AffineTransform.getTranslateInstance(at.x, at.y - view.cell() * 0.2);
                place.rotate(angle);
                g.setColor(Theme.alpha(layer == 0 ? new Color(0xFF9A2E) : Color.WHITE,
                        (float) ((1 - t * t) * (layer == 0 ? 0.55 : 0.95))));
                g.fill(place.createTransformedShape(blade));
            }
        }
    }

    /** The lanterns are out: only the squares round the pieces and the eyes of the alligator are seen. */
    @Override
    public void paintOver(Graphics2D g0) {
        if (strike < 1) {
            Graphics2D g = (Graphics2D) g0.create();
            paintStrike(g);
            g.dispose();
        }
        if (dark <= 0.01) {
            return;
        }
        Graphics2D over = (Graphics2D) g0.create();
        if (Quality.particles()) {
            boolean isNew = paintNight();
            over.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            over.drawImage(nightOnCard.of(night, over.getDeviceConfiguration(), isNew), 0, 0, view.getWidth(), view.getHeight(), null);
        } else {
            // low graphics: the same dark everywhere costs almost nothing
            over.setColor(new Color(3, 2, 6, (int) (110 * dark)));
            over.fillRect(0, 0, view.getWidth(), view.getHeight());
        }
        if (!gone) {
            paintEyes(over, dark);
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

    private void paintEyes(Graphics2D g, double bright) {
        if (up < 0.5) {
            return;
        }
        float[] eyes = alligator.eyes();
        for (int side = 0; side < 2; side++) {
            for (int glow = 4; glow >= 1; glow--) {
                double r = view.cell() * glow * 0.045;
                g.setColor(Theme.alpha(EYES, (float) (bright * 0.2)));
                g.fill(new Ellipse2D.Double(eyes[side * 2] - r, eyes[side * 2 + 1] - r, r * 2, r * 2));
            }
        }
    }
}
