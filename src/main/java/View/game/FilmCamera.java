package View.game;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The film camera, only when it is turned on in the settings: it follows a piece that walks, and goes close to a
 * capture and to the last piece that comes home. Everything moves on soft springs. At a zoom of 1 the picture is
 * exactly the one without it, whatever the camera looks at.
 */
final class FilmCamera {
    static final double FOLLOW = 1.75;
    static final double CLOSE = 2.8;
    /** Where the thing it looks at stands in the window, from the top. */
    private static final double HEIGHT = 0.56;
    private static final double IN = 9;
    private static final double BACK = 15;

    /** A number that moves to its goal without swinging. */
    private static final class Spring {
        private double now;
        private double speed;
        private double goal;

        Spring(double start) {
            set(start);
        }

        void set(double value) {
            now = value;
            goal = value;
            speed = 0;
        }

        void update(double dt, double force) {
            speed += ((goal - now) * force * force - 2 * force * speed) * dt;
            now += speed * dt;
        }
    }

    private final Spring zoom = new Spring(1);
    private final Spring roll = new Spring(0);
    /** 0: only the board, the side panel stays; 1: the whole window. */
    private final Spring wide = new Spring(0);
    private final Spring x = new Spring(0);
    private final Spring y = new Spring(0);
    private Supplier<Point2D.Double> target;
    private boolean close;
    private boolean moving;
    private final List<Runnable> waiting = new ArrayList<>();

    /** Follows this point of the window. */
    void follow(Supplier<Point2D.Double> at) {
        look(at, FOLLOW, 0, 0);
    }

    /** Goes close to this point, turned a little, over the whole window. */
    void close(Supplier<Point2D.Double> at, double turn) {
        look(at, CLOSE, turn, 1);
        close = true;
    }

    private void look(Supplier<Point2D.Double> at, double size, double turn, double width) {
        Point2D.Double p = at.get();
        if (!moving) {
            x.set(p.x);
            y.set(p.y);
        }
        target = at;
        zoom.goal = size;
        roll.goal = turn;
        wide.goal = width;
        close = false;
        moving = true;
    }

    /** Goes back to the picture everybody knows. */
    void back() {
        target = null;
        close = false;
        zoom.goal = 1;
        roll.goal = 0;
        wide.goal = 0;
    }

    /** Back at once; who waited for it is forgotten. */
    void rest() {
        back();
        waiting.clear();
        still();
    }

    private void still() {
        zoom.set(1);
        roll.set(0);
        wide.set(0);
        moving = false;
    }

    /** Runs this when the camera is back at its place, or now. */
    void whenStill(Runnable next) {
        if (moving) {
            waiting.add(next);
        } else {
            next.run();
        }
    }

    void update(double dt) {
        if (!moving) {
            return;
        }
        if (target != null) {
            Point2D.Double p = target.get();
            x.goal = p.x;
            y.goal = p.y;
        }
        double force = target == null ? BACK : IN;
        // small steps, so a late frame can't make a spring explode
        for (double left = dt; left > 0; left -= 0.008) {
            double step = Math.min(0.008, left);
            for (Spring s : List.of(zoom, roll, wide, x, y)) {
                s.update(step, force);
            }
        }
        if (target == null && Math.abs(zoom.now - 1) < 0.002 && Math.abs(wide.now) < 0.003) {
            still();
            List<Runnable> next = List.copyOf(waiting);
            waiting.clear();
            next.forEach(Runnable::run);
        }
    }

    boolean atRest() {
        return !moving;
    }

    /** True from the start of a close picture until the camera goes back. */
    boolean isClose() {
        return close;
    }

    double zoom() {
        return zoom.now;
    }

    /** How much of the whole window it takes, from 0 to 1. */
    double wide() {
        return Math.max(0, Math.min(1, wide.now));
    }

    /**
     * Moves the drawing.
     *
     * @param dx    where the drawing's own corner is in the window
     * @param board how wide the board's part of the window is
     * @param w     the width of the whole window
     */
    void apply(Graphics2D g, double dx, double dy, double board, double w, double h) {
        if (!moving) {
            return;
        }
        double z = Math.max(1, zoom.now);
        double part = board + (w - board) * wide();
        double turn = roll.now * Math.min(1, z - 1);
        double fx = part / 2;
        double fy = h * HEIGHT;
        double cos = Math.cos(turn);
        double sin = Math.abs(Math.sin(turn));
        double side = (fx * cos + fy * sin) / z;
        double cx = between(side, x.now, part - side);
        double cy = between((fy * cos + fx * sin) / z, y.now, h - ((h - fy) * cos + fx * sin) / z);
        g.translate(fx - dx, fy - dy);
        g.rotate(turn);
        g.scale(z, z);
        g.translate(dx - cx, dy - cy);
    }

    /** The picture has an end: the camera never looks over it. */
    private static double between(double least, double value, double most) {
        return least > most ? (least + most) / 2 : Math.max(least, Math.min(most, value));
    }
}
