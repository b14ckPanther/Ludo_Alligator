package View.game;

import Model.Scar;
import Model.Hunt;
import Model.Piece;
import Model.QuestionLevel;
import Model.Square;
import View.ui.Anim;
import View.ui.Quality;
import View.ui.Sfx;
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
 * <p>The alligator is a 3D body that {@link AlligatorPainter} bends and lights. It walks round the board on the
 * frame, so it never hides a piece, and comes onto the board only to bite. Like the pieces, it is shown behind the
 * model while an animation runs.
 */
final class HuntLayer implements BoardLayer {
    private static final double JAW_OPEN = 0.62;
    private static final int STRIKE_MS = 420;
    private static final String GROWL = "hunt/growl";
    private static final String BITE = "hunt/bite";
    private static final String HURT = "hunt/hurt";
    private static final String ROAR = "hunt/roar";
    private static final String STEPS = "hunt/steps";
    static final List<String> SOUNDS = List.of(GROWL, BITE, HURT, ROAR, STEPS);
    private static final Color RED = new Color(0xFF2A1F);
    private static final Color EYES = new Color(0xFFB030);
    /** The dark is painted small and stretched: it has no sharp edges anyway. */
    private static final int DARK_SCALE = 6;

    private final BoardView view;
    private final Hunt hunt;
    private final List<Square> ring;
    private final AlligatorModel model = AlligatorModel.load();
    private final AlligatorPainter alligator;
    private final CardPicture bodyOnCard = new CardPicture();
    private final CardPicture shadowOnCard = new CardPicture();
    private String bodyOf = "";
    /** The body was drawn new for this picture. */
    private boolean fresh;
    private boolean outside;
    /** How far the mouth is open, in radians. */
    private double jaw;
    /** Goes from 0 to 1 while the cut of a right answer is seen. */
    private double strike = 1;
    private final Set<Integer> water = new TreeSet<>();
    private final Set<Integer> holes = new TreeSet<>();
    private double waterRise = 1;
    private double breaking = 1;
    private double dark;
    /** Where its nose is on the way round the board; it only grows. */
    private double place;
    /** How far it has come onto the board; a little less than 0 while it crouches. */
    private double reach;
    /** The way to the piece it attacks, or null. */
    private HuntPath attack;
    private HuntPath lastAttack;
    private Point2D.Double target;
    /** The place of its last attack. */
    private Point2D.Double bitten = new Point2D.Double();
    private double look;
    private double lookedAt;
    /** It shakes what it has caught. */
    private double shaking;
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
        place = hunt.side() * HuntPath.SIDE;
        alligator = new AlligatorPainter(model);
    }

    /** It comes with the scars of the last hunt. */
    /** Its body, with the scars. */
    AlligatorModel model() {
        return model;
    }

    void remember(List<Scar> scars) {
        model.cut(scars);
        Sfx.get().playClip(GROWL, 0.8f);
    }

    // ------------------------------------------------------------------ what happens

    /** Walks round the board to the resting place some sides further. */
    void walk(int sides, double pace, Runnable done) {
        double from = place;
        double to = from + sides * HuntPath.SIDE;
        Sfx.get().playClip(STEPS, 0.8f);
        animate((int) ((900 + 1000 * Math.abs(sides)) * pace), Anim.Ease.IN_OUT_CUBIC, t -> {
            place = from + (to - from) * t;
            speed = Math.sin(Math.PI * t);
        }, () -> {
            speed = 0;
            done.run();
        });
    }

    /** It goes under water next to the board, and nobody sees it any more. */
    void dive(Runnable done) {
        Sfx.get().playClip(STEPS, 0.6f);
        animate(900, Anim.Ease.IN_OUT_CUBIC, t -> up = 1 - t, done);
    }

    /** It comes up at this side. */
    void surface(int side, Runnable done) {
        place = side * HuntPath.SIDE;
        Sfx.get().playClip(GROWL, 1f);
        animate(900, Anim.Ease.IN_OUT_CUBIC, t -> up = t, done);
    }

    /** For one picture: it lies on the board as in its last bite, or is back at its side. */
    void asItBit(boolean on) {
        attack = on ? lastAttack : null;
        reach = attack == null ? 0 : attack.length() - 0.25;
        jaw = attack == null ? 0 : JAW_OPEN * 0.6;
    }

    /** It lies at this side at once. */
    void standAt(int side) {
        place = side * HuntPath.SIDE;
        view.refresh();
    }

    /** Marks the square of the next bite, or none. */
    void aim(Integer square) {
        target = square == null ? null : point(square);
        view.refresh();
    }

    /**
     * It sees the piece on this square, crouches, shoots onto the board, bites, shakes it and drags it off backwards.
     *
     * @param bite called when the mouth closes
     */
    void attack(int square, Runnable bite, Runnable done) {
        target = point(square);
        bitten = target;
        HuntPath way = new HuntPath((int) Math.round(place / HuntPath.SIDE), target);
        attack = way;
        lastAttack = way;
        Sfx.get().playClip(GROWL, 1f);
        animate(850, Anim.Ease.OUT_CUBIC, t -> {
            reach = -0.55 * t;
            jaw = 0.16 * t;
        }, () -> {
            Sfx.get().playClip(BITE, 1.1f);
            view.hit(target, 1.25, 1.3);
            animate(380, Anim.Ease.OUT_CUBIC, t -> {
                reach = Anim.lerp(-0.55, way.length(), t);
                speed = 1 - t;
                jaw = t < 0.8 ? JAW_OPEN * Math.min(1, t * 3) : JAW_OPEN * (1 - t) * 5;
            }, () -> {
                jaw = 0;
                bite.run();
                shakeAndLeave(way, done);
            });
        });
    }

    private void shakeAndLeave(HuntPath way, Runnable done) {
        animate(520, Anim.Ease.LINEAR, t -> shaking = Math.sin(t * Math.PI * 6) * (1 - t), () -> {
            shaking = 0;
            target = null;
            animate(950, Anim.Ease.IN_OUT_CUBIC, t -> {
                reach = way.length() * (1 - t);
                speed = 0.7 * Math.sin(Math.PI * t);
            }, () -> {
                reach = 0;
                speed = 0;
                attack = null;
                done.run();
            });
        });
    }

    /** Colors the squares near the alligator while somebody rolls or picks. */
    void showLevels(boolean on) {
        levels = on;
        view.refresh();
    }

    void hit() {
        Sfx.get().playClip(HURT, 1f);
        Anim.run(700, Anim.Ease.LINEAR, t -> hurt = 1 - t);
        Anim.run(STRIKE_MS, Anim.Ease.LINEAR, t -> strike = t);
    }

    void flood(Set<Integer> squares, Runnable done) {
        water.addAll(squares);
        animate(900, Anim.Ease.OUT_CUBIC, t -> waterRise = t, done);
    }

    void breakSquares(Set<Integer> squares, Runnable done) {
        Sfx.get().playClip(ROAR, 1.2f);
        Anim.run(1900, Anim.Ease.LINEAR, t -> jaw = JAW_OPEN * Math.sin(Math.PI * t));
        holes.addAll(squares);
        animate(1100, Anim.Ease.OUT_CUBIC, t -> {
            breaking = t;
            dark = t;
        }, done);
    }

    /** It is beaten: it sinks for good, and the light comes back. */
    void sink(Runnable done) {
        double wasDark = dark;
        double wasUp = up;
        animate(1300, Anim.Ease.IN_OUT_CUBIC, t -> {
            up = wasUp * (1 - t);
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
        return way(place + reach - 0.9);
    }

    private Point2D.Double way(double at) {
        return attack == null ? HuntPath.round(at) : attack.at(at);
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
        if (target != null) {
            paintTarget(g, t);
        }
        if (isSeen()) {
            pose(g, t);
            put(g, shadowOnCard, alligator.shadow(), alligator.shadowLeft(), alligator.shadowTop(),
                    alligator.shadowScale(), fresh);
        }
        g.dispose();
    }

    /** While it is outside of the window it can't lie on the board too. */
    void setOutside(boolean outside) {
        this.outside = outside;
        bodyOf = null;
    }

    private boolean isSeen() {
        return !gone && !outside && up > 0.01;
    }

    @Override
    public double row() {
        if (attack != null && reach > 0.8) {
            return bitten.x > 6 && bitten.x < 9 ? bitten.y : 7.5;
        }
        return headPoint().y > 12 ? 99 : -9;
    }

    @Override
    public void paintStanding(Graphics2D g0) {
        if (!isSeen()) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        put(g, bodyOnCard, alligator.picture(), alligator.left(), alligator.top(), alligator.scale(), fresh);
        if (dark <= 0.01) {
            paintEyes(g, 0.4 + 0.2 * Math.sin(view.time() * 2.2));
        }
        g.dispose();
    }

    /** The square it is looking at, before it jumps. */
    private void paintTarget(Graphics2D g, double t) {
        for (int ring = 0; ring < 2; ring++) {
            g.setStroke(new BasicStroke((float) (view.cell() * (ring == 0 ? 0.13 : 0.05))));
            g.setColor(Theme.alpha(RED, ring == 0 ? 0.35f : 0.95f));
            g.draw(view.disc(target.x, target.y, 0.55 + 0.08 * Math.sin(t * 14)));
        }
    }

    /** While a player rolls or picks, every side has the color of its question: red hard, yellow medium, green easy. */
    private void paintLevels(Graphics2D g, double t) {
        if (busy || gone || !levels) {
            return;
        }
        float beat = (float) (0.78 + 0.22 * Math.sin(t * 3));
        for (int i = 0; i < ring.size(); i++) {
            if (holes.contains(i)) {
                continue;
            }
            Square s = ring.get(i);
            QuestionLevel level = hunt.levelAt(i);
            boolean near = level == QuestionLevel.HARD;
            Color c = near ? RED : Theme.level(level);
            Shape square = view.lay(new Rectangle2D.Double(s.col() + 0.07, s.row() + 0.07, 0.86, 0.86));
            g.setColor(Theme.alpha(c, near ? 0.42f * beat : 0.27f));
            g.fill(square);
            g.setStroke(new BasicStroke((float) (view.cell() * (near ? 0.07 : 0.045))));
            g.setColor(Theme.alpha(c, near ? 0.95f * beat : 0.8f));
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

    /** Bends the body for this moment. {@link #fresh} says if there is a new picture. */
    private void pose(Graphics2D g, double t) {
        boolean lively = Quality.particles();
        // while it only lies there, thirty pictures a second are enough
        double now = !lively ? 0 : isBusy() ? t : Math.floor(t * 30) / 30;
        double pixels = Math.min(2, Math.max(1, g.getTransform().getScaleX()));
        double[][] camera = view.camera3D();
        String key = place + "/" + reach + "/" + shaking + "/" + up + "/" + jaw + "/" + hurt + "/" + now + "/" + pixels
                + "/" + Arrays.deepToString(camera);
        fresh = !key.equals(bodyOf);
        if (!fresh) {
            return;
        }
        bodyOf = key;
        double nose = place + reach;
        look += (wantedLook(nose, now, lively) - look) * (lively ? Anim.clamp01((now - lookedAt) * 5) : 1);
        lookedAt = now;
        // now and then it opens its mouth a little, as if it tasted the air
        double yawn = lively ? 0.3 * Math.pow(Math.max(0, Math.sin(now * 0.55)), 12) : 0;
        double roar = Math.max(Math.max(jaw, hurt * 0.5), busy ? 0 : yawn);
        alligator.draw(new AlligatorPainter.Pose(this::way, nose, 1 - up, nose * 4.6 + now * 1.3, speed,
                lively ? 0.05 + 0.06 * speed : 0, roar, look + shaking * 0.8 + hurt * 0.35 * Math.sin(now * 38),
                hurt * hurt * 0.8, lively ? Math.sin(now * 1.9) : 0), camera, pixels);
    }

    /** It watches the nearest piece on its side, and looks around if there is none. */
    private double wantedLook(double nose, double now, boolean lively) {
        if (speed > 0.05 || !lively) {
            return 0;
        }
        Point2D.Double neck = way(nose - 2.2);
        Point2D.Double prey = target;
        for (Piece piece : target != null ? List.<Piece>of() : view.table.pieces()) {
            if (!view.table.isHidden(piece)) {
                Point2D.Double p = view.pointOf(piece);
                if (p.distance(neck) < 7 && (prey == null || p.distance(neck) < prey.distance(neck))) {
                    prey = p;
                }
            }
        }
        if (prey == null) {
            return 0.3 * Math.sin(now * 0.7);
        }
        Point2D.Double ahead = way(nose);
        double turn = Math.atan2(ahead.y - neck.y, ahead.x - neck.x) - Math.atan2(prey.y - neck.y, prey.x - neck.x);
        return Math.max(-0.75, Math.min(0.75, Math.atan2(Math.sin(turn), Math.cos(turn))));
    }

    private static void put(Graphics2D g, CardPicture card, BufferedImage picture, double x, double y, double scale,
                            boolean changed) {
        AffineTransform at = AffineTransform.getTranslateInstance(x, y);
        at.scale(1 / scale, 1 / scale);
        g.drawImage(card.of(picture, g.getDeviceConfiguration(), changed), at, null);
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
            over.drawImage(nightOnCard.of(night, over.getDeviceConfiguration(), isNew), 0, 0, view.getWidth(),
                    view.getHeight(), null);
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
        lights.add(headPoint());
        String now = w + "/" + h + "/" + dark + "/" + (up > 0.5) + "/" + view.at(0, 0) + lights;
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
        if (up > 0.5) { // under water it gives no light
            light(g, lights.get(lights.size() - 1), 1.7, 0.6f);
        }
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
