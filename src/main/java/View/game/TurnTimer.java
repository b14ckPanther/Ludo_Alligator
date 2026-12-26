package View.game;

import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.util.function.LongSupplier;

/**
 * The time a player has for each roll and each choice, if the option is on. It runs only while the game really waits
 * for the player: not during animations, scenes, the pause menu or a computer's turn. Questions keep their own
 * 45 seconds (P-QUE-3).
 */
final class TurnTimer {
    private static final int WARNING = 5;

    private final long full;
    private final LongSupplier clock;
    private final Runnable onTick;
    private final Runnable onEnd;
    private final Timer ticker = new Timer(100, e -> tick());
    /** Time left when it last stood still, and when it started to run again (-1 while it stands still). */
    private long left;
    private long since = -1;
    private long lastShown;

    /**
     * @param seconds time for one roll or choice, 0 for no limit
     * @param clock   the time now in milliseconds
     * @param onTick  the number on the ring changed
     * @param onEnd   the time is over; called once
     */
    TurnTimer(int seconds, LongSupplier clock, Runnable onTick, Runnable onEnd) {
        this.full = seconds * 1000L;
        this.clock = clock;
        this.onTick = onTick;
        this.onEnd = onEnd;
        this.left = full;
    }

    /** The game waits for something new: the whole time again, but it doesn't run yet. */
    void renew() {
        since = -1;
        left = full;
        ticker.stop();
    }

    /** The player can act now. */
    void go() {
        if (full > 0 && since < 0) {
            since = clock.getAsLong();
            ticker.start();
        }
    }

    /** Stands still and keeps the time that is left (pause). */
    void hold() {
        left = leftMillis();
        since = -1;
        ticker.stop();
    }

    boolean isRunning() {
        return since >= 0;
    }

    /** False when the option is off or nobody is being waited for: then nothing is drawn. */
    boolean isShown() {
        return full > 0 && (since >= 0 || left < full);
    }

    long leftMillis() {
        return since < 0 ? left : Math.max(0, left - (clock.getAsLong() - since));
    }

    long secondsLeft() {
        return (leftMillis() + 999) / 1000;
    }

    void tick() {
        if (since < 0) {
            return;
        }
        long now = secondsLeft();
        if (now <= 0) {
            renew();
            onTick.run();
            onEnd.run();
            return;
        }
        if (now != lastShown) {
            lastShown = now;
            if (now <= WARNING) {
                Sfx.get().play(Sfx.Sound.TICK);
            }
        }
        onTick.run();
    }

    /** The ring that empties, with the seconds in the middle. */
    void paint(Graphics2D g, double cx, double cy, double r) {
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.LINE_STRONG);
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(secondsLeft() <= WARNING ? Theme.DANGER : Theme.CHALK);
        g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, 90, 360.0 * leftMillis() / full, Arc2D.OPEN));
        g.setFont(Theme.mono(700, 15f));
        FontMetrics fm = g.getFontMetrics();
        String s = String.valueOf(secondsLeft());
        Words.draw(g, s, (float) (cx - Words.width(fm, s) / 2.0), (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0));
    }
}
