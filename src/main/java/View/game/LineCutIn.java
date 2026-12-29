package View.game;

import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A short anime scene with one player who says a line: at the first turn, at the
 * first six and at the end. It uses the same band as {@link CaptureCutIn}. A click
 * or Space ends it.
 */
final class LineCutIn extends JComponent {
    /** What is said, in one or two parts, how many seconds the scene takes and when the second part lands. */
    enum Line {
        OPENING(3.0, 1.45, "The die has chosen.", "I go first."),
        TURN(2.5, 0.85, "My turn.", "Get ready."),
        SIX(2.7, 0.85, "Six.", "Fate has chosen."),
        WIN(2.5, 0, "It's over.");

        private final double seconds;
        private final double second;
        private final String[] words;

        Line(double seconds, double second, String... words) {
            this.seconds = seconds;
            this.second = second;
            this.words = words;
        }

        String clip(PlayerColor color) {
            return "lines/" + color.name().toLowerCase(Locale.ROOT) + "-" + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final double CLOSE = 0.14;

    /**
     * The line for a turn that starts now, or null for none: the player who opens the game
     * says one, and after that only the next person does. Everyone else just plays.
     */
    static Line atTurn(Set<Line> said, boolean computer) {
        if (!said.contains(Line.OPENING)) {
            return Line.OPENING;
        }
        return computer || said.contains(Line.TURN) ? null : Line.TURN;
    }

    /** Only the first six of the game has a scene. A silent player leaves it for the next one. */
    static boolean atRoll(Set<Line> said, boolean six, boolean silent) {
        return six && !silent && !said.contains(Line.SIX);
    }

    private PlayerColor who;
    private Line line;
    private double time;
    private boolean slammed;
    private Runnable after;
    private Anim.Tween running;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;

    LineCutIn() {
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
        for (Line line : Line.values()) {
            for (String word : line.words) {
                CutInPictures.keepWord(word);
            }
        }
        Sfx.get().loadClips(clips());
    }

    /** The names of all the voices. */
    static List<String> clips() {
        List<String> names = new ArrayList<>();
        for (PlayerColor color : PlayerColor.values()) {
            for (Line line : Line.values()) {
                names.add(line.clip(color));
            }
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
    void play(PlayerColor who, Line line, Runnable done) {
        close();
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        this.who = who;
        this.line = line;
        after = done;
        time = 0;
        slammed = false;
        CaptureCutIn.open("attack", who);
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        Sfx.get().playClip("cutin/slam", 0.6f);
        Sfx.get().playClip(line.clip(who), 1.2f);
        running = Anim.run((int) (line.seconds * 1000), Anim.Ease.LINEAR, t -> {
            time = t * line.seconds;
            if (!slammed && line.words.length > 1 && time >= line.second) {
                slammed = true;
                Sfx.get().playClip("cutin/slam", 0.45f);
            }
            CaptureCutIn.repaintBand(this);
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
        Sfx.get().stopClips();
        setVisible(false);
        behind = null;
        CaptureCutIn.rest();
        Memory.tidy(1000);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (after == null) {
            return;
        }
        Graphics2D g = Theme.quality(graphics);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        if (behind != null) {
            g.drawImage(behind, 0, 0, getWidth(), getHeight(), null);
        }
        double w = getWidth();
        double h = getHeight();
        double open = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(time / 0.16))
                * (1 - Math.pow(Anim.clamp01((time - line.seconds + CLOSE) / CLOSE), 2));
        double half = h * CaptureCutIn.BAND / 2 * open;
        if (half < 1) {
            g.dispose();
            return;
        }
        boolean two = line.words.length > 1;
        double hit = Math.max(0, 1 - (two && time >= line.second ? time - line.second : time) / 0.25);
        Shape old = g.getClip();
        g.clip(CaptureCutIn.band(-w * 0.02, w * 1.02, w, h, half));
        g.setColor(Theme.mix(Theme.player(who), Color.BLACK, 0.80f));
        g.fillRect(0, 0, (int) w + 1, (int) h + 1);
        CaptureCutIn.paintStreaks(g, w, h, time);
        double[] shake = CaptureCutIn.shake(h * 0.010 * hit, time);
        g.translate(shake[0], shake[1]);
        double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((time - 0.05) / 0.24));
        double far = (1 - in) * w * 0.6;
        CaptureCutIn.panel(g, CaptureCutIn.face(who, "attack"), -w * 0.05 - far, w * 0.50 - far + time * w * 0.004,
                w, h, half, 1.04 + 0.04 * time, who);
        g.setClip(old);
        if (two) {
            CaptureCutIn.say(g, line.words[0], w * 0.955, h * 0.385, h * 0.15, w * 0.42, time - 0.15);
            CaptureCutIn.say(g, line.words[1], w * 0.93, h * 0.56, h * 0.24, w * 0.42, time - line.second);
        } else {
            CaptureCutIn.say(g, line.words[0], w * 0.92, h * 0.49, h * 0.29, w * 0.40, time - 0.25);
        }
        g.translate(-shake[0], -shake[1]);
        double white = Math.max(0.9 * (1 - time / 0.10), two && time >= line.second ? 0.5 * (1 - (time - line.second) / 0.08) : 0);
        if (white > 0.01) {
            g.clip(CaptureCutIn.band(-w * 0.02, w * 1.02, w, h, half));
            g.setColor(Theme.alpha(Color.WHITE, (float) Math.min(1, white)));
            g.fillRect(0, 0, (int) w + 1, (int) h + 1);
            g.setClip(old);
        }
        CaptureCutIn.paintEdges(g, w, h, half);
        g.dispose();
    }
}
