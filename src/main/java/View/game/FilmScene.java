package View.game;

import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Movie;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * A short film over the whole game screen: the alligator hunts the quarter after
 * a bad surprise, and the four heroes beat it when the game is over. A click or
 * a key skips it. The game goes on by itself when the film is over or can't be played.
 */
final class FilmScene extends JComponent {
    enum Film {
        PURSUIT("pursuit"), FINAL("final");

        private final String file;

        Film(String file) {
            this.file = file;
        }

        String picturesPath() {
            return "/damascus/movies/" + file + ".reel";
        }

        String clip() {
            return "films/" + file;
        }
    }

    /** The film must show its first picture within this time, or the game goes on without it. */
    private static final double PATIENCE = 2.0;
    private static final double FADE_IN = 0.18;
    /** The last part of the film in which it gets dark. */
    private static final double DARK_FROM = 0.95;

    private final FrameClock clock = new FrameClock(this::tick);
    private Movie movie;
    private Film film;
    private Runnable after;
    private long openedAt;
    private long firstPicture;

    FilmScene() {
        setOpaque(true); // nothing under it has to be painted
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                skip();
            }
        });
    }

    boolean isOpen() {
        return after != null;
    }

    /** Plays the film, then calls done. Without effects there is no film and done is called right away. */
    void play(Film film, Runnable done) {
        close();
        if (!Quality.particles()) {
            done.run();
            return;
        }
        this.film = film;
        after = done;
        openedAt = System.nanoTime();
        firstPicture = -1;
        movie = new Movie(film.picturesPath());
        Thread sound = new Thread(() -> Sfx.get().loadClips(List.of(film.clip())), "film-sound");
        sound.setDaemon(true);
        sound.start();
        setVisible(true);
        clock.start();
    }

    private void tick() {
        if (firstPicture < 0 && movie.isReady()) {
            firstPicture = System.nanoTime();
            Sfx.get().playClip(film.clip(), 0.9f);
        }
        boolean late = firstPicture < 0 && seconds(openedAt) > PATIENCE;
        if (movie.isOver() || late) {
            skip();
        } else if (movie.isNextDue()) {
            repaint();
        }
    }

    private static double seconds(long since) {
        return (System.nanoTime() - since) / 1e9;
    }

    /** Ends the film now and goes on with the game. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the film and forgets what comes after it, for example when the game is left. */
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

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        if (movie != null && firstPicture >= 0 && movie.paint(g, w, h)) {
            double out = (movie.position() - DARK_FROM) / (1 - DARK_FROM);
            double dark = Math.max(1 - seconds(firstPicture) / FADE_IN, out);
            if (dark > 0) {
                g.setColor(new Color(0, 0, 0, (int) (255 * Anim.clamp01(dark))));
                g.fillRect(0, 0, w, h);
            }
            String hint = "Click or press Space to skip";
            g.setFont(Theme.ui(600, 13f));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(new Color(0, 0, 0, 150));
            g.drawString(hint, w - fm.stringWidth(hint) - 27, h - 25);
            g.setColor(Theme.alpha(Theme.CHALK, 0.75f));
            g.drawString(hint, w - fm.stringWidth(hint) - 28, h - 26);
        }
        g.dispose();
    }
}
