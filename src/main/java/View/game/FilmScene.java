package View.game;

import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Movie;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * A short film over the whole game screen: the alligator rises behind the four players
 * after a bad surprise, they beat it when the game is over, and it takes all of them
 * when The Hunt is lost. The music is silent while it is on. A click or a key skips it. The game goes on by itself when the film is over or can't be played.
 */
final class FilmScene extends JComponent {
    enum Film {
        PURSUIT("pursuit", new Line(0.5, 1.7, "It's here."), new Line(1.9, 3.3, "Let it come.")),
        FINAL("final", new Line(2.1, 3.1, "Now!"), new Line(3.65, 4.9, "Take this!"), new Line(8.55, 9.7, "It's over.")),
        LOST("lost", new Line(1.9, 3.3, "Run!"), new Line(4.9, 6.1, "It can't be..."));

        private final String file;
        private final List<Line> lines;

        Film(String file, Line... lines) {
            this.file = file;
            this.lines = List.of(lines);
        }

        List<Line> lines() {
            return lines;
        }

        String picturesPath() {
            return "/damascus/movies/" + file + ".reel";
        }

        String clip() {
            return "films/" + file;
        }
    }

    /** A subtitle, and between which seconds of the film it is seen. */
    record Line(double from, double to, String text) { }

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
        if (!Quality.scenes()) {
            done.run();
            return;
        }
        this.film = film;
        after = done;
        openedAt = System.nanoTime();
        firstPicture = -1;
        Sfx.get().holdMusic(true); // the film has its own sound
        movie = new Movie(film.picturesPath());
        Thread sound = new Thread(() -> {
            Sfx.get().loadClips(List.of(film.clip()));
            film.lines().forEach(line -> CutInPictures.keepWord(line.text()));
        }, "film-sound");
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
        Sfx.get().holdMusic(false);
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
            paintLines(g, w, h, seconds(firstPicture));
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
            Words.draw(g, hint, w - Words.width(fm, hint) - 27, h - 25);
            g.setColor(Theme.alpha(Theme.CHALK, 0.75f));
            Words.draw(g, hint, w - Words.width(fm, hint) - 28, h - 26);
        }
        g.dispose();
    }

    /** What is said now, in the middle near the bottom. It slams in like the words of the cut-ins. */
    private void paintLines(Graphics2D g, int w, int h, double now) {
        for (Line line : film.lines()) {
            if (now >= line.from() && now < line.to()) {
                CaptureCutIn.sayInTheMiddle(g, line.text(), w * 0.5, h * 0.86, h * 0.15, w * 0.8, now - line.from());
            }
        }
    }
}
