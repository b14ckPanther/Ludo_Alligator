package View.game;

import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Movie;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The camera flies through the room and between the pieces, up to where the game is seen from
 * (art/damascus/flight.py). Every board, a table with a level, shows its own flight the first
 * time a new game is played on it after the game was opened.
 * The last picture lies exactly on the board of the game and melts into it. A click or a key skips it.
 */
final class Flight extends JComponent {
    /** Where the picture of the board lies in a window of this size. */
    interface Place {
        Rectangle2D.Double in(int w, int h);
    }

    /** The first picture must be there within this time, or the game goes on without the flight. */
    private static final double PATIENCE = 2.0;
    private static final double FADE_IN = 0.3;
    /** From here on the picture goes to the place of the board in this window. */
    private static final double SETTLE_FROM = 0.6;
    /** From here on the real board is seen through it. */
    private static final double MELT_FROM = 0.92;

    static final String CLIP = "films/flight";

    /** The films that were shown since the game was opened. */
    private static final Set<String> SHOWN = new HashSet<>();

    private final FrameClock clock = new FrameClock(this::tick);
    private final Place board;
    private Movie movie;
    private Runnable after;
    private long openedAt;
    private long firstPicture;

    Flight(Place board) {
        this.board = board;
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    static String path(Settings.Board board, int size) {
        return "/damascus/flights/" + board.name().toLowerCase(java.util.Locale.ROOT) + "-" + size + ".reel";
    }

    static boolean isDue(String film) {
        return !SHOWN.contains(film) && Quality.scenes() && Settings.on(Settings.Flag.FLIGHT);
    }

    /** Every board shows its flight again, as after opening the game. */
    static void again() {
        SHOWN.clear();
    }

    boolean isOpen() {
        return after != null;
    }

    /** Plays the flight and then calls done. If it isn't due it returns false and done is never called. */
    boolean play(Settings.Board look, int size, Runnable done) {
        String film = path(look, size);
        if (!isDue(film)) {
            return false;
        }
        SHOWN.add(film);
        begin(film, done);
        return true;
    }

    /** Plays the flight also if it was seen before or is turned off in the options. */
    void show(Settings.Board look, int size, Runnable done) {
        if (Quality.scenes()) {
            begin(path(look, size), done);
        } else {
            done.run();
        }
    }

    private void begin(String film, Runnable done) {
        close();
        after = done;
        openedAt = System.nanoTime();
        firstPicture = -1;
        movie = new Movie(film);
        Thread sound = new Thread(() -> Sfx.get().loadClips(List.of(CLIP)), "flight-sound");
        sound.setDaemon(true);
        sound.start();
        setOpaque(true); // nothing under it has to be painted
        setVisible(true);
        clock.start();
    }

    private void tick() {
        if (firstPicture < 0 && movie.isReady()) {
            firstPicture = System.nanoTime();
            Sfx.get().playClip(CLIP, 0.7f);
        }
        if (movie.isOver() || firstPicture < 0 && seconds(openedAt) > PATIENCE) {
            skip();
            return;
        }
        boolean melting = movie.position() >= MELT_FROM;
        if (melting && isOpaque()) {
            setOpaque(false);
        }
        if (melting || movie.isNextDue()) {
            repaint();
        }
    }

    private static double seconds(long since) {
        return (System.nanoTime() - since) / 1e9;
    }

    /** Ends the flight now and goes on with the game. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the flight and forgets what comes after it, for example when the game is left. */
    void close() {
        if (after == null) {
            return;
        }
        after = null;
        clock.stop();
        movie.close();
        movie = null;
        Sfx.get().stopClips();
        setVisible(false);
    }

    /** The whole window at first, and in the end the place of the board in this window. */
    static Rectangle2D.Double lies(double position, Rectangle2D.Double end, int w, int h) {
        double wide = Math.max(w, h * 1.6);
        double k = Anim.clamp01((position - SETTLE_FROM) / (MELT_FROM - SETTLE_FROM));
        k = k * k * (3 - 2 * k);
        double x = (w - wide) / 2;
        double y = (h - wide / 1.6) / 2;
        double now = wide + (end.width - wide) * k;
        return new Rectangle2D.Double(x + (end.x - x) * k, y + (end.y - y) * k, now, now / 1.6);
    }

    static double seen(double position) {
        return 1 - Anim.clamp01((position - MELT_FROM) / (1 - MELT_FROM));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (movie == null) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        double position = movie.position();
        double seen = isOpaque() ? 1 : seen(position);
        g.setComposite(AlphaComposite.SrcOver.derive((float) seen));
        g.setColor(Color.BLACK);
        if (seen == 1) {
            g.fillRect(0, 0, w, h);
        }
        if (firstPicture >= 0) {
            Rectangle2D.Double r = lies(position, board.in(w, h), w, h);
            Graphics2D picture = (Graphics2D) g.create();
            picture.translate(r.x, r.y);
            movie.paint(picture, (int) Math.round(r.width), (int) Math.round(r.height));
            picture.dispose();
            double dark = 1 - seconds(firstPicture) / FADE_IN;
            if (dark > 0) {
                g.setColor(new Color(0, 0, 0, (int) (255 * Anim.clamp01(dark))));
                g.fillRect(0, 0, w, h);
            }
            paintHint(g, w, h);
        }
        g.dispose();
    }

    private static void paintHint(Graphics2D g, int w, int h) {
        String hint = "Click or press Space to skip";
        g.setFont(Theme.ui(600, 13f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(0, 0, 0, 150));
        Words.draw(g, hint, w - Words.width(fm, hint) - 27, h - 25);
        g.setColor(Theme.alpha(Theme.CHALK, 0.75f));
        Words.draw(g, hint, w - Words.width(fm, hint) - 28, h - 26);
    }
}
