package View.game;

import View.ui.Rolled;
import View.ui.Words;
import Model.PlayerColor;
import Model.Trace;
import View.ui.Anim;
import View.ui.Memory;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.SoftShapes;
import View.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The anime scene of a capture on the Damascus board. A slanted
 * band opens in the middle of the screen: the attacker says a line, the piece
 * of the attacker breaks the other one, and the victim can't believe it. Then the board comes back for the hit itself. A click
 * or Space goes straight to the board.
 *
 * <p>Everything heavy (faces, words, speed lines) is a picture
 * made before the first capture, so a frame only copies pictures.
 */
final class CaptureCutIn extends JComponent {
    /** Seconds: the second word, the cut, the hit, when it breaks, the shock and the end. */
    private static final double SECOND = 1.15;
    private static final double CUT = 2.15;
    private static final double SMASH = 2.27;
    private static final double BREAKS = SMASH + 0.16;
    private static final double SHOCK = 3.45;
    private static final double END = 4.45;
    /** How many pictures a breaking piece has. */
    private static final int BREAK_PICTURES = 14;

    /** What a player says when they capture, in two parts. */
    private static String[] taunt(PlayerColor color) {
        return switch (color) {
            case RED -> new String[]{"Weak...", "Loser!"};
            case GREEN -> new String[]{"Kid...", "Go home."};
            case YELLOW -> new String[]{"Move...", "Loser."};
            case BLUE -> new String[]{"Pity...", "You lose."};
        };
    }

    /** What a player says when their piece is captured. */
    static String shock(PlayerColor color) {
        return switch (color) {
            case RED -> "This can't be!";
            case GREEN -> "Impossible!";
            case YELLOW -> "Not possible!";
            case BLUE -> "No way!";
        };
    }

    /** The pictures of the scene that is on; between two scenes only the {@link #WAITING} ones are kept. */
    private static final Map<String, BufferedImage> PICTURES = new ConcurrentHashMap<>();
    /** Words and lines that wait for the next scene. */
    private static final Map<String, Rolled> WAITING = new ConcurrentHashMap<>();

    private PlayerColor attacker;
    private PlayerColor victim;
    private double time;
    private Runnable after;
    private Anim.Tween running;
    private int soundsPlayed;
    /** The slow moment before the hit, or null when this capture has none. */
    private BulletTime slow;
    /** How long the slow moment is on, or -1 before and after it. */
    private double slowFor = -1;

    /** Paints the game under the scene. */
    private Consumer<Graphics2D> under;
    /** The game as it was when the scene began: a frame copies it, so the board is not painted again each time. */
    private BufferedImage behind;

    /** A game has many captures, so only a few of them stop it for the scene. */
    static final int MOST_IN_A_GAME = 3;

    /** The scene is for a player's first capture, for the first three players who capture. */
    static boolean hasScene(Set<PlayerColor> shown, PlayerColor attacker) {
        return shown.size() < MOST_IN_A_GAME && !shown.contains(attacker);
    }

