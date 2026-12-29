package View.game;

import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Memory;
import View.ui.Movie;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The two anime scenes of The Hunt, in the band of {@link CaptureCutIn}. The bite: the
 * alligator comes, breaks out of the band over the whole screen, and the player who
 * loses a piece can't believe it. The wound: the player says a line, and the alligator
 * takes the hit. A click or Space goes straight to the board.
 */
final class HuntCutIn extends JComponent {
    /** Which scene: when its film begins, when the film breaks out of the band, and when the scene is over, in seconds. */
    enum Scene {
        BITE(0, 1.38, 2.7, 3.95), WOUND(1.35, 1.5, 3.55, 3.55);

        private final double film;
        private final double breaks;
        private final double filmEnds;
        private final double end;

        Scene(double film, double breaks, double filmEnds, double end) {
            this.film = film;
            this.breaks = breaks;
            this.filmEnds = filmEnds;
            this.end = end;
        }

        String picturesPath() {
            return "/damascus/hunt/" + name().toLowerCase(Locale.ROOT) + ".reel";
        }

        String clip() {
            return "hunt/scene-" + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final double CLOSE = 0.14;
    /** Half of the band, in heights of the window, when it covers the whole screen. */
    private static final double WHOLE = 0.6;

    /** What a player says when they hit it. */
    private static String line(PlayerColor color) {
        return switch (color) {
            case RED -> "Take this!";
            case GREEN -> "I'm not done yet.";
            case YELLOW -> "Back to your swamp.";
            case BLUE -> "Is that all?";
        };
    }

    private static String voice(PlayerColor color) {
        return "lines/" + color.name().toLowerCase(Locale.ROOT) + "-hit";
    }

    private Scene scene;
    private PlayerColor who;
    private double time;
    private int soundsPlayed;
    private Movie movie;
    private Runnable after;
    private Anim.Tween running;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    HuntCutIn() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /** Makes the words and reads the voices, so the first scene starts at once. Slow: not on the Swing thread. */
    static void prepare() {
        for (PlayerColor color : PlayerColor.values()) {
            CutInPictures.keepWord(line(color));
        }
        Sfx.get().loadClips(clips());
    }

    /** The names of all the sounds that belong only to these scenes. */
    static List<String> clips() {
        List<String> names = new ArrayList<>();
        for (Scene scene : Scene.values()) {
            names.add(scene.clip());
        }
        for (PlayerColor color : PlayerColor.values()) {
            names.add(voice(color));
        }
        return names;
    }

    /** What lies under the scene. It is painted once, when a scene begins. */
    void behind(Consumer<Graphics2D> under) {
        this.under = under;
    }

    boolean isOpen() {
        return after != null;
    }

    /** Shows the scene, then calls done. Without effects done is called right away. */
    void play(Scene scene, PlayerColor who, Runnable done) {
        close();
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        this.scene = scene;
        this.who = who;
        after = done;
        time = 0;
        soundsPlayed = 0;
        movie = new Movie(scene.picturesPath());
        CaptureCutIn.open("attack", who);
        CaptureCutIn.open("shock", who);
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        running = Anim.run((int) (scene.end * 1000), Anim.Ease.LINEAR, t -> {
            time = t * scene.end;
            sounds();
            repaint();
        }, this::skip);
    }

    /** Ends the scene now and goes on with the game. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the scene and forgets what comes after it, for example when the game is left. */
    void close() {
        if (after == null) {
            return;
        }
        after = null;
        if (running != null) {
            running.cancel();
            running = null;
        }
        movie.close();
        movie = null;
        Sfx.get().stopClips();
        setVisible(false);
        behind = null;
        CaptureCutIn.rest();
        Memory.tidy(1000);
    }

    private void sounds() {
        String name = who.name().toLowerCase(Locale.ROOT);
        boolean bite = scene == Scene.BITE;
        double[] at = bite ? new double[]{0, 0.02, scene.filmEnds, scene.filmEnds + 0.04} : new double[]{0, 0.12, scene.film - 0.1, scene.film};
        String[] clip = bite ? new String[]{"cutin/slam", scene.clip(), "cutin/slam", "cutin/" + name + "-no"}
                : new String[]{"cutin/slam", voice(who), "cutin/slash", scene.clip()};
        float[] gain = bite ? new float[]{0.6f, 1f, 0.6f, 1.4f} : new float[]{0.6f, 1.3f, 0.8f, 1f};
        while (soundsPlayed < at.length && time >= at[soundsPlayed]) {
            Sfx.get().playClip(clip[soundsPlayed], gain[soundsPlayed]);
            soundsPlayed++;
        }
    }

    private boolean filming() {
        return time >= scene.film && time < scene.filmEnds;
    }

    /** Half the height of the band now, in heights of the window. It opens for the film and closes again behind it. */
    private double half() {
        double band = CaptureCutIn.BAND / 2;
        double open = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(time / 0.16));
        double shut = 1 - Math.pow(Anim.clamp01((time - scene.end + CLOSE) / CLOSE), 2);
        double wide = filming() ? Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((time - scene.breaks) / 0.18)) : 0;
        return (band + (WHOLE - band) * wide) * open * shut;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (after == null) {
            return;
        }
        Graphics2D g = Theme.quality(graphics);
        int w = getWidth();
        int h = getHeight();
        if (behind != null) {
            g.drawImage(behind, 0, 0, w, h, null);
        }
        double half = h * half();
        if (half < 1) {
            g.dispose();
            return;
        }
        Shape old = g.getClip();
        g.clip(CaptureCutIn.band(-w * 0.02, w * 1.02, w, h, half));
        g.setColor(Theme.mix(Theme.player(who), Color.BLACK, 0.80f));
        g.fillRect(0, 0, w, h);
        CaptureCutIn.paintStreaks(g, w, h, time);
        if (filming()) {
            movie.paint(g, w, h);
        } else {
            g.setClip(old);
            paintFace(g, w, h, half, scene == Scene.BITE);
            g.clip(CaptureCutIn.band(-w * 0.02, w * 1.02, w, h, half));
        }
        double white = white();
        if (white > 0.01) {
            g.setColor(Theme.alpha(Color.WHITE, (float) Math.min(1, white)));
            g.fillRect(0, 0, w, h);
        }
        g.setClip(old);
        CaptureCutIn.paintEdges(g, w, h, half);
        g.dispose();
    }

