package View.ui;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.VolatileImage;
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
    private final boolean cutOut;
    private final BlockingQueue<Frame> ready = new ArrayBlockingQueue<>(AHEAD);
    private volatile boolean closed;
    private volatile boolean broken;
    private volatile int count = -1;
    private volatile int fps = 24;
    /** The picture the film should show now; the reader skips the ones before it. */
    private volatile int wanted;
    private Frame now;
    private long startedAt = -1;
    private VolatileImage onCard;
    /** The frame that is on the graphics card. */
    private Frame copied;

    /** Opens the film and starts to read it. */
    public Movie(String path) {
        this(path, false);
    }

    /**
     * A film without a background: the lower half of every picture says how much of the upper half
     * is seen (art/damascus/pack_cutout.py).
     */
    public static Movie cutOut(String path) {
        return new Movie(path, true);
    }

    private Movie(String path, boolean cutOut) {
        this.path = path;
        this.cutOut = cutOut;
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
                Frame frame = new Frame(i, picture(bytes));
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

    private BufferedImage picture(byte[] bytes) throws IOException {
        BufferedImage jpeg = ImageIO.read(new ByteArrayInputStream(bytes));
        return cutOut ? cut(direct(jpeg)) : direct(jpeg);
    }

    /** The upper half of the picture, seen as much as the lower half is white. */
    private static BufferedImage cut(BufferedImage both) {
        int w = both.getWidth();
        int h = both.getHeight() / 2;
        int[] from = ((DataBufferInt) both.getRaster().getDataBuffer()).getData();
        BufferedImage picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        int[] to = ((DataBufferInt) picture.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < to.length; i++) {
            int seen = from[i + to.length] & 0xFF;
            if (seen < 12) {
                continue;
            }
            seen = seen > 243 ? 255 : seen;
            int c = from[i];
            to[i] = seen << 24 | (c >> 16 & 0xFF) * seen / 255 << 16 | (c >> 8 & 0xFF) * seen / 255 << 8
                    | (c & 0xFF) * seen / 255;
        }
        return picture;
    }

    /** The same picture in the format of the graphics card, so copying it there is quick. */
    private static BufferedImage direct(BufferedImage jpeg) {
        BufferedImage picture = new BufferedImage(jpeg.getWidth(), jpeg.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.drawImage(jpeg, 0, 0, null);
        g.dispose();
        return picture;
    }

    /** True when it is time for another picture than the one on the screen. */
    public boolean isNextDue() {
        if (startedAt < 0) {
            return isReady();
        }
        Frame next = ready.peek();
        return next != null && next.number() <= (System.nanoTime() - startedAt) / 1e9 * fps;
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

    /** How long the film has been running, in seconds. */
    public double seconds() {
        return startedAt < 0 ? 0 : (System.nanoTime() - startedAt) / 1e9;
    }

    public boolean isOver() {
        return broken || position() >= 1;
    }

    /** Draws the picture of this moment over the whole area, cutting what is too much. False if there is none yet. */
    public boolean paint(Graphics2D g, int w, int h) {
        takeFrame();
        if (now == null) {
            return false;
        }
        BufferedImage picture = now.picture();
        double k = Math.max(w / (double) picture.getWidth(), h / (double) picture.getHeight());
        int pw = (int) Math.ceil(picture.getWidth() * k);
        int ph = (int) Math.ceil(picture.getHeight() * k);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        GraphicsConfiguration device = g.getDeviceConfiguration();
        if (device.getDevice().getType() == GraphicsDevice.TYPE_IMAGE_BUFFER) {
            g.drawImage(picture, (w - pw) / 2, (h - ph) / 2, pw, ph, null);
            return true;
        }
        // a picture that is drawn only once would be scaled by the processor. So it is copied as it is
        // to one picture on the graphics card, and the card scales that one
        int tries = 0;
        do {
            copyToCard(device);
            g.drawImage(onCard, (w - pw) / 2, (h - ph) / 2, pw, ph, null);
        } while (onCard.contentsLost() && ++tries < 3);
        return true;
    }

    /** Takes the frame of this moment and drops the ones before it. */
    private void takeFrame() {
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
    }

    /** Puts the picture of now on the graphics card, if it is not there yet. */
    private void copyToCard(GraphicsConfiguration device) {
        BufferedImage picture = now.picture();
        int state = onCard == null ? VolatileImage.IMAGE_INCOMPATIBLE : onCard.validate(device);
        if (state != VolatileImage.IMAGE_OK) {
            copied = null; // the card lost the picture
        }
        if (state == VolatileImage.IMAGE_INCOMPATIBLE || onCard.getWidth() != picture.getWidth()
                || onCard.getHeight() != picture.getHeight()) {
            onCard = device.createCompatibleVolatileImage(picture.getWidth(), picture.getHeight(),
                    cutOut ? Transparency.TRANSLUCENT : Transparency.OPAQUE);
            onCard.validate(device);
            copied = null;
        }
        if (copied != now || onCard.contentsLost()) {
            Graphics2D gc = onCard.createGraphics();
            gc.setComposite(AlphaComposite.Src);
            gc.drawImage(picture, 0, 0, null);
            gc.dispose();
            copied = now;
        }
    }

    /** Stops the reader and lets the pictures go. */
    public void close() {
        closed = true;
        ready.clear();
        if (onCard != null) {
            onCard.flush();
            onCard = null;
        }
    }
}