    CaptureCutIn() {
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /** Counts the games, so a game that is left doesn't take the pictures of the next one. */
    private static final AtomicInteger GAME = new AtomicInteger();

    /**
     * Makes the pictures of these players in the background, so the first capture starts at once.
     *
     * @return the number of this game, for {@link #letGo}
     */
    static int prepare(Collection<PlayerColor> colors) {
        int game = GAME.incrementAndGet();
        Thread maker = new Thread(() -> {
            for (PlayerColor color : colors) {
                if (game != GAME.get()) {
                    return; // the game was left already
                }
                for (String word : taunt(color)) {
                    keepWord(word);
                }
                keepWord(shock(color));
            }
            smash("back");
            for (PlayerColor color : colors) {
                String name = color.name().toLowerCase(Locale.ROOT);
                smash("hit-" + name);
                smash("whole-" + name);
            }
            rays();
            streaks();
            Sfx.get().loadClips(clips());
            LineCutIn.prepare();
            Sfx.get().loadClips(Guardian.clips(colors));
        }, "cut-in-pictures");
        maker.setDaemon(true);
        maker.start();
        return game;
    }

    /** The game was left: its pictures go, unless another game has already begun. */
    static void letGo(int game) {
        if (GAME.compareAndSet(game, game + 1)) {
            PICTURES.clear();
            WAITING.clear();
            SMASHES.clear();
        }
    }

    /**
     * A scene is over: its big pictures go. The next scene opens its words again in no time, and
     * {@link #open} reads its faces.
     */
    static void rest() {
        PICTURES.clear();
        SMASHES.keySet().removeIf(key -> key.startsWith("break-"));
    }

    /** Reads the faces a scene is about to show, beside the Swing thread, so its first picture doesn't wait. */
    static void open(String mood, PlayerColor... colors) {
        for (PlayerColor color : colors) {
            CompletableFuture.runAsync(() -> face(color, mood));
        }
    }

    /** What lies under the scene. It is painted once, when a scene begins. */
    void behind(Consumer<Graphics2D> under) {
        this.under = under;
    }

    private void keepBehind() {
        behind = pictureOf(this, under);
        setOpaque(behind != null);
    }

    /** The game as it is now, as sharp as the screen, or null if it can't be painted yet. */
    static BufferedImage pictureOf(JComponent scene, Consumer<Graphics2D> under) {
        if (under == null || scene.getWidth() <= 0 || scene.getHeight() <= 0 || scene.getGraphicsConfiguration() == null) {
            return null;
        }
        double s = scene.getGraphicsConfiguration().getDefaultTransform().getScaleX();
        BufferedImage now = new BufferedImage((int) Math.ceil(scene.getWidth() * s), (int) Math.ceil(scene.getHeight() * s),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = now.createGraphics();
        g.scale(s, s);
        under.accept(g);
        g.dispose();
        return now;
    }

    /** Reads the breaking piece of this player while the attacker still talks, and lets the others go. */
    private static void prepareBreak(PlayerColor color) {
        String name = "break-" + color.name().toLowerCase(Locale.ROOT) + "-";
        Thread reader = new Thread(() -> {
            SMASHES.keySet().removeIf(key -> key.startsWith("break-") && !key.startsWith(name));
            for (int i = 0; i < BREAK_PICTURES; i++) {
                smash(name + i);
            }
        }, "cut-in-break");
        reader.setDaemon(true);
        reader.start();
    }

    boolean isOpen() {
        return after != null;
    }

    /** Only the first capture of a game has the slow moment. */
    static boolean isSlow(Set<PlayerColor> shown) {
        return shown.isEmpty() && Settings.on(Settings.Flag.BULLET_TIME);
    }

    /** Shows the scene, then calls done. */
    void play(PlayerColor attacker, PlayerColor victim, Runnable done) {
        play(attacker, victim, false, done);
    }

    /** The same, and with bullet time the camera swings round both pieces before the hit. */
    void play(PlayerColor attacker, PlayerColor victim, boolean bulletTime, Runnable done) {
        Trace.here();
        close();
        slow = bulletTime ? new BulletTime(attacker, victim) : null;
        double seconds = bulletTime ? END - (BREAKS - SMASH) + BulletTime.SECONDS : END;
        this.attacker = attacker;
        this.victim = victim;
        after = done;
        time = 0;
        soundsPlayed = 0;
        prepareBreak(victim);
        open("attack", attacker);
        open("shock", victim);
        keepBehind();
        setVisible(true);
        running = Anim.run((int) (seconds * 1000), Anim.Ease.LINEAR, t -> {
            tell(t * seconds);
            sounds();
            repaintBand(this);
        }, this::skip);
    }

    /** Finds the place in the scene. While the moment is slow the scene itself stands still. */
    private void tell(double seconds) {
        if (slow == null || seconds < SMASH) {
            time = seconds;
        } else if (seconds < SMASH + BulletTime.SECONDS) {
            if (slowFor < 0) {
                Sfx.get().playClip("cutin/slow", 1.2f);
            }
            time = SMASH;
            slowFor = seconds - SMASH;
        } else {
            slowFor = -1;
            time = BREAKS + seconds - SMASH - BulletTime.SECONDS;
        }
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
        if (slow != null) {
            slow.close();
            slow = null;
        }
        slowFor = -1;
        Sfx.get().stopClips();
        setVisible(false);
        behind = null;
        rest();
        Memory.tidy(1000); // the pieces have landed by then
    }

    private void sounds() {
        String from = attacker.name().toLowerCase(Locale.ROOT);
        String to = victim.name().toLowerCase(Locale.ROOT);
        double[] at = {0, 0.15, SECOND, CUT, BREAKS, BREAKS, SHOCK, SHOCK + 0.04};
        String[] clip = {"slam", from + "-taunt", "slam", "slash", "slam", "shatter", "slam", to + "-no"};
        float[] gain = {0.6f, 1.3f, 0.5f, 0.8f, 0.9f, 0.9f, 0.6f, 1.4f};
        while (soundsPlayed < at.length && time >= at[soundsPlayed]) {
            Sfx.get().playClip("cutin/" + clip[soundsPlayed], gain[soundsPlayed]);
            soundsPlayed++;
        }
    }

    // ------------------------------------------------------------------ drawing

    /** How much of the height the band takes. The board stays in view above and below it. */
    static final double BAND = 0.45;
    /** How much higher the band is on the right side, in heights of the window. */
    private static final double LEAN = 0.07;

    /** Only the band and what flies out of it is painted again, not the whole screen. */
    static void repaintBand(JComponent scene) {
        int h = scene.getHeight();
        scene.repaint(0, (int) (h * (0.5 - BAND / 2 - LEAN)), scene.getWidth(), (int) (h * (BAND + LEAN * 2)) + 1);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (attacker == null || after == null) {
            return;
        }
        Graphics2D g = Theme.quality(graphics);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        if (behind != null) {
            g.drawImage(behind, 0, 0, getWidth(), getHeight(), null);
        }
        double w = getWidth();
        double h = getHeight();
        boolean shocked = time >= SHOCK;
        double open = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(time / 0.16))
                * (1 - Math.pow(Anim.clamp01((time - END + 0.14) / 0.14), 2));
        double half = h * BAND / 2 * open;
        if (half < 1) {
            g.dispose();
            return;
        }
        double[] shake = shake(h * 0.012 * hit(), time);
        Shape band = band(-w * 0.02, w * 1.02, w, h, half);
        Shape old = g.getClip();
        g.clip(band);
        g.setColor(Theme.mix(Theme.player(shocked ? victim : attacker), Color.BLACK, 0.80f));
        g.fillRect(0, 0, (int) w + 1, (int) h + 1);
        paintStreaks(g, w, h, time);
        g.translate(shake[0], shake[1]);

        paintFaces(g, w, h, half);
        g.setClip(old);
        paintWords(g, w, h);
        g.translate(-shake[0], -shake[1]);
        g.clip(band);
        if (time >= CUT && time < SMASH) {
            paintCut(g, w, h, half);
        }
        double white = white();
        if (white > 0.01) {
            g.setColor(Theme.alpha(Color.WHITE, (float) Math.min(1, white)));
            g.fillRect(0, 0, (int) w + 1, (int) h + 1);
        }
        g.setClip(old);
        paintEdges(g, w, h, half);
        g.dispose();
    }

    /** How hard the picture shakes: at the first word, the second one, the break and the shock. */
    private double hit() {
        if (time >= SHOCK) {
            return Math.max(0, 1 - (time - SHOCK) / 0.45);
        }
        if (time >= BREAKS) {
            return Math.max(0, 1 - (time - BREAKS) / 0.45) * 1.6;
        }
        double since = time >= SECOND && time < CUT ? time - SECOND : time;
        return Math.max(0, 1 - since / 0.25);
    }

    /** How strong the white flash is at the same four moments. */
    private double white() {
        double first = 0.9 * (1 - time / 0.10);
        double later = 0;
        if (time >= BREAKS) {
            later = 1.2 - (time - BREAKS) / 0.07;
        } else if (time >= SECOND) {
            later = 0.5 * (1 - (time - SECOND) / 0.08);
        }
        double shock = time >= SHOCK ? 1 - (time - SHOCK) / 0.10 : 0;
        return Math.max(Math.max(first, later), shock);
    }

    /** The two men, or the piece that is smashed between them. */
    private void paintFaces(Graphics2D g, double w, double h, double half) {
        boolean shocked = time >= SHOCK;
        boolean smashing = time >= SMASH && !shocked;
        if (smashing && slowFor >= 0) {
            paintSlow(g, w, h);
        } else if (smashing) {
            paintSmash(g, w, h);
        }
        // the attacker comes from the left, and makes room when the victim comes in from the right
        double in = Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((time - 0.05) / 0.24));
        double push = shocked ? Anim.Ease.OUT_CUBIC.apply(Anim.clamp01((time - SHOCK) / 0.14)) : 0;
        if (!smashing) {
            double right = w * (0.50 - 0.16 * push) - (1 - in) * w * 0.6 + Math.min(time, CUT) * w * 0.004;
            panel(g, face(attacker, "attack"), -w * 0.05 - (1 - in) * w * 0.6, right, w, h, half,
                    1.04 + 0.04 * Math.min(time, CUT), attacker);
        }
        if (shocked) {
            double left = w * (0.60 + 0.5 * (1 - push)) - (time - SHOCK) * w * 0.01;
            panel(g, face(victim, "shock"), left, w * 1.05 + 0.5 * w * (1 - push), w, h, half, 1.04 + 0.16 * push, victim);
        }
    }

