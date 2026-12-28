package View.game;

import Model.Board;
import Model.PlayerColor;
import Model.Square;
import View.ui.DamascusCard;
import View.ui.Kept;
import View.ui.OldLook;
import View.ui.Settings;
import View.ui.Theme;

import java.awt.geom.Ellipse2D;
import java.awt.geom.AffineTransform;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.Color;
import java.awt.BasicStroke;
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
    /** Size of the picture of a board. */
    private static final int WIDE = 3200;
    private static final int HIGH = 2000;
    /** Where the corners of the board are in the pictures, from 0 to 1: top left, top right, bottom right, bottom left. */
    static final double[] CORNERS = {0.131548, 0.349064, 0.598453, 0.349064, 0.697024, 0.916814, 0.032976, 0.916814};
    /** Pictures of a die that turns once round. */
    public static final int ROLL_FRAMES = 20;

    /** The widest a die is ever shown, in points of the window: on the "Who starts first?" cards. */
    static final int DIE_WIDE = 150;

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

    /**
     * The whole picture of a board. The special squares are the same on every table. The two painted tables
     * share one picture of the room for all sizes, and the part with the board is laid on it here.
     */
    static BufferedImage board(Settings.Board look, int size, String kind) {
        if (look == Settings.Board.COURTYARD || !kind.equals("normal")) {
            return read("board-" + size + "-" + kind + ".jpg");
        }
        BufferedImage room = read("room-" + look.key() + ".jpg");
        BufferedImage board = read(look.key() + "-" + size + ".jpg");
        BufferedImage whole = new BufferedImage(WIDE, HIGH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = whole.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(room, 0, 0, WIDE, HIGH, null);
        g.drawImage(board, 0, HIGH - board.getHeight(), null);
        g.dispose();
        return whole;
    }

    /** The big picture of the gate, as on Home. */
    public static BufferedImage gate() {
        return Kept.get("start/gate", () -> read("gate/gate.jpg"));
    }

    /** The man who plays this color, from head to foot. */
    public static BufferedImage man(PlayerColor color) {
        return small("gate/" + color.name().toLowerCase(Locale.ROOT));
    }

    /** The painting of a room, for the setup screen. */
    public static BufferedImage room(String file) {
        return read(file);
    }

    /** His face, for a small round picture. */
    public static BufferedImage face(PlayerColor color) {
        return Kept.get("face/" + color, () -> {
            BufferedImage man = man(color);
            int side = (int) (man.getHeight() * 0.215);
            double[] middle = {0.50, 0.48, 0.47, 0.46};
            int x = (int) (man.getWidth() * middle[switch (color) {
                case RED -> 0;
                case GREEN -> 1;
                case YELLOW -> 2;
                case BLUE -> 3;
            }] - side / 2.0);
            return man.getSubimage(Math.max(0, Math.min(man.getWidth() - side, x)), 0, side, side);
        });
    }

    /** The face in a ring of brass, on the color of the player. */
    public static void medallion(Graphics2D g0, PlayerColor color, double cx, double cy, double r) {
        if (OldLook.on()) {
            OldLook.face(g0, color, cx, cy, r);
            return;
        }
        double sharp = Math.max(1, g0.getTransform().getScaleX());
        int size = (int) Math.ceil(r); // kept for whole sizes; between two sizes the picture is stretched a little
        int box = size * 2 + 4;
        BufferedImage ready = Kept.get("medallion/" + color + "/" + size + "/" + sharp, () -> {
            BufferedImage img = new BufferedImage((int) Math.ceil(box * sharp), (int) Math.ceil(box * sharp), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = Theme.quality(img.createGraphics());
            g.scale(sharp, sharp);
            makeMedallion(g, color, box / 2.0, box / 2.0, size);
            g.dispose();
            return img;
        });
        double k = r / size * box / ready.getWidth();
        g0.drawImage(ready, new AffineTransform(k, 0, 0, k, cx - ready.getWidth() * k / 2, cy - ready.getHeight() * k / 2), null);
    }

    private static void makeMedallion(Graphics2D g0, PlayerColor color, double cx, double cy, double r) {
        Graphics2D g = (Graphics2D) g0.create();
        Ellipse2D ring = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        Color c = Theme.player(color);
        g.setPaint(new GradientPaint(0, (float) (cy - r), Theme.mix(c, Color.BLACK, 0.15f), 0, (float) (cy + r), Theme.mix(c, Color.BLACK, 0.7f)));
        g.fill(ring);
        Graphics2D gi = (Graphics2D) g.create();
        gi.clip(ring);
        gi.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        BufferedImage face = face(color);
        double k = r * 2.05 / face.getWidth();
        gi.drawImage(face, new AffineTransform(k, 0, 0, k, cx - face.getWidth() * k / 2, cy - r * 0.86), null);
        gi.dispose();
        g.setStroke(new BasicStroke((float) Math.max(1.4, r * 0.08)));
        g.setColor(DamascusCard.BRASS);
        g.draw(ring);
        g.dispose();
    }

    public static BufferedImage piece(PlayerColor color) {
        return small("piece-" + color.name().toLowerCase(Locale.ROOT));
    }

    /** A small picture. Pieces and dice are kept, because they are needed all the time; the big men only while they are used. */
    public static BufferedImage small(String name) {
        if (name.startsWith("gate/")) {
            return Kept.get("art/" + name, () -> read(name + ".png"));
        }
        return SMALL.computeIfAbsent(name, n -> {
            BufferedImage whole = read(n + ".png");
            return n.startsWith("piece-") ? marked(n, whole) : DamascusBoard.smaller(whole, (int) Math.ceil(DIE_WIDE * sharpest()));
        });
    }

    /** The piece with the sign of its color on the body. */
    private static BufferedImage marked(String name, BufferedImage piece) {
        BufferedImage out = new BufferedImage(piece.getWidth(), piece.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = out.createGraphics();
        g.drawImage(piece, 0, 0, null);
        double k = piece.getWidth() / 449.0;
        PieceMark.paint(g, PlayerColor.valueOf(name.substring("piece-".length()).toUpperCase(Locale.ROOT)), 225 * k, 280 * k, 36 * k);
        g.dispose();
        return out;
    }

    /** Pixels for one point on the sharpest screen of this computer, so a die is not kept bigger than it is seen. */
    private static double sharpest() {
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            return 2;
        }
        return java.util.Arrays.stream(java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
                .mapToDouble(d -> d.getDefaultConfiguration().getDefaultTransform().getScaleX()).max().orElse(2);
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

    static BufferedImage read(String file) {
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
