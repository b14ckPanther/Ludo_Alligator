package View.ui;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * A short film made of pictures (art/damascus/pack_movie.py). A thread of its
 * own reads a few pictures ahead, so drawing one is as cheap as any other
 * picture. When the computer is slow, pictures are skipped and the film still
 * ends on time.
 */
public final class Movie {
    /** Pictures read ahead of the one on the screen. */
    private static final int AHEAD = 6;

    private record Frame(int number, BufferedImage picture) { }

    private final String path;
    private final BlockingQueue<Frame> ready = new ArrayBlockingQueue<>(AHEAD);
    private volatile boolean closed;
    private volatile boolean broken;
    private volatile int count = -1;
    private volatile int fps = 24;
    /** The picture the film should show now; the reader skips the ones before it. */
    private volatile int wanted;
    private Frame now;
    private long startedAt = -1;

    /** Opens the film and starts to read it. */
    public Movie(String path) {
        this.path = path;
        Thread reader = new Thread(this::read, "ludo-movie");
        reader.setDaemon(true);
        reader.start();
    }

    private void read() {
        try (InputStream file = Movie.class.getResourceAsStream(path)) {
            if (file == null) {
                throw new IOException(path + " is missing");
            }
            DataInputStream in = new DataInputStream(new BufferedInputStream(file, 1 << 16));
            fps = in.readInt();
            int[] sizes = new int[in.readInt()];
            for (int i = 0; i < sizes.length; i++) {
                sizes[i] = in.readInt();
            }
            count = sizes.length;
            for (int i = 0; i < sizes.length && !closed; i++) {
                byte[] bytes = in.readNBytes(sizes[i]);
                if (i < wanted && i < sizes.length - 1) {
                    continue; // too late for this one
                }
                Frame frame = new Frame(i, ImageIO.read(new ByteArrayInputStream(bytes)));
                while (!closed && !ready.offer(frame, 100, TimeUnit.MILLISECONDS)) {
                    // wait for room
                }
            }
        } catch (IOException | RuntimeException e) {
            broken = true; // whoever plays it goes on without the film
            System.err.println("Film " + path + ": " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** True once there is a picture to show. */
    public boolean isReady() {
        return now != null || !ready.isEmpty();
    }

    /** True when the film can't be played. */
    public boolean isBroken() {
        return broken;
    }

    /** Between 0 and 1; the film starts to run with the first picture that is drawn. */
    public double position() {
        if (startedAt < 0 || count <= 0) {
            return 0;
        }
        return Math.min(1, (System.nanoTime() - startedAt) / 1e9 * fps / count);
    }

    public boolean isOver() {
        return broken || position() >= 1;
    }

    /** Draws the picture of this moment over the whole area, cutting what is too much. False if there is none yet. */
    public boolean paint(Graphics2D g, int w, int h) {
        if (startedAt < 0 && isReady()) {
            startedAt = System.nanoTime();
        }
        if (startedAt >= 0 && count > 0) {
            wanted = Math.min(count - 1, (int) ((System.nanoTime() - startedAt) / 1e9 * fps));
        }
        Frame next = ready.peek();
        while (next != null && (now == null || next.number() <= wanted)) {
            now = ready.poll();
            next = ready.peek();
        }
        if (now == null) {
            return false;
        }
        BufferedImage picture = now.picture();
        double k = Math.max(w / (double) picture.getWidth(), h / (double) picture.getHeight());
        int pw = (int) Math.ceil(picture.getWidth() * k);
        int ph = (int) Math.ceil(picture.getHeight() * k);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, (w - pw) / 2, (h - ph) / 2, pw, ph, null);
        return true;
    }

    /** Stops the reader and lets the pictures go. */
    public void close() {
        closed = true;
        ready.clear();
    }
}
