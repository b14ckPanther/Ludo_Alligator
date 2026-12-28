package View.game;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;

/**
 * Pictures that are shown one after the other, like a film. They are read a little before they are needed and let go
 * right after, so only a few of them are in memory.
 */
final class Reel<T> {
    private static final int AHEAD = 12;
    private static final int READERS = 3;

    private final int pictures;
    private final IntFunction<T> reader;
    private final Map<Integer, T> ready = new ConcurrentHashMap<>();
    private int next;
    /** The picture that is shown now. The readers stay a few pictures before it. */
    private int now;
    private boolean closed;
    private T last;

    /** @param reader reads the picture with this number; it is called on other threads */
    Reel(String name, int pictures, IntFunction<T> reader) {
        this.pictures = pictures;
        this.reader = reader;
        for (int i = 0; i < READERS; i++) {
            Thread thread = new Thread(this::read, name + "-" + i);
            thread.setDaemon(true);
            thread.start();
        }
    }

    /** The picture with this number, or the newest one before it, or null when nothing could be read yet. */
    T at(int wanted) {
        synchronized (this) {
            now = wanted;
            notifyAll();
        }
        // a slow computer shows the newest picture it has
        for (int i = wanted; i >= 0; i--) {
            T picture = ready.get(i);
            if (picture != null) {
                last = picture;
                int seen = i;
                ready.keySet().removeIf(k -> k < seen);
                break;
            }
        }
        return last;
    }

    synchronized void close() {
        closed = true;
        ready.clear();
        last = null;
        notifyAll();
    }

    private void read() {
        for (int i = take(); i >= 0; i = take()) {
            T picture = reader.apply(i);
            synchronized (this) {
                if (!closed) {
                    ready.put(i, picture);
                }
            }
        }
    }

    /** The number of the next picture to read, or -1 when there is nothing left to do. */
    private synchronized int take() {
        while (!closed && next < pictures && next > now + AHEAD) {
            try {
                wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return -1;
            }
        }
        // what is already over is not read any more
        next = Math.max(next, now);
        return closed || next >= pictures ? -1 : next++;
    }
}