    /** The player: shocked on the right after a bite, angry on the left before a hit. */
    private void paintFace(Graphics2D g, double w, double h, double half, boolean shocked) {
        double t = time - (shocked ? scene.filmEnds : 0);
        double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(t / 0.2));
        double[] shake = CaptureCutIn.shake(h * 0.012 * Math.max(0, 1 - t / 0.35), time);
        double far = (1 - in) * w * 0.6;
        g.translate(shake[0], shake[1]);
        Shape old = g.getClip();
        g.clip(CaptureCutIn.band(-w * 0.02, w * 1.02, w, h, half));
        if (shocked) {
            CaptureCutIn.panel(g, CaptureCutIn.face(who, "shock"), w * 0.50 + far - t * w * 0.01, w * 1.05 + far,
                    w, h, half, 1.08 + 0.05 * t, who);
        } else {
            CaptureCutIn.panel(g, CaptureCutIn.face(who, "attack"), -w * 0.05 - far, w * 0.50 - far + t * w * 0.01,
                    w, h, half, 1.04 + 0.06 * t, who);
        }
        g.setClip(old);
        if (shocked) {
            CaptureCutIn.say(g, CaptureCutIn.shock(who), w * 0.47, h * 0.51, h * 0.25, w * 0.40, t - 0.06);
        } else {
            CaptureCutIn.say(g, line(who), w * 0.95, h * 0.49, h * 0.27, w * 0.41, t - 0.18);
        }
        g.translate(-shake[0], -shake[1]);
    }

    /** A short flash at the start, when the film breaks out, and at each change of the picture. */
    private double white() {
        double most = 0;
        for (double at : new double[]{0, scene.film, scene.breaks, scene.filmEnds}) {
            if (time >= at) {
                most = Math.max(most, 0.85 * (1 - (time - at) / 0.10));
            }
        }
        return most;
    }
}
