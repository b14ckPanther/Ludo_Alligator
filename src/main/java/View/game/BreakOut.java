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
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The furious alligator breaks the glass of the game and crawls out onto the desktop, until the
 * four players drag it back with the chain. A full screen game steps back to a smaller window for
 * it. Where a see-through window is not possible, the same scene plays inside the game.
 */
final class BreakOut extends JComponent {
    /** The parts of the scene, one after the other, with their seconds. */
    enum Part {
        CRACKS(0.95), THROUGH(0.6), STEP_BACK(0), CRAWL(4), DRAG(4), SEAL(0.3);

        private final double seconds;

        Part(double seconds) {
            this.seconds = seconds;
        }
    }

    static final String CRAWL = "/damascus/hunt/crawl.reel";
    static final String DRAG = "/damascus/hunt/drag.reel";
    static final String GLASS = "/damascus/hunt/glass.jpg";
    static final List<String> CLIPS = List.of("hunt/glass", "hunt/crawl", "hunt/drag");
    private static final Color ICE = new Color(0xDCEBF2);
    /** When the glass gets its next cracks, in seconds. */
    private static final double[] BLOWS = {0, 0.38, 0.7};
    private static final int RAYS = 22;
    /** Where the body of the crawling alligator is cut off, as parts of the picture's height. */
    private static final double BODY_MIDDLE = 0.49;
    private static final double BODY_HALF = 0.23;
    /** The last heave of the four, in seconds of their film. */
    private static final double LAST_HEAVE = 3.45;

    private final double[] far = new double[RAYS];
    private final double[] bend = new double[RAYS];
    private Part part;
    private double time;
    private boolean opened;
    private Movie film;
    /** The film of the four, read ahead while the alligator is still out. */
    private Movie nextFilm;
    private BufferedImage glass;
    private Anim.Tween running;
    private Runnable after;
    private JWindow over;

    BreakOut() {
        setOpaque(false);
        setVisible(false);
        Random r = new Random(7);
        for (int i = 0; i < RAYS; i++) {
            far[i] = 0.78 + r.nextDouble() * 0.44;
            bend[i] = (r.nextDouble() - 0.5) * 0.16;
        }
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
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
        setVisible(true);
        Thread reader = new Thread(this::readGlass, "glass-picture");
        reader.setDaemon(true);
        reader.start();
        begin(Part.CRACKS);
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
                opened = true;
                repaint();
                stepBack();
                return;
            }
            case CRAWL -> {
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

    private void stepBack() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (!(window instanceof DesktopWindow game) || !game.canStepBack() || !seeThrough(window)) {
            begin(Part.CRAWL);
            return;
        }
        Runnable mine = after;
        game.stepBack(() -> {
            if (part != Part.STEP_BACK || after != mine) {
                return; // skipped meanwhile
            }
            over = new Desktop(window);
            over.setFocusableWindowState(false); // the keys stay with the game
            over.setAlwaysOnTop(true);
            over.setBackground(new Color(0, true));
            over.setBounds(window.getGraphicsConfiguration().getBounds());
            over.setVisible(true);
            begin(Part.CRAWL);
        });
    }

    /** Not on Linux: it says yes there, but without a compositor the window is black. */
    private static boolean seeThrough(Window window) {
        return !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux") && window.getGraphicsConfiguration().getDevice()
                .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
    }

    /**
     * What is over the desktop: only the alligator and the players, everything else is see-through.
     * It paints itself, because Swing wipes a see-through window before every picture, and then the
     * alligator would flash.
     */
    private final class Desktop extends JWindow {
        /** The next picture is finished here first, so the desktop is never seen through it. */
        private transient VolatileImage next;

