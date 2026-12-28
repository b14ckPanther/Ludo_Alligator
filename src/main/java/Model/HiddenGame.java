package Model;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Hides a saved game in the colors of a picture and finds it again. Every pixel has a red, a green and a blue
 * value from 0 to 255; the last bit of each one carries one bit of the game, so a color changes by one step at
 * most and nobody can see it. The picture must be kept without loss, for example as PNG.
 *
 * <p>In front of the game stand a mark, its length and a checksum. A picture may come from anybody, so everything
 * read from it is checked, and {@link Game#restore} checks the values of the game itself.
 */
public final class HiddenGame {
    private static final int MARK = 0x4C55444F; // "LUDO"
    private static final int HEAD = 3 * Integer.BYTES;
    private static final int BITS_IN_PIXEL = 3;
    /** A game takes about 1,000 bytes. More than this is not one of ours. */
    private static final int LONGEST = 64 * 1024;

    private HiddenGame() { }

    /**
     * Writes the game into the pixels (0xRRGGBB, as a picture keeps them).
     *
     * @throws IllegalArgumentException if the picture is too small for it
     */
    public static void hide(SavedGame game, int[] pixels) {
        byte[] text;
        try {
            text = packed(SavedGameStore.write(game).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't write the game", e);
        }
        byte[] all = ByteBuffer.allocate(HEAD + text.length).putInt(MARK).putInt(text.length).putInt(checksum(text))
                .put(text).array();
        if (all.length * 8L > (long) pixels.length * BITS_IN_PIXEL) {
            throw new IllegalArgumentException("The picture is too small for a game");
        }
        for (int bit = 0; bit < all.length * 8; bit++) {
            int value = all[bit / 8] >> (7 - bit % 8) & 1;
            int place = 8 * (bit % BITS_IN_PIXEL);
            int at = bit / BITS_IN_PIXEL;
            pixels[at] = pixels[at] & ~(1 << place) | value << place;
        }
    }

    /** The game in these pixels, or empty if there is none or it was damaged. */
    public static Optional<SavedGame> find(int[] pixels) {
        if (pixels.length * (long) BITS_IN_PIXEL < HEAD * 8L) {
            return Optional.empty();
        }
        ByteBuffer head = ByteBuffer.wrap(read(pixels, 0, HEAD));
        int mark = head.getInt();
        int length = head.getInt();
        int sum = head.getInt();
        if (mark != MARK || length <= 0 || length > LONGEST
                || (HEAD + length) * 8L > pixels.length * (long) BITS_IN_PIXEL) {
            return Optional.empty();
        }
        byte[] text = read(pixels, HEAD, length);
        if (checksum(text) != sum) {
            return Optional.empty();
        }
        try {
            SavedGame game = SavedGameStore.read(new String(unpacked(text), StandardCharsets.UTF_8));
            return Optional.of(withoutLog(game));
        } catch (IOException | DataFormatException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** The log is free text, and a picture can come from anybody: the game goes on with an empty one. */
    private static SavedGame withoutLog(SavedGame g) {
        return new SavedGame(g.difficulty(), g.playedMillis(), g.seats(), g.specials(), g.current(), g.phase(),
                g.sixesInRow(), g.bonusRolls(), g.extraRoll(), g.lastRoll(), g.lastRollWasBonus(), g.question(),
                g.questionBy(), g.asked(), List.of(), g.powers(), g.duel(), g.teams());
    }

    private static byte[] read(int[] pixels, int from, int count) {
        byte[] out = new byte[count];
        for (int i = 0; i < count * 8; i++) {
            int bit = from * 8 + i;
            int value = pixels[bit / BITS_IN_PIXEL] >> 8 * (bit % BITS_IN_PIXEL) & 1;
            out[i / 8] |= (byte) (value << (7 - i % 8));
        }
        return out;
    }

    private static int checksum(byte[] bytes) {
        CRC32 sum = new CRC32();
        sum.update(bytes);
        return (int) sum.getValue();
    }

    private static byte[] packed(byte[] bytes) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(bytes);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[1024];
            while (!deflater.finished()) {
                out.write(part, 0, deflater.deflate(part));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static byte[] unpacked(byte[] bytes) throws DataFormatException {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(bytes);
            byte[] out = new byte[LONGEST];
            int length = inflater.inflate(out);
            if (!inflater.finished()) {
                throw new DataFormatException("Too long, or cut off");
            }
            return java.util.Arrays.copyOf(out, length);
        } finally {
            inflater.end();
        }
    }
}