    /** What the attacker says, and then the one who was hit. */
    private void paintWords(Graphics2D g, double w, double h) {
        String[] words = taunt(attacker);
        if (time < CUT) {
            // the first word stands above on the right, the second one lands big below it
            say(g, words[0], w * 0.965, h * 0.375, h * 0.15, 0, time - 0.15);
            say(g, words[1], w * 0.90, h * 0.555, h * 0.27, w * 0.42, time - SECOND);
        } else if (time >= SHOCK) {
            double t = time - SHOCK;
            double[] fear = shake(h * 0.004, time);
            say(g, shock(victim), w * 0.615 + fear[0], h * 0.505 + fear[1], h * 0.25, w * 0.33, t - 0.05);
        }
    }

    /** The white lines above and below the band. */
    static void paintEdges(Graphics2D g, double w, double h, double half) {
        double lean = edge(w, w, h, 0) - edge(0, w, h, 0);
        SoftShapes.whiteBar(g, 0, edge(0, w, h, -half) - h * 0.004, w, lean, 0, h * 0.006);
        SoftShapes.whiteBar(g, 0, edge(0, w, h, half) - h * 0.002, w, lean, 0, h * 0.006);
    }

    /** The height of a line that leans like the band, off by some pixels from the middle. */
    private static double edge(double x, double w, double h, double off) {
        return h * 0.5 + off + h * LEAN * (0.5 - x / w);
    }

