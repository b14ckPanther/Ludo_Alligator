package View.game;

import Model.Board;
import Model.PlayerColor;
import Model.Square;
import View.ui.Kept;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The pictures of the Damascus board. They were rendered with Blender (see
 * art/damascus) and lie in the jar. There is one picture of the whole board
 * for every kind of square; the screen takes each square from the picture
 * of its kind.
 */
public final class DamascusArt {
    /** Where the corners of the board are in the pictures, from 0 to 1: top left, top right, bottom right, bottom left. */
    static final double[] CORNERS = {0.131548, 0.349064, 0.598453, 0.349064, 0.697024, 0.916814, 0.032976, 0.916814};
    /** Pictures of a die that turns once round. */
    public static final int ROLL_FRAMES = 20;

    private static final Map<String, BufferedImage> SMALL = new ConcurrentHashMap<>();

    private DamascusArt() { }

    /** The name of the picture that has this kind of square. Start, arrow and home squares are on all of them. */
    static String kind(Square square) {
        return switch (square.type()) {
            case SAFE -> "safe";
            case SURPRISE -> "surprise";
            case QUESTION -> square.questionLevel().name().toLowerCase(Locale.ROOT);
            default -> "normal";
        };
    }

    /** The kinds of squares on this board, "normal" first. */
    static List<String> kinds(Board board) {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of("normal"),
                board.squares().stream().map(DamascusArt::kind)).distinct().toList();
    }

    static BufferedImage board(int size, String kind) {
        return read("board-" + size + "-" + kind + ".jpg");
    }

    /** The big picture of the gate, as on Home. */
    public static BufferedImage gate() {
        return Kept.get("start/gate", () -> read("gate/gate.jpg"));
    }

    /** The man who plays this color, from head to foot. */
    public static BufferedImage man(PlayerColor color) {
        return small("gate/" + color.name().toLowerCase(Locale.ROOT));
    }

    public static BufferedImage piece(PlayerColor color) {
        return small("piece-" + color.name().toLowerCase(Locale.ROOT));
    }

    /** A small picture (a piece or a die); it is kept, because it is needed all the time. */
    public static BufferedImage small(String name) {
        return SMALL.computeIfAbsent(name, n -> read(n + ".png"));
    }

    /** Reads the pieces and the dice now, so the first throw doesn't wait for them. Slow: not on the Swing thread. */
    static void preload() {
        java.util.stream.Stream.of("die", "mult").flatMap(kind -> java.util.stream.Stream.concat(
                java.util.stream.IntStream.range(0, ROLL_FRAMES).mapToObj(i -> String.format("%s-roll-%02d", kind, i)),
                java.util.stream.IntStream.rangeClosed(0, 6).mapToObj(i -> kind + "-" + i)))
                .parallel().forEach(DamascusArt::small);
        java.util.stream.IntStream.rangeClosed(1, 3).mapToObj(i -> "boost-" + i).forEach(DamascusArt::small);
        for (PlayerColor color : PlayerColor.values()) {
            piece(color);
        }
    }

    private static BufferedImage read(String file) {
        try (InputStream in = DamascusArt.class.getResourceAsStream("/damascus/" + file)) {
            if (in == null) {
                throw new IOException("Missing picture " + file);
            }
            BufferedImage raw = ImageIO.read(in);
            // the types the screen can copy fastest
            BufferedImage out = new BufferedImage(raw.getWidth(), raw.getHeight(),
                    raw.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = out.createGraphics();
            g.drawImage(raw, 0, 0, null);
            g.dispose();
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
