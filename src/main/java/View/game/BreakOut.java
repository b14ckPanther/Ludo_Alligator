package View.game;

import View.DesktopWindow;
import View.ui.Anim;
import View.ui.Movie;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.function.Consumer;

/**
 * The furious alligator breaks the glass of the game and crawls out onto the desktop, until the
 * four players drag it back with the chain. The game steps back to a smaller window in
 * the middle of the screen for it. Where a see-through window is not possible, the same scene plays inside the game.
 */
final class BreakOut extends JComponent {
    /** The parts of the scene, one after the other, with their seconds. */
    enum Part {
        STEP_BACK(0), CRACKS(0.95), THROUGH(0.6), CRAWL(4), DRAG(4), SEAL(0.3);

        private final double seconds;

        Part(double seconds) {
            this.seconds = seconds;
        }
    }

    static final String CRAWL = "/damascus/hunt/crawl.reel";
    static final String DRAG = "/damascus/hunt/drag.reel";
    static final String GLASS = "/damascus/hunt/glass.jpg";
    static final List<String> CLIPS = List.of("hunt/glass", "hunt/crawl", "hunt/drag");
    /** When the glass gets its next cracks, in seconds. */
    private static final double[] BLOWS = {0, 0.38, 0.7};
    /** Where the body of the crawling alligator is cut off, as parts of the picture's height. */
    private static final double BODY_MIDDLE = 0.49;
    private static final double BODY_HALF = 0.23;
    /** The last heave of the four, in seconds of their film. */
    private static final double LAST_HEAVE = 3.45;

    private final BrokenGlass broken = new BrokenGlass();
    private Part part;
    private double time;
    private boolean opened;
    /** The window stepped back: the alligator can go out onto the desktop. */
    private boolean outside;
    private Movie film;
    /** The film of the four, read ahead while the alligator is still out. */
    private Movie nextFilm;
    private BufferedImage glass;
    private Anim.Tween running;
    private Runnable after;
    private Consumer<Graphics2D> under;
    private BufferedImage behind;
    private OverDesktop over;

    BreakOut() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    /** What lies under the scene. It is painted once, before the window gets smaller. */
    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    boolean isOpen() {
        return part != null;
    }

    /** Plays the scene once; {@code done} always runs, also when the scenes are turned off. */
    void play(Runnable done) {
        close();
        if (!Quality.scenes() || !Settings.on(Settings.Flag.DESKTOP)) {
            done.run();
            return;
        }
        after = done;
        opened = false;
        outside = false;
        behind = CaptureCutIn.pictureOf(this, under);
        setOpaque(behind != null);
        setVisible(true);
        Thread reader = new Thread(this::readGlass, "glass-picture");
        reader.setDaemon(true);
        reader.start();
        begin(Part.STEP_BACK);
    }

    private void readGlass() {
        try (InputStream in = BreakOut.class.getResourceAsStream(GLASS)) {
            BufferedImage picture = in == null ? null : ImageIO.read(in);
            SwingUtilities.invokeLater(() -> glass = picture);
        } catch (IOException e) {
            System.err.println("Picture " + GLASS + ": " + e);
        }
    }

    private void begin(Part next) {
        part = next;
        time = 0;
        switch (next) {
            case CRACKS -> Sfx.get().playClip("hunt/glass", 1f);
            case THROUGH -> film = Movie.cutOut(CRAWL); // read ahead
            case STEP_BACK -> {
                stepBack();
                return;
            }
            case CRAWL -> {
                breakThrough();
                nextFilm = Movie.cutOut(DRAG);
                Sfx.get().playClip("hunt/crawl", 1f);
            }
            case DRAG -> {
                film.close();
                film = nextFilm;
                nextFilm = null;
                Sfx.get().playClip("hunt/drag", 1f);
            }
            case SEAL -> closeOver();
            default -> { }
        }
        running = Anim.run((int) (next.seconds * 1000), Anim.Ease.LINEAR, t -> {
            time = t * next.seconds;
            showNow();
        }, () -> {
            if (next == Part.SEAL) {
                skip();
            } else {
                begin(Part.values()[next.ordinal() + 1]);
            }
        });
    }

    private void showNow() {
        if (over == null) {
            repaint();
        } else if (film.isNextDue() || part == Part.DRAG && time > LAST_HEAVE || part == Part.CRAWL && time < 1) {
            over.repaint(); // the window under it stands still
        }
    }

    // ------------------------------------------------------------------ the desktop