    /** The part of the band between left and right. */
    static Shape band(double left, double right, double w, double h, double half) {
        return shape(left, edge(left, w, h, -half), right, edge(right, w, h, -half),
                right, edge(right, w, h, half), left, edge(left, w, h, half));
    }

    /** A face in a slanted panel of the band, with a white line on its inner sides. */
    static void panel(Graphics2D g, BufferedImage picture, double left, double right, double w, double h, double half,
                       double zoom, PlayerColor color) {
        double lean = half * 0.32;
        Shape frame = shape(left + lean, edge(left, w, h, -half), right + lean, edge(right, w, h, -half),
                right - lean, edge(right, w, h, half), left - lean, edge(left, w, h, half));
        Shape old = g.getClip();
        g.clip(frame);
        double wide = Math.max(right - left + lean * 2, 1);
        double s = Math.max(wide / picture.getWidth(), half * 2.5 / picture.getHeight()) * zoom;
        double middle = edge((left + right) / 2, w, h, 0);
        g.drawImage(picture, new AffineTransform(s, 0, 0, s, (left + right) / 2 - picture.getWidth() * s / 2,
                middle - picture.getHeight() * s * eyes(color, picture)), null);
        g.setClip(old);
        double line = h * 0.004;
        for (double x : new double[]{left, right}) {
            SoftShapes.whiteBar(g, x + lean - line, edge(x, w, h, -half), -lean * 2, half * 2, line * 2, 0);
        }
    }

