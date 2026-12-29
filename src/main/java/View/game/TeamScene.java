package View.game;

import Model.Player;
import View.ui.Anim;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;

/**
 * The two scenes of a game with teams: "Two against two" before the first roll, with two men on each side of the cut,
 * and at the end the two who win together. Space, Esc or a click goes on.
 */
final class TeamScene extends JComponent {
    enum Film { NONE, FACING, WON }

    private static final double FACING = 2.6;
    private static final double WON = 2.8;
    /** The sides meet, and then the words land. */
    private static final double MEET = 0.22;
    private static final double SLAM = 0.6;
    /** The names of the winners, and then what they did. */
    private static final double NAMES = 0.3;
    private static final double TOGETHER = 0.62;

    /** Where the cuts between the pictures are at the top and at the bottom, as parts of the width. */
    private static final double[][] CUTS = {{0.325, 0.243}, {0.5889, 0.4111}, {0.757, 0.675}};

    private final StillFrame leftHalf = new StillFrame();
    private final StillFrame rightHalf = new StillFrame();
    private Film film = Film.NONE;
    private List<Player> men = List.of();
    private double time;
    private int soundsPlayed;
    private Anim.Tween running;
    private Runnable next;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    TeamScene() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /** What lies under the scene. It is painted once, when the scene begins. */
    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    boolean isOpen() {
        return film != Film.NONE;
    }

    Film film() {
        return film;
    }

    /** Two against two: the first two of the list stand on the left. {@code done} runs at the end. */
    void face(List<Player> four, Runnable done) {
        play(Film.FACING, four, FACING, done);
    }

    /** The two who brought all their pieces home. */
    void won(Player first, Player second, Runnable done) {
        // the same man is always on the same side
        play(Film.WON, first.color().ordinal() < second.color().ordinal() ? List.of(first, second)
                : List.of(second, first), WON, done);
    }

    private void play(Film which, List<Player> players, double seconds, Runnable done) {
        close();
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        film = which;
        men = players;
        time = 0;
        soundsPlayed = 0;
        players.forEach(player -> CaptureCutIn.open("attack", player.color()));
        behind = CaptureCutIn.pictureOf(this, under);
        setVisible(true);
        next = () -> {
            close();
            done.run();
        };
        warmUp();
        running = Anim.run((int) (seconds * 1000), Anim.Ease.LINEAR, t -> {
            time = t * seconds;
            sounds();
            repaint();
        }, this::skip);
    }

    /** Makes the big pictures before the clock of the film starts, so its first frames are not lost. */
    private void warmUp() {
        if (behind == null) {
            return;
        }
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        double s = behind.getWidth() / (double) getWidth();
        g.scale(s, s);
        paintComponent(g);
        g.dispose();
    }

    private void sounds() {
        double[] at = film == Film.FACING ? new double[]{MEET, SLAM} : new double[]{0, TOGETHER};
        while (soundsPlayed < at.length && time >= at[soundsPlayed]) {
            Sfx.get().playClip(soundsPlayed == 0 ? "cutin/slash" : "cutin/slam", 0.9f);
            soundsPlayed++;
        }
    }

    /** Goes on with what comes after the scene. */
    void skip() {
        Runnable then = next;
        next = null;
        if (then != null) {
            then.run();
        }
    }

    /** Ends the scene and forgets what comes after it. */
    void close() {
        if (!isOpen()) {
            return;
        }
        film = Film.NONE;
        next = null;
        if (running != null) {
            running.cancel();
            running = null;
        }
        men = List.of();
        behind = null;
        leftHalf.clear();
        rightHalf.clear();
        setVisible(false);
        CaptureCutIn.rest();
        Memory.tidy(1000);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void paintComponent(Graphics graphics) {
        if (!isOpen()) {
            return;
        }
        Graphics2D g = Theme.quality(graphics);
        if (film == Film.FACING) {
            paintFacing(g, getWidth(), getHeight());
        } else {
            paintWon(g, getWidth(), getHeight());
        }
        g.dispose();
    }

    /** Both teams rush in from their sides, the cut opens between them, and the words land on it. */
    private void paintFacing(Graphics2D g, int w, int h) {
        if (behind != null) {
            g.drawImage(behind, 0, 0, w, h, null);
        }
        double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(time / MEET));
        double hit = Math.max(Math.max(0, 1 - Math.abs(time - MEET) / 0.2), time < SLAM ? 0 : 1 - (time - SLAM) / 0.3);
        double[] shake = CaptureCutIn.shake(h * 0.008 * Math.max(0, hit), time);
        if (time >= MEET) {
            Manga.dark(g, w, h);
        }
        g.translate(shake[0], shake[1]);
        Manga.half(g, leftHalf, -(1 - in) * w * 0.65, w, h, gs -> {
            man(gs, 0, 0.139, 0.021, 0, w, h);
            man(gs, 1, 0.410, 0.250, 0, w, h);
            cut(gs, CUTS[0], w, h);
        });
        Manga.half(g, rightHalf, (1 - in) * w * 0.65, w, h, gs -> {
            man(gs, 2, 0.604, 0.570, 0.5, w, h);
            man(gs, 3, 0.858, 0.979, 1, w, h);
            cut(gs, CUTS[2], w, h);
        });
        if (time >= MEET) {
            double grow = Anim.clamp01((time - MEET) / 0.09);
            Manga.slash(g, w * 0.594, -h * 0.04, w * (0.594 - 0.188 * grow), h * (-0.04 + 1.08 * grow), h * 0.0145);
        }
        if (time >= SLAM) {
            Manga.slam(g, Manga.letters(Words.plain("TWO AGAINST TWO"), h * 0.205, w * 0.5, h * 0.811, 0.5, w * 0.84),
                    time - SLAM, h * 0.024);
        }
        g.translate(-shake[0], -shake[1]);
        Manga.flash(g, Math.max(time >= MEET ? 0.8 * (1 - (time - MEET) / 0.09) : 0,
                time >= SLAM ? 0.5 * (1 - (time - SLAM) / 0.08) : 0), w, h);
    }

