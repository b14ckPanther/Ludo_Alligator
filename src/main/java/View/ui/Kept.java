package View.ui;

import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Big pictures that were made for one size of the window, kept for the next
 * time a screen is opened. The ones that were not used for the longest time
 * go first when they take too much memory.
 */
public final class Kept {
    private static final long MOST_BYTES = 110L << 20;
    private static final Map<String, BufferedImage> PICTURES = new LinkedHashMap<>(16, 0.75f, true);

    private Kept() { }

    /** The picture with this name, made now if it is not there. */
    public static BufferedImage get(String name, Supplier<BufferedImage> maker) {
        synchronized (PICTURES) {
            BufferedImage there = PICTURES.get(name);
            if (there != null) {
                return there;
            }
        }
        BufferedImage made = maker.get();
        synchronized (PICTURES) {
            PICTURES.put(name, made);
            long all = PICTURES.values().stream().mapToLong(Kept::bytes).sum();
            var oldest = PICTURES.values().iterator();
            while (all > MOST_BYTES && PICTURES.size() > 1) {
                all -= bytes(oldest.next());
                oldest.remove();
            }
        }
        return made;
    }

    /** Lets go of the pictures whose name starts like this. They are made again when they are needed. */
    public static void letGo(String start) {
        synchronized (PICTURES) {
            PICTURES.keySet().removeIf(name -> name.startsWith(start));
        }
    }

    private static long bytes(BufferedImage picture) {
        return 4L * picture.getWidth() * picture.getHeight();
    }
}