    /** Where the middle of the face is in its picture, from 0 (top) to 1. */
    private static double eyes(PlayerColor color, BufferedImage picture) {
        boolean shock = picture == face(color, "shock");
        return switch (color) {
            case RED -> shock ? 0.46 : 0.41;
            case GREEN -> shock ? 0.40 : 0.50;
            case YELLOW -> shock ? 0.50 : 0.56;
            case BLUE -> shock ? 0.66 : 0.56;
        };
    }

    /** Speed lines that rush through the band. */
    static void paintStreaks(Graphics2D g, double w, double h, double time) {
        BufferedImage lines = streaks();
        double s = w / lines.getWidth();
        double x = -(time * 3.2 % 1) * w;
        AffineTransform still = g.getTransform();
        g.shear(0, -h * LEAN / w);
        double y = h * 0.5 + h * LEAN / 2 - lines.getHeight() * s / 2;
        for (int i = 0; i < 2; i++) {
            g.drawImage(lines, new AffineTransform(s, 0, 0, s, x + i * w, y), null);
        }
        g.setTransform(still);
    }

    /** Black, and one white line that runs through the band. */
    private void paintCut(Graphics2D g, double w, double h, double half) {
        double k = Anim.clamp01((time - CUT) / 0.07);
        double thick = h * 0.014 * (1 - Anim.clamp01((time - CUT - 0.07) / 0.08)) + 1.5;
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, (int) w + 1, (int) h + 1);
        g.setColor(Color.WHITE);
        double top = h * 0.5 - half * 1.3;
        g.fill(shape(w * 1.02, top, w * (1 - k), top + half * 2.6 * k - thick, w * (1 - k), top + half * 2.6 * k + thick));
    }

    /** Both pieces almost stand still and the camera swings round them. It ends where {@link #paintSmash} goes on. */
    private void paintSlow(Graphics2D g, double w, double h) {
        BulletTime.Shot shot = slow.at(slowFor);
        if (shot == null) {
            return;
        }
        AffineTransform still = g.getTransform();
        toScene(g, w, h, 1.03 + 0.05 * Math.min(1, slowFor / BulletTime.SECONDS));
        g.drawImage(shot.back(), 0, 0, null);
        g.drawImage(shot.whole().image(), shot.whole().x(), shot.whole().y(), null);
        g.drawImage(shot.hit().image(), shot.hit().x(), shot.hit().y(), null);
        g.setTransform(still);
    }

    /** Draws in the pixels of the smash pictures. The place of the hit stays where it is while the picture grows. */
    private static void toScene(Graphics2D g, double w, double h, double zoom) {
        double s = Math.max(w * 1.04 / SMASH_WIDTH, h * (BAND + LEAN) * 1.12 / SMASH_HEIGHT) * zoom;
        g.translate(w * 0.56, h * 0.5);
        g.scale(s, s);
        g.translate(-SMASH_WIDTH * 0.55, -SMASH_HEIGHT * 0.52);
    }

    /** The piece of the attacker comes down on the other one, and it breaks. */
    private void paintSmash(Graphics2D g, double w, double h) {
        double after = time - BREAKS;
        double come = Anim.clamp01((time - SMASH) / (BREAKS - SMASH));
        double zoom = 1.03 + 0.05 * Math.max(0, after) + 0.05 * Math.max(0, 1 - Math.abs(after) / 0.2);
        Picture back = smash("back");
        AffineTransform still = g.getTransform();
        toScene(g, w, h, zoom);
        g.drawImage(back.image, back.at(), null);
        String to = victim.name().toLowerCase(Locale.ROOT);
        Picture other = smash("whole-" + to);
        if (after >= 0) {
            // fast at first, then slower, so the bits hang in the air
            double k = 1 - Math.pow(1 - Anim.clamp01(after / (SHOCK - BREAKS)), 1.7);
            other = smash("break-" + to + "-" + Math.min(BREAK_PICTURES - 1, (int) (k * BREAK_PICTURES)));
        }
        g.drawImage(other.image, other.at(), null);
        if (after >= 0) {
            sparks(g, after);
        }
        Picture hit = smash("hit-" + attacker.name().toLowerCase(Locale.ROOT));
        double away = 1 - come * come;
        g.translate(-SMASH_WIDTH * 0.45 * away, -SMASH_HEIGHT * 0.75 * away);
        g.drawImage(hit.image, hit.at(), null);
        g.setTransform(still);
        BufferedImage lines = rays();
        double wide = w * 1.5 / lines.getWidth();
        // one picture, turned over in three ways that follow each other: that looks alive
        int turn = (int) (time * 30) % 3;
        AffineTransform at = AffineTransform.getTranslateInstance(w * 0.56, h * 0.5);
        at.scale(turn == 1 ? -wide : wide, turn == 2 ? -wide * 0.62 : wide * 0.62);
        at.translate(-lines.getWidth() / 2.0, -lines.getHeight() / 2.0);
        g.drawImage(lines, at, null);
    }

    /** Hot sparks that fly out from the place of the hit. */
    private static void sparks(Graphics2D g, double t) {
        Random r = new Random(17);
        for (int i = 0; i < 46; i++) {
            double a = -Math.PI * (0.02 + 0.96 * r.nextDouble());
            double speed = 500 + 1500 * r.nextDouble();
            double life = 0.35 + 0.65 * r.nextDouble();
            double k = t / life;
            if (k >= 1) {
                continue;
            }
            double far = speed * (1 - Math.exp(-2.6 * t)) / 2.6 + 20;
            double length = 26 + 90 * (1 - k) * (speed / 2000);
            double x = 1130 + Math.cos(a) * far;
            double y = 470 + Math.sin(a) * far + 380 * t * t;
            double thick = 1.2 + 2.2 * (1 - k);
            g.setColor(Theme.alpha(i % 3 == 0 ? Color.WHITE : new Color(255, 190, 70), (float) (1 - k * k)));
            double dx = Math.cos(a);
            double dy = Math.sin(a);
            g.fill(shape(x - dy * thick, y + dx * thick, x + dx * length, y + dy * length, x + dy * thick, y - dx * thick));
        }
    }

    /**
     * Words that slam in. Their right side is at x and their middle at y. They
     * get smaller when they are wider than most (0: any width is fine).
     */
    static void say(Graphics2D g, String text, double x, double y, double size, double most, double t) {
        if (t <= 0 || !Settings.on(Settings.Flag.SUBTITLES)) {
            return;
        }
        BufferedImage picture = word(text);
        double k = size / WORD_SIZE;
        double letters = picture.getWidth() - 2 * WORD_EDGE;
        if (most > 0) {
            k = Math.min(k, most / letters);
        }
        double s = k * (1 + 1.5 * (1 - Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(t / 0.11))));
        g.drawImage(picture, new AffineTransform(s, 0, 0, s, x - letters * k / 2 - picture.getWidth() * s / 2,
                y - picture.getHeight() * s / 2), null);
    }

    /** The same, with the middle of the words at x. */
    static void sayInTheMiddle(Graphics2D g, String text, double x, double y, double size, double most, double t) {
        double letters = word(text).getWidth() - 2 * WORD_EDGE;
        say(g, text, x + letters * Math.min(size / WORD_SIZE, most / letters) / 2, y, size, most, t);
    }

    /** Where the screen is shaken to. It jumps 30 times a second, whatever the frame rate is. */
    static double[] shake(double by, double time) {
        if (by <= 0) {
            return new double[]{0, 0};
        }
        Random r = new Random((long) (time * 30) * 7919);
        return new double[]{(r.nextDouble() * 2 - 1) * by, (r.nextDouble() * 2 - 1) * by};
    }

    private static Shape shape(double... points) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        return path;
    }

    // ------------------------------------------------------------------ pictures

    private static final int SMASH_WIDTH = 1920;
    private static final int SMASH_HEIGHT = 620;

    /** A part of the smash scene, and where it lies in it. */
    private record Picture(BufferedImage image, int x, int y) {
        AffineTransform at() {
            return AffineTransform.getTranslateInstance(x, y);
        }
    }

    private static final Map<String, Picture> SMASHES = new ConcurrentHashMap<>();
    /** Where each picture lies in the scene. Not kept in the picture: making it smaller would change it. */
    private static final Properties PLACES = places();

    private static Properties places() {
        Properties places = new Properties();
        try (InputStream in = CaptureCutIn.class.getResourceAsStream("/damascus/smash/places.properties")) {
            if (in == null) {
                throw new IOException("places.properties is not in the jar");
            }
            places.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Missing places of the breaking pieces", e);
        }
        return places;
    }

    /** A picture of the smash scene. It is kept without its empty sides, to save memory. */
    static BufferedImage smashPicture(String name) {
        return smash(name).image;
    }

    /** Where a picture lies in the smash scene. */
    static Rectangle smashPlace(String name) {
        Picture p = smash(name);
        return new Rectangle(p.x, p.y, p.image.getWidth(), p.image.getHeight());
    }

    private static Picture smash(String name) {
        return SMASHES.computeIfAbsent(name, n -> {
            BufferedImage raw = read("/damascus/smash/" + n + (n.equals("back") ? ".jpg" : ".png"));
            if (n.equals("back")) {
                return new Picture(copy(raw, 0, 0, raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_RGB), 0, 0);
            }
            String[] place = PLACES.getProperty(n).split(",");
            int x = Integer.parseInt(place[0]);
            int y = Integer.parseInt(place[1]);
            return new Picture(copy(raw, 0, 1, raw.getWidth(), raw.getHeight() - 1, BufferedImage.TYPE_INT_ARGB_PRE), x, y);
        });
    }

    private static BufferedImage read(String file) {
        URL url = CaptureCutIn.class.getResource(file);
        try {
            return ImageIO.read(url);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture " + file, e);
        }
    }

    private static BufferedImage copy(BufferedImage raw, int x, int y, int w, int h, int type) {
        BufferedImage out = new BufferedImage(w, h, type);
        Graphics2D g = out.createGraphics();
        g.drawImage(raw, -x, -y, null);
        g.dispose();
        return out;
    }

    private static final int WORD_SIZE = 420;
    private static final int WORD_EDGE = 60;

    /** The face of a player: "attack" or "shock". */
    static BufferedImage face(PlayerColor color, String mood) {
        String file = "/damascus/faces/" + color.name().toLowerCase(Locale.ROOT) + "-" + mood + ".jpg";
        return PICTURES.computeIfAbsent(file, f -> {
            BufferedImage raw = read(f);
            return copy(raw, 0, 0, raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_RGB);
        });
    }

    /** Words in manga letters, in the language of the player: white, with a thick black edge, leaning into the action. */
    static BufferedImage word(String english) {
        String text = Words.plain(english);
        return drawn("word " + text, () -> write(text));
    }

    /** Makes the picture of these words for a later scene. */
    static void keepWord(String english) {
        String text = Words.plain(english);
        WAITING.computeIfAbsent("word " + text, key -> new Rolled(write(text)));
    }

    /** A drawn picture of this scene. It is drawn once in a game and waits in little memory for the next scene. */
    private static BufferedImage drawn(String name, Supplier<BufferedImage> maker) {
        return PICTURES.computeIfAbsent(name, key -> {
            Rolled waiting = WAITING.get(key);
            if (waiting != null) {
                return waiting.open();
            }
            BufferedImage made = maker.get();
            WAITING.put(key, new Rolled(made));
            return made;
        });
    }

    private static BufferedImage write(String text) {
        Font font = Theme.manga(WORD_SIZE).deriveFont(AffineTransform.getShearInstance(-0.16, 0));
        TextLayout layout = new TextLayout(text, font, new FontRenderContext(null, true, true));
        Shape letters = layout.getOutline(null);
        var box = letters.getBounds2D();
        BufferedImage out = new BufferedImage((int) box.getWidth() + 2 * WORD_EDGE, (int) box.getHeight() + 2 * WORD_EDGE,
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(out.createGraphics());
        g.translate(WORD_EDGE - box.getX(), WORD_EDGE - box.getY());
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(WORD_SIZE * 0.13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(letters);
        g.setColor(Color.WHITE);
        g.fill(letters);
        g.dispose();
        return out;
    }

    /** Speed lines that point at the middle. */
    static BufferedImage rays() {
        return drawn("rays", CaptureCutIn::drawRays);
    }

    private static BufferedImage drawRays() {
        BufferedImage out = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(out.createGraphics());
        g.setColor(Color.WHITE);
        Random r = new Random(5);
        int count = 96;
        for (int i = 0; i < count; i++) {
            double a = (i + r.nextDouble()) / count * Math.PI * 2;
            double from = 1 + r.nextDouble() * 0.55;
            double thin = 0.002 + r.nextDouble() * 0.008;
            g.fill(shape(800 + Math.cos(a) * 620 * from, 500 + Math.sin(a) * 390 * from,
                    800 + Math.cos(a - thin) * 1700, 500 + Math.sin(a - thin) * 1700,
                    800 + Math.cos(a + thin) * 1700, 500 + Math.sin(a + thin) * 1700));
        }
        g.dispose();
        return out;
    }

    /** Long thin lines on a clear picture. It goes on at its right side as it starts at its left. */
    private static BufferedImage streaks() {
        return drawn("streaks", CaptureCutIn::drawStreaks);
    }

    private static BufferedImage drawStreaks() {
        BufferedImage out = new BufferedImage(1600, 460, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(out.createGraphics());
        Random r = new Random(11);
        for (int i = 0; i < 70; i++) {
            double y = r.nextDouble() * 460;
            double x = r.nextDouble() * 1600;
            double length = 250 + r.nextDouble() * 900;
            double thick = 0.6 + r.nextDouble() * 2.6;
            g.setColor(Theme.alpha(Color.WHITE, 0.10f + 0.5f * r.nextFloat() * r.nextFloat()));
            for (int side = -1; side <= 0; side++) {
                g.fill(shape(x + side * 1600, y, x + side * 1600 + length, y - thick, x + side * 1600 + length, y + thick));
            }
        }
        g.dispose();
        return out;
    }

    /** The names of all the sounds the scene can play, for the test that looks for them. */
    static List<String> clips() {
        List<String> names = new ArrayList<>(List.of("cutin/slam", "cutin/slash", "cutin/shatter", "cutin/slow"));
        for (PlayerColor color : PlayerColor.values()) {
            names.add("cutin/" + color.name().toLowerCase(Locale.ROOT) + "-taunt");
            names.add("cutin/" + color.name().toLowerCase(Locale.ROOT) + "-no");
        }
        return names;
    }
}