    /** One of the four, between two cuts: his eyes are at {@code x} and his name begins, ends or stands at {@code nameX}. */
    private void man(Graphics2D g, int i, double x, double nameX, double side, int w, int h) {
        double[] from = i == 0 ? new double[]{-0.02, -0.02} : CUTS[i - 1];
        double[] to = i == men.size() - 1 ? new double[]{1.02, 1.02} : CUTS[i];
        Shape place = Manga.shape(w * from[0], -h * 0.02, w * to[0], -h * 0.02, w * to[1], h * 1.02, w * from[1], h * 1.02);
        Player player = men.get(i);
        double[] eyes = eyes(player);
        Manga.picture(g, place, CaptureCutIn.face(player.color(), "attack"), eyes[0], eyes[1], w * x, h * 0.378, 1,
                i == 2, Theme.player(player.color()), 0, w, h);
        Manga.shade(g, place, h * 0.6, h);
        Manga.ink(g, Manga.letters(player.name(), h * 0.1, w * nameX, h * 0.945, side, w * (i == 0 ? 0.2 : i == 1 ? 0.145 : 0.17)), h * 0.013,
                Manga.bright(player));
    }

    /** The part of the face that is seen in a narrow picture. */
    private static double[] eyes(Player player) {
        return switch (player.color()) {
            case RED -> new double[]{0.42, 0.36};
            case GREEN -> new double[]{0.32, 0.42};
            case YELLOW -> new double[]{0.40, 0.38};
            case BLUE -> new double[]{0.64, 0.42};
        };
    }

    /** A thin white cut between two partners. */
    private static void cut(Graphics2D g, double[] at, int w, int h) {
        // a little longer than the window, in the same direction
        double lean = (at[0] - at[1]) * w * 0.02;
        Line2D line = new Line2D.Double(w * at[0] + lean, -h * 0.02, w * at[1] - lean, h * 1.02);
        g.setStroke(new BasicStroke(h * 0.009f));
        g.setColor(Manga.INK);
        g.draw(line);
        g.setStroke(new BasicStroke(h * 0.0035f));
        g.setColor(Theme.CHALK);
        g.draw(line);
    }

    private void paintWon(Graphics2D g, int w, int h) {
        double hit = Math.max(1 - time / 0.3, time < TOGETHER ? 0 : 1 - (time - TOGETHER) / 0.3);
        double[] shake = CaptureCutIn.shake(h * 0.012 * Math.max(0, hit), time);
        Manga.dark(g, w, h);
        g.translate(shake[0], shake[1]);
        Manga.half(g, leftHalf, 0, w, h, gs -> {
            Shape l = Manga.shape(-w * 0.02, -h * 0.02, w * 0.5889, -h * 0.02, w * 0.4111, h * 1.02, -w * 0.02, h * 1.02);
            Shape r = Manga.shape(w * 0.5889, -h * 0.02, w * 1.02, -h * 0.02, w * 1.02, h * 1.02, w * 0.4111, h * 1.02);
            Manga.face(gs, l, men.get(0).color(), false, w * 0.25, h * 0.37, 1, 0, w, h);
            Manga.face(gs, r, men.get(1).color(), false, w * 0.747, h * 0.38, 1, 0, w, h);
            Manga.rays(gs, l, w * 0.243, h * 0.42, h, 8);
            Manga.rays(gs, r, w * 0.75, h * 0.42, h, 9);
            Manga.shade(gs, Manga.shape(0, 0, w, 0, w, h, 0, h), h * 0.55, h);
            Manga.slash(gs, w * 0.594, -h * 0.04, w * 0.406, h * 1.04, h * 0.0145);
        });
        double come = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((time - NAMES) / 0.14));
        name(g, men.get(0), 0.455 - (1 - come) * 0.6, 1, w, h);
        name(g, men.get(1), 0.545 + (1 - come) * 0.6, 0, w, h);
        if (come > 0) {
            Manga.ink(g, Manga.letters("&", h * 0.12, w * 0.5, h * 0.755, 0.5, w * 0.1), h * 0.0155, Theme.CHALK);
        }
        if (time >= TOGETHER) {
            Manga.slam(g, Manga.letters(Words.plain("WIN TOGETHER"), h * 0.215, w * 0.5, h * 0.955, 0.5, w * 0.84), time - TOGETHER,
                    h * 0.025);
        }
        g.translate(-shake[0], -shake[1]);
        Manga.flash(g, Math.max(0.9 * (1 - time / 0.1), time >= TOGETHER ? 0.5 * (1 - (time - TOGETHER) / 0.08) : 0), w, h);
    }

    private static void name(Graphics2D g, Player player, double x, double side, int w, int h) {
        Manga.ink(g, Manga.letters(player.name(), h * 0.14, w * x, h * 0.755, side, w * 0.42), h * 0.0165, Manga.bright(player));
    }
}