    /** Before anything breaks, so that nothing has to wait for the window later. */
    private void stepBack() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (!(window instanceof DesktopWindow game) || !isShowing() || !game.canStepBack()
                || !OverDesktop.isPossible(window)) {
            begin(Part.CRACKS);
            return;
        }
        Runnable mine = after;
        game.stepBack(() -> {
            if (part == Part.STEP_BACK && after == mine) { // else skipped meanwhile
                outside = true;
                begin(Part.CRACKS);
            }
        });
    }

    private void breakThrough() {
        opened = true;
        repaint();
        if (outside) {
            Window window = SwingUtilities.getWindowAncestor(this);
            over = new OverDesktop(window, window.getGraphicsConfiguration().getBounds(), this::paintOver, this::skip);
            over.setVisible(true);
        }
    }

    private void paintOver(Graphics2D g) {
        if (isShowing()) {
            paintActors(g, new Rectangle(SwingUtilities.convertPoint(this, 0, 0, over), getSize()));
        }
    }

    private void closeOver() {
        if (over != null) {
            over.dispose();
            over = null;
        }
    }

    // ------------------------------------------------------------------ the end

    /** Ends the scene now; the game goes on when the window is back. */
    void skip() {
        if (after != null) {
            end(after);
        }
    }

    /** Ends the scene, puts the window back and forgets what comes after it. */
    void close() {
        end(() -> { });
    }

    private void end(Runnable next) {
        after = null;
        if (running != null) {
            running.cancel();
            running = null;
        }
        closeOver();
        if (film != null) {
            film.close();
            film = null;
        }
        if (nextFilm != null) {
            nextFilm.close();
            nextFilm = null;
        }
        glass = null;
        boolean was = part != null;
        part = null;
        repaint(); // only the picture of the game is left
        Runnable back = () -> {
            if (part == null) {
                behind = null;
                setVisible(false);
            }
        };
        if (was && SwingUtilities.getWindowAncestor(this) instanceof DesktopWindow game) {
            game.comeBack(back, next);
        } else {
            back.run();
            next.run();
        }
    }

    // ------------------------------------------------------------------ the pictures

    /** The middle of the hole and how far it goes, in a game window of this size. */
    static Rectangle2D hole(double w, double h) {
        double high = h * 0.3;
        double wide = Math.min(w * 0.3, high * 1.35);
        return new Rectangle2D.Double(w * 0.5 - wide, h * 0.54 - high, 2 * wide, 2 * high);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        if (behind != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(behind, 0, 0, w, h, null);
        }
        if (part == null || part == Part.STEP_BACK) {
            g.dispose();
            return;
        }
        Rectangle2D hole = hole(w, h);
        if (part == Part.THROUGH && glass != null) {
            paintThrough(g, w, h);
        } else {
            double shut = part == Part.SEAL ? 1 - time / Part.SEAL.seconds : 1;
            if (opened) {
                broken.paintHole(g, hole, shut, h);
            }
            paintCracks(g, hole, Math.hypot(w, h) / 2, shut);
        }
        if (over == null && (part == Part.CRAWL || part == Part.DRAG)) {
            paintActors(g, new Rectangle(0, 0, w, h));
        }
        g.dispose();
    }

    /** Lines from the middle to the edges, a little longer with each blow. */
    private void paintCracks(Graphics2D g, Rectangle2D hole, double reach, double strength) {
        int blows = BLOWS.length;
        if (part == Part.CRACKS) {
            blows = 0;
            while (blows < BLOWS.length && time >= BLOWS[blows]) {
                blows++;
            }
            double since = time - BLOWS[Math.max(0, blows - 1)];
            if (since < 0.07) {
                g.setColor(Theme.alpha(Color.WHITE, 0.55f));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        }
        broken.paintCracks(g, hole, opened, reach * blows / BLOWS.length, strength, getHeight());
    }

    /** The drawn moment when it comes through: closer and closer, and it shakes. */
    private void paintThrough(Graphics2D g, int w, int h) {
        double t = time / Part.THROUGH.seconds;
        double k = Math.max(w / (double) glass.getWidth(), h / (double) glass.getHeight()) * (1.06 + 0.16 * t);
        double shake = h * 0.02 * (1 - t);
        double x = (w - glass.getWidth() * k) / 2 + Math.sin(time * 95) * shake;
        double y = (h - glass.getHeight() * k) / 2 + Math.cos(time * 81) * shake;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(glass, (int) x, (int) y, (int) Math.ceil(glass.getWidth() * k),
                (int) Math.ceil(glass.getHeight() * k), null);
        if (time < 0.08) {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
        }
    }

    /** The alligator, or the four with the chain. {@code game} is where the game window is. */
    private void paintActors(Graphics2D g, Rectangle game) {
        if (film == null) {
            return;
        }
        Rectangle2D hole = hole(game.width, game.height);
        double middleX = game.x + hole.getCenterX();
        double middleY = game.y + hole.getCenterY();
        double high = hole.getHeight() / 2 * 0.8 / BODY_HALF;
        double wide = high * 16 / 9;
        double back = game.x + hole.getMaxX() + hole.getWidth() * 0.15; // its cut off end, hidden behind the glass
        if (over == null) {
            wide = Math.min(wide, (back - game.x) * 1.04); // nothing goes over the edge of the window
        } else {
            wide = Math.min(wide, back); // nor over the edge of the screen
        }
        high = wide * 9 / 16;
        if (part == Part.CRAWL) {
            // it comes from the dark: what is still behind the glass is not seen
            Path2D edge = broken.edge(new Rectangle2D.Double(game.x + hole.getX(), game.y + hole.getY(), hole.getWidth(),
                    hole.getHeight()), 1);
            Area seen = new Area(edge);
            seen.add(new Area(new Rectangle2D.Double(middleX - 4 * wide, middleY - 4 * high, 4 * wide, 8 * high)));
            g.clip(seen);
            double way = 1 - Anim.Ease.OUT_CUBIC.apply(Math.min(1, time / 1.0));
            double right = back + way * wide * 0.8;
            paintFilm(g, right - wide, middleY - high * BODY_MIDDLE, wide, high);
        } else {
            double pull = Math.max(0, (time - LAST_HEAVE) / (Part.DRAG.seconds - LAST_HEAVE));
            double k = 1 - 0.92 * pull * pull;
            double centre = middleX - wide * 0.22 * (1 - pull * pull); // at the end all of them go into the hole
            centre = Math.max(centre, (over == null ? game.x : 0) + wide * k / 2);
            paintFilm(g, centre - wide * k / 2, middleY - high * k / 2, wide * k, high * k);
        }
    }

    private void paintFilm(Graphics2D g, double x, double y, double w, double h) {
        Graphics2D at = (Graphics2D) g.create();
        at.translate(x, y);
        film.paint(at, (int) Math.round(w), (int) Math.round(h));
        at.dispose();
    }
}
