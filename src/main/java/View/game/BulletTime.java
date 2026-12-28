package View.game;

import Model.PlayerColor;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The slow moment before the first capture of a game: the camera swings round both pieces while they almost stand
 * still, and the piece that is hit gets cracks. The pictures come from art/damascus/bullet.py. They are read a little
 * before they are needed and let go right after, so only a few of them are in memory.
 */
final class BulletTime {
    static final int PICTURES = 48;
    /** How long the camera moves, and then how long everything stands still. */
    private static final double SWING = 1.92;
    private static final double STILL = 0.38;
    static final double SECONDS = SWING + STILL;

    private static final String FOLDER = "/damascus/bullet/";
    private static final int AHEAD = 12;
    private static final int READERS = 3;
    private static final Properties PLACES = places();

    /** A part of the picture and where it lies in the scene. */
    record Part(BufferedImage image, int x, int y) { }

    /** One moment: the board, the piece that is hit and the one that hits. */
    record Shot(BufferedImage back, Part whole, Part hit) { }

    private final String attacker;
    private final String victim;
    private final Map<Integer, Shot> shots = new ConcurrentHashMap<>();
    private int next;
    /** The picture that is shown now. The readers stay a few pictures before it. */
    private int now;
    private boolean closed;
    private Shot last;

    BulletTime(PlayerColor attacker, PlayerColor victim) {
        this.attacker = "hit-" + attacker.name().toLowerCase(Locale.ROOT);
        this.victim = "whole-" + victim.name().toLowerCase(Locale.ROOT);
        for (int i = 0; i < READERS; i++) {
            Thread reader = new Thread(this::read, "bullet-time-" + i);
            reader.setDaemon(true);
            reader.start();
        }
    }

    /** Which picture is seen after this many seconds. */
    static int pictureAt(double seconds) {
        return (int) Math.max(0, Math.min(PICTURES - 1, seconds / SWING * PICTURES));
    }

    /** What is seen after this many seconds, or null when nothing could be read yet. */
    Shot at(double seconds) {
        int wanted = pictureAt(seconds);
        synchronized (this) {
            now = wanted;
            notifyAll();
        }
        // a slow computer shows the newest picture it has
        for (int i = wanted; i >= 0; i--) {
            Shot shot = shots.get(i);
            if (shot != null) {
                last = shot;
                int seen = i;
                shots.keySet().removeIf(k -> k < seen);
                break;
            }
        }
        return last;
    }

    synchronized void close() {
        closed = true;
        shots.clear();
        last = null;
        notifyAll();
    }

    private void read() {
        for (int i = take(); i >= 0; i = take()) {
            Shot shot = shot(i);
            synchronized (this) {
                if (!closed) {
                    shots.put(i, shot);
                }
            }
        }
    }

    /** The number of the next picture to read, or -1 when there is nothing left to do. */
    private synchronized int take() {
        while (!closed && next < PICTURES && next > now + AHEAD) {
            try {
                wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return -1;
            }
        }
        // what is already over is not read any more
        next = Math.max(next, now);
        return closed || next >= PICTURES ? -1 : next++;
    }

    private Shot shot(int i) {
        return new Shot(picture("back-" + i + ".jpg", BufferedImage.TYPE_INT_RGB), part(victim + "-" + i), part(attacker + "-" + i));
    }

    static Part part(String name) {
        BufferedImage image = picture(name + ".png", BufferedImage.TYPE_INT_ARGB_PRE);
        String[] place = PLACES.getProperty(name).split(",");
        return new Part(image, Integer.parseInt(place[0]), Integer.parseInt(place[1]));
    }

    /** Where a part lies in the scene. */
    static Rectangle placeOf(String name) {
        Part part = part(name);
        return new Rectangle(part.x, part.y, part.image.getWidth(), part.image.getHeight());
    }

    static BufferedImage picture(String file, int type) {
        URL url = BulletTime.class.getResource(FOLDER + file);
        try {
            BufferedImage raw = ImageIO.read(url);
            BufferedImage out = new BufferedImage(raw.getWidth(), raw.getHeight(), type);
            var g = out.createGraphics();
            g.drawImage(raw, 0, 0, null);
            g.dispose();
            return out;
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture " + file, e);
        }
    }

    private static Properties places() {
        Properties places = new Properties();
        try (InputStream in = BulletTime.class.getResourceAsStream(FOLDER + "places.properties")) {
            if (in == null) {
                throw new IOException("places.properties is not in the jar");
            }
            places.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Missing places of the slow moment", e);
        }
        return places;
    }
}
