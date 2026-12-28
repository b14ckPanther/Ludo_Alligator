package View.game;

import Model.DiceRoll;
import Model.MultiplierDie;
import View.ui.Anim;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The dice in the hand of the player: they hang on the mouse, and when it lets go they fly over the board and stop
 * on what the game rolled. It lies over the board and the side panel and lets every click through.
 */
final class ThrowLayer extends JComponent {
    /** The speed of the hand is measured over its last moments. */
    private static final long HAND_NANOS = 90_000_000;
    private static final double SIDE_BY_SIDE = 1.25;
    /** A die on the board is this many squares wide. */
    private static final double DIE = 1.5;
    private static final int LIES_MILLIS = 650;

    private record Held(double x, double y, long at) { }

    private final BoardView board;
    private final Deque<Held> path = new ArrayDeque<>();
    private MultiplierDie multiplier = MultiplierDie.NONE;
    private double inHand;
    private double shaken;
    private boolean holding;
    /** The hand let go, and the game says now what was rolled. */
    private boolean thrown;
    private DieThrow[] ways;
    private DiceRoll roll;
    private double time;
    private float seen = 1;
    private Anim.Tween running;
    private Rectangle last = new Rectangle();

    ThrowLayer(BoardView board) {
        this.board = board;
        setOpaque(false);
        setVisible(false);
    }

    /** Clicks go to what lies under the dice. */
    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    boolean isHolding() {
        return holding;
    }

    /** True from letting go until the game rolled. */
    boolean isThrown() {
        return thrown;
    }

    /** True from the roll of the game until the dice are put away. */
    boolean isFlying() {
        return roll != null;
    }

    /** @param size how wide a die is in the hand, in pixels */
    void take(Point at, double size, MultiplierDie second) {
        drop();
        multiplier = second;
        inHand = size;
        shaken = 0;
        holding = true;
        setVisible(true);
        move(at);
    }

    void move(Point at) {
        if (!holding) {
            return;
        }
        long now = System.nanoTime();
        Held before = path.peekLast();
        if (before != null) {
            double way = Math.hypot(at.x - before.x(), at.y - before.y());
            int side = (int) (shaken / 260);
            shaken += way;
            if ((int) (shaken / 260) != side) {
                Sfx.get().play(Sfx.Sound.DICE_RATTLE, 0.35f, 1.1f);
            }
        }
        path.addLast(new Held(at.x, at.y, now));
        while (path.size() > 2 && now - path.peekFirst().at() > HAND_NANOS) {
            path.removeFirst();
        }
        changed();
    }

    /** The hand lets go. The dice wait in the air until {@link #fly}, which comes at once. */
    void letGo(Point at) {
        move(at);
        holding = false;
        thrown = true;
        ways = new DieThrow[multiplier == MultiplierDie.NONE ? 1 : 2];
        Held from = path.peekFirst();
        Held to = path.peekLast();
        double seconds = Math.max(0.016, (System.nanoTime() - from.at()) / 1e9);
        double cell = board.cellAt(board.boardSize() / 2.0, board.boardSize() / 2.0);
        double vx = (to.x() - from.x()) / seconds / cell;
        double vy = (to.y() - from.y()) / seconds / cell;
        Point2D.Double start = onBoard(to.x(), to.y());
        ways[0] = new DieThrow(start.x, start.y, vx, vy, board.boardSize(), DIE / 2);
        if (ways.length == 2) {
            Point2D.Double second = onBoard(to.x() + inHand * SIDE_BY_SIDE, to.y());
            ways[1] = DieThrow.beside(ways[0], second.x, second.y, vx, vy, board.boardSize(), DIE / 2);
        }
    }

    /** The place under this pixel, kept near the board: far above it the picture shows the wall. */
    private Point2D.Double onBoard(double x, double y) {
        Point2D.Double p = board.toBoard(x - board.getX(), y - board.getY());
        double far = board.boardSize() + 6;
        return new Point2D.Double(Math.max(-6, Math.min(far, p.x)), Math.max(-3, Math.min(far, p.y)));
    }

    /** The dice fly and stop on this roll, lie there for a moment, and then {@code done} runs. */
    void fly(DiceRoll rolled, Runnable done) {
        thrown = false;
        roll = rolled;
        time = 0;
        seen = 1;
        double seconds = 0;
        for (DieThrow way : ways) {
            seconds = Math.max(seconds, way.seconds());
        }
        double whole = seconds;
        int[] heard = new int[ways.length];
        running = Anim.run((int) (whole * 1000), Anim.Ease.LINEAR, t -> {
            time = t * whole;
            for (int i = 0; i < ways.length; i++) {
                while (heard[i] < ways[i].knocks().size() && ways[i].knocks().get(heard[i]).seconds() <= time) {
                    double force = ways[i].knocks().get(heard[i]++).force();
                    Sfx.get().play(Sfx.Sound.DICE_LAND, (float) (0.25 + 0.75 * force), (float) (1.12 - 0.2 * force));
                }
            }
            changed();
        }, () -> running = Anim.delay(LIES_MILLIS, () -> {
            running = Anim.run(180, Anim.Ease.LINEAR, t -> {
                seen = (float) (1 - t);
                changed();
            }, this::drop);
            done.run();
        }));
    }

