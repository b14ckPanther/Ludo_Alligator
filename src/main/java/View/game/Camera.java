package View.game;

import java.awt.Graphics2D;

/**
 * The camera over the Damascus board. It moves towards a place on the
 * screen, holds it for a moment and goes back. The movement is a soft
 * spring, so a new target in the middle of a move never jumps.
 */
final class Camera {
    private static final double STIFFNESS = 90;
    private static final double DAMPING = 2 * Math.sqrt(STIFFNESS);

    private double zoom = 1;
    private double speed;
    private double target = 1;
    private double hold;
    private double x;
    private double y;

    /** Moves in on this place, stays for some seconds, then goes back. */
    void push(double x, double y, double zoom, double seconds) {
        if (atRest()) {
            this.x = x;
            this.y = y;
        }
        target = zoom;
        hold = seconds;
    }

    void update(double dt) {
        hold -= dt;
        if (hold <= 0) {
            target = 1;
        }
        // small steps, so a late frame can't make the spring explode
        for (double left = dt; left > 0; left -= 0.008) {
            double step = Math.min(0.008, left);
            speed += ((target - zoom) * STIFFNESS - speed * DAMPING) * step;
            zoom += speed * step;
        }
        if (target == 1 && Math.abs(zoom - 1) < 0.0008 && Math.abs(speed) < 0.01) {
            zoom = 1;
            speed = 0;
        }
    }

    /** Back at its place at once. */
    void rest() {
        zoom = 1;
        target = 1;
        speed = 0;
        hold = 0;
    }

    boolean atRest() {
        return zoom == 1 && target == 1;
    }

    /** How far in the camera is: 0 at rest, about 1 at a zoom of 1.3. */
    double closeness() {
        return Math.max(0, Math.min(1, (zoom - 1) / 0.3));
    }

    /** Moves the drawing. (dx, dy) is where the drawing's own corner is in the camera's coordinates. */
    void apply(Graphics2D g, double dx, double dy) {
        if (zoom != 1) {
            g.translate(x - dx, y - dy);
            g.scale(zoom, zoom);
            g.translate(dx - x, dy - y);
        }
    }
}