        Desktop(Window game) {
            super(game);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    skip();
                }
            });
        }

        @Override
        public void paint(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.Src); // the old picture goes and the new one comes in one step
            int tries = 0;
            do {
                if (next == null || next.getWidth() != getWidth() || next.getHeight() != getHeight()
                        || next.validate(getGraphicsConfiguration()) == VolatileImage.IMAGE_INCOMPATIBLE) {
                    next = getGraphicsConfiguration().createCompatibleVolatileImage(getWidth(), getHeight(),
                            Transparency.TRANSLUCENT);
                    next.validate(getGraphicsConfiguration());
                }
                paintNext();
                g.drawImage(next, 0, 0, null);
            } while (next.contentsLost() && ++tries < 3);
            g.dispose();
        }

        private void paintNext() {
            Graphics2D g = next.createGraphics();
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setComposite(AlphaComposite.SrcOver);
            if (BreakOut.this.isShowing()) {
                Point game = SwingUtilities.convertPoint(BreakOut.this, 0, 0, this);
                paintActors(Theme.quality(g), new Rectangle(game, BreakOut.this.getSize()));
            }
            g.dispose();
        }

        @Override
        public void dispose() {
            super.dispose();
            if (next != null) {
                next.flush();
                next = null;
            }
        }
    }

    private void closeOver() {
        if (over != null) {
            over.dispose();
            over = null;
        }
    }

    // ------------------------------------------------------------------ the end

    /** Ends the scene now and goes on with the game. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the scene, puts the window back and forgets what comes after it. */
    void close() {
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
        if (part != null) {
            part = null;
            setVisible(false);
            if (SwingUtilities.getWindowAncestor(this) instanceof DesktopWindow game) {
                game.comeBack();
            }
        }
    }

    // ------------------------------------------------------------------ the pictures

    /** The middle of the hole and how far it goes, in a game window of this size. */
    static Rectangle2D hole(double w, double h) {
        double high = h * 0.3;
        double wide = Math.min(w * 0.3, high * 1.35);
        return new Rectangle2D.Double(w * 0.5 - wide, h * 0.54 - high, 2 * wide, 2 * high);
    }

    private Path2D jagged(Rectangle2D hole, double size) {
        Path2D path = new Path2D.Double();
        for (int i = 0; i < RAYS; i++) {
            double angle = 2 * Math.PI * i / RAYS + bend[i];
            double x = hole.getCenterX() + Math.cos(angle) * hole.getWidth() / 2 * far[i] * size;
            double y = hole.getCenterY() + Math.sin(angle) * hole.getHeight() / 2 * far[i] * size;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (part == null) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        Rectangle2D hole = hole(w, h);
        if (part == Part.THROUGH && glass != null) {
            paintThrough(g, w, h);
        } else {
            double shut = part == Part.SEAL ? 1 - time / Part.SEAL.seconds : 1;
            if (opened) {
                Path2D edge = jagged(hole, shut);
                g.setColor(Color.BLACK);
                g.fill(edge);
                g.setColor(ICE);
                g.setStroke(new BasicStroke(h / 260f));
                g.draw(edge);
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
        double length = reach * blows / BLOWS.length;
        for (int i = 0; i < RAYS; i++) {
            double angle = 2 * Math.PI * i / RAYS + bend[i];
            double from = opened ? hole.getHeight() / 2 * far[i] : 0;
            Path2D line = new Path2D.Double();
            line.moveTo(hole.getCenterX() + Math.cos(angle) * from, hole.getCenterY() + Math.sin(angle) * from);
            for (int k = 1; k <= 5; k++) {
                double d = from + (length * far[i] - from) * k / 5;
                double a = angle + bend[(i + k * 5) % RAYS] * (k % 2 == 0 ? 1 : -1);
                line.lineTo(hole.getCenterX() + Math.cos(a) * d, hole.getCenterY() + Math.sin(a) * d);
            }
            g.setStroke(new BasicStroke(getHeight() / 300f));
            g.setColor(Theme.alpha(Color.BLACK, (float) (0.55 * strength)));
            g.translate(1.5, 1.5);
            g.draw(line);
            g.translate(-1.5, -1.5);
            g.setStroke(new BasicStroke(getHeight() / 520f));
            g.setColor(Theme.alpha(ICE, (float) (0.9 * strength)));
            g.draw(line);
        }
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
            high = wide * 9 / 16;
        }
        if (part == Part.CRAWL) {
            // it comes from the dark: what is still behind the glass is not seen
            Path2D edge = jagged(new Rectangle2D.Double(game.x + hole.getX(), game.y + hole.getY(), hole.getWidth(),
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
            if (over == null) {
                centre = Math.max(centre, game.x + wide * k / 2);
            }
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