    /** Puts the dice away at once. */
    void drop() {
        if (running != null) {
            running.cancel();
            running = null;
        }
        holding = false;
        thrown = false;
        ways = null;
        roll = null;
        path.clear();
        if (isVisible()) {
            setVisible(false);
        }
    }

    /** Only the place of the dice is painted again, the rest of the window stays as it is. */
    private void changed() {
        Rectangle now = area();
        repaint(last.isEmpty() ? now : now.union(last));
        last = now;
    }

    private Rectangle area() {
        Rectangle out = new Rectangle();
        int dice = multiplier == MultiplierDie.NONE ? 1 : 2;
        for (int i = 0; i < dice; i++) {
            double x;
            double y;
            double size;
            double high = 0;
            if (ways == null) {
                Held hand = path.peekLast();
                if (hand == null) {
                    return out;
                }
                x = hand.x() + i * inHand * SIDE_BY_SIDE;
                y = hand.y();
                size = inHand;
            } else {
                DieThrow.Moment m = ways[i].at(time);
                Point2D.Double p = place(m);
                x = p.x;
                y = p.y;
                size = sizeAt(i, m);
                high = m.height() * size / DIE;
            }
            int r = (int) (size * 1.2);
            Rectangle one = new Rectangle((int) x - r, (int) (y - high) - r, 2 * r, (int) high + 2 * r);
            out = i == 0 ? one : out.union(one);
        }
        return out;
    }

    private Point2D.Double place(DieThrow.Moment m) {
        Point2D.Double p = board.at(m.x(), m.y());
        return new Point2D.Double(p.x + board.getX(), p.y + board.getY());
    }

    /** From the size in the hand to the size on the board while it flies the first time. */
    private double sizeAt(int die, DieThrow.Moment m) {
        double there = board.cellAt(m.x(), m.y()) * DIE;
        double first = ways[die].knocks().isEmpty() ? 0.01 : ways[die].knocks().get(0).seconds();
        double t = Anim.clamp01(time / first);
        return inHand + (there - inHand) * t;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int dice = multiplier == MultiplierDie.NONE ? 1 : 2;
        for (int i = 0; i < dice; i++) {
            String kind = i == 0 ? "die" : "mult";
            if (ways == null) {
                Held hand = path.peekLast();
                if (hand == null) {
                    break;
                }
                int frame = (int) (shaken / 34 + i * 7) % DamascusArt.ROLL_FRAMES;
                double x = hand.x() + i * inHand * SIDE_BY_SIDE;
                die(g, String.format("%s-roll-%02d", kind, frame), x, hand.y(), inHand);
            } else {
                paintFlying(g, i, kind);
            }
        }
        g.dispose();
    }

    private void paintFlying(Graphics2D g0, int i, String kind) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0, Math.min(1, seen))));
        DieThrow.Moment m = ways[i].at(time);
        Point2D.Double p = place(m);
        double size = sizeAt(i, m);
        double lift = m.height() * size / DIE;
        shadow(g, p.x, p.y + size * 0.36, size * (1 + m.height() * 0.12), (int) (120 / (1 + m.height() * 0.6)));
        // the turning ends on the number of the game, just before the die lies still
        double left = ways[i].end().turned() - m.turned();
        String picture;
        if (roll != null && left < 0.05) {
            int number = i == 0 ? roll.step() : roll.multiplier();
            picture = (i == 0 ? "die" : roll.kind() == MultiplierDie.BOOST ? "boost" : "mult") + "-" + number;
        } else {
            int frame = (int) (m.turned() * DamascusArt.ROLL_FRAMES + i * 7) % DamascusArt.ROLL_FRAMES;
            picture = String.format("%s-roll-%02d", kind, frame);
        }
        die(g, picture, p.x, p.y - lift, size);
        g.dispose();
    }

    private static void shadow(Graphics2D g, double x, double y, double wide, int dark) {
        g.setColor(new Color(0, 0, 0, dark));
        g.fill(new Ellipse2D.Double(x - wide / 2, y - wide * 0.1, wide, wide * 0.2));
    }

    private static void die(Graphics2D g, String name, double x, double y, double size) {
        BufferedImage picture = DamascusArt.small(name);
        double k = size * 1.72 / picture.getWidth();
        g.drawImage(picture, new AffineTransform(k, 0, 0, k, x - picture.getWidth() * k / 2, y - picture.getHeight() * k / 2), null);
    }
}
