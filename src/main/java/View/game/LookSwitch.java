package View.game;

import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.OldLook;
import View.ui.Quality;
import View.ui.Sfx;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.image.BufferedImage;
import java.util.concurrent.CompletableFuture;

/**
 * The lecturer is coming: one key turns the screen of a game into the one of
 * iteration 3, and back. The game under it goes on as it is; only what is seen
 * changes, behind a cloud of dust.
 *
 * <p>This lies over everything and is there only while the dust flies. The
 * animations of the game wait for it, so nothing is missed.
 */
final class LookSwitch extends JComponent {
    /** What the screen does for the switch. */
    interface Stage {
        /** What takes long to draw for the old look. The work it gives back may run on any thread. */
        Runnable ahead(double scale);

        /** Changes how the screen looks from now on. */
        void look(boolean old);

        /** False while a film or a scene is still there. It may be asked to end. */
        boolean isFree();
    }

    private static final int ASK_AGAIN = 60;

    private final JComponent screen;
    private final Stage stage;
    private final FrameClock clock = new FrameClock(this::tick);
    private boolean old;
    private boolean busy;
    private Dust dust;
    private long start;
    private Runnable next;

    LookSwitch(JComponent screen, Stage stage) {
        this.screen = screen;
        this.stage = stage;
        setOpaque(true); // nothing under it has to be painted
        setVisible(false);
        addMouseListener(new MouseAdapter() { }); // no clicks go through the dust
    }

    /** True while the screen has the look of iteration 3. */
    boolean isOld() {
        return old;
    }

    /** True from the key until the dust is gone. */
    boolean isBusy() {
        return busy;
    }

    void turn() {
        turn(!old, () -> { });
    }

    /** The look of today comes back if it is not there, then {@code done} runs. */
    void today(Runnable done) {
        if (busy) {
            Anim.delay(ASK_AGAIN, () -> today(done));
        } else if (old) {
            turn(false, done);
        } else {
            done.run();
        }
    }

    private void turn(boolean toOld, Runnable done) {
        if (busy) {
            return;
        }
        busy = true;
        next = done;
        begin(toOld);
    }

    private void begin(boolean toOld) {
        if (!busy) {
            return; // the screen was closed
        }
        if (!stage.isFree()) {
            Anim.delay(ASK_AGAIN, () -> begin(toOld));
            return;
        }
        boolean still = Anim.reducedMotion() || !Quality.particles() || screen.getWidth() <= 0 || !screen.isShowing();
        Sfx.get().holdMusic(toOld);
        if (still) {
            change(toOld);
            finish();
            return;
        }
        int width = screen.getWidth();
        int height = screen.getHeight();
        Runnable ahead = toOld ? stage.ahead(sharp()) : () -> { };
        // the big pictures are drawn on another thread, and the game goes on until they are there
        CompletableFuture.supplyAsync(() -> {
            ahead.run();
            return new Dust.Way(width, height);
        }).whenComplete((way, problem) -> SwingUtilities.invokeLater(
                () -> fly(toOld, way != null ? way : new Dust.Way(width, height))));
    }

    private void fly(boolean toOld, Dust.Way way) {
        if (!busy) {
            return; // the screen was closed
        }
        if (!stage.isFree()) {
            Anim.delay(ASK_AGAIN, () -> fly(toOld, way));
            return;
        }
        Sfx.get().play(Sfx.Sound.SAND);
        BufferedImage before = picture();
        change(toOld);
        BufferedImage after = picture();
        // back to today is the same film from its end to its start
        dust = new Dust(toOld ? before : after, toOld ? after : before, way);
        Anim.hold(true);
        start = 0;
        setVisible(true);
        clock.start();
    }

    private void change(boolean toOld) {
        old = toOld;
        stage.look(toOld);
        screen.validate();
        screen.repaint();
    }

    /** Pixels of the screen for one point. */
    private double sharp() {
        return screen.getGraphicsConfiguration().getDefaultTransform().getScaleX();
    }

    private BufferedImage picture() {
        double scale = sharp();
        BufferedImage out = new BufferedImage((int) Math.ceil(screen.getWidth() * scale),
                (int) Math.ceil(screen.getHeight() * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.scale(scale, scale);
        screen.paint(g);
        g.dispose();
        return out;
    }

    private void tick() {
        if (start != 0 && seconds() >= Dust.SECONDS) {
            finish();
        } else {
            repaint();
        }
    }

    private double seconds() {
        return (System.nanoTime() - start) / 1e9;
    }

    private void finish() {
        clearDust();
        busy = false;
        Runnable then = next;
        next = null;
        then.run();
    }

    private void clearDust() {
        clock.stop();
        setVisible(false);
        if (dust != null) {
            dust.close();
        }
        dust = null;
        Anim.hold(false);
    }

    /** The screen goes away. */
    void close() {
        clearDust();
        busy = false;
        next = null;
        if (old) {
            old = false;
            Sfx.get().holdMusic(false);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (dust == null) {
            return;
        }
        if (start == 0) {
            start = System.nanoTime(); // the first frame counts, not the work before it
        }
        double t = Math.min(Dust.SECONDS, seconds());
        Graphics2D g = (Graphics2D) g0.create();
        // the dust has its own colors, whatever look is under it
        dust.paint(g, old ? t : Dust.SECONDS - t, getWidth(), getHeight());
        g.dispose();
    }
}
