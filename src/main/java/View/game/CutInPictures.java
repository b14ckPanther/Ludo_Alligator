package View.game;

import Model.PlayerColor;
import View.ui.Rolled;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** The pictures of the anime scenes: the faces, the smashed piece, the words in manga letters and the speed lines. */
final class CutInPictures {
    static final int SMASH_WIDTH = 1920;
    static final int SMASH_HEIGHT = 620;
    /** How many pictures a breaking piece has. */
    static final int BREAK_PICTURES = 14;
    static final int WORD_SIZE = 420;
    /** The empty edge of a word on every side. */
    static final int WORD_EDGE = 60;

    /** The pictures of the scene that is on; between two scenes only the {@link #WAITING} ones are kept. */
    private static final Map<String, BufferedImage> PICTURES = new ConcurrentHashMap<>();
    /** Words and lines that wait for the next scene. */
    private static final Map<String, Rolled> WAITING = new ConcurrentHashMap<>();
    private static final Map<String, Part> SMASHES = new ConcurrentHashMap<>();
    /** Where each picture lies in the scene. Not kept in the picture: making it smaller would change it. */
    private static final Properties PLACES = places();

    private CutInPictures() { }

    /** The game was left: all pictures go. */
    static void clear() {
        PICTURES.clear();
        WAITING.clear();
        SMASHES.clear();
    }

    /** A scene is over: its big pictures go. The next scene opens its words again in no time. */
    static void rest() {
        PICTURES.clear();
        SMASHES.keySet().removeIf(key -> key.startsWith("break-"));
    }

    // ------------------------------------------------------------------ the smash

    /** Reads the pictures of the smash that don't break, and the lines. */
    static void readSmash(Collection<PlayerColor> colors) {
        smash("back");
        for (PlayerColor color : colors) {
            String name = color.name().toLowerCase(Locale.ROOT);
            smash("hit-" + name);
            smash("whole-" + name);
        }
        rays();
        streaks();
    }

    /** Reads the breaking piece of this player and lets the others go. */
    static void readBreak(PlayerColor color) {
        String name = "break-" + color.name().toLowerCase(Locale.ROOT) + "-";
        SMASHES.keySet().removeIf(key -> key.startsWith("break-") && !key.startsWith(name));
        for (int i = 0; i < BREAK_PICTURES; i++) {
            smash(name + i);
        }
    }

    /** A part of the smash scene, and where it lies in it. */
    record Part(BufferedImage image, int x, int y) {
        AffineTransform at() {
            return AffineTransform.getTranslateInstance(x, y);
        }
    }

    private static Properties places() {
        Properties places = new Properties();
        try (InputStream in = CutInPictures.class.getResourceAsStream("/damascus/smash/places.properties")) {
            if (in == null) {
                throw new IOException("places.properties is not in the jar");
            }
            places.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Missing places of the breaking pieces", e);
        }
        return places;
    }

    /** A picture of the smash scene. It is kept without its empty sides, to save memory. */
    static BufferedImage smashPicture(String name) {
        return smash(name).image;
    }

    /** Where a picture lies in the smash scene. */
    static Rectangle smashPlace(String name) {
        Part p = smash(name);
        return new Rectangle(p.x, p.y, p.image.getWidth(), p.image.getHeight());
    }

    static Part smash(String name) {
        return SMASHES.computeIfAbsent(name, n -> {
            BufferedImage raw = read("/damascus/smash/" + n + (n.equals("back") ? ".jpg" : ".png"));
            if (n.equals("back")) {
                return new Part(copy(raw, 0, 0, raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_RGB), 0, 0);
            }
            String[] place = PLACES.getProperty(n).split(",");
            int x = Integer.parseInt(place[0]);
            int y = Integer.parseInt(place[1]);
            return new Part(copy(raw, 0, 1, raw.getWidth(), raw.getHeight() - 1, BufferedImage.TYPE_INT_ARGB_PRE), x, y);
        });
    }

    private static BufferedImage read(String file) {
        URL url = CutInPictures.class.getResource(file);
        try {
            return ImageIO.read(url);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture " + file, e);
        }
    }

    private static BufferedImage copy(BufferedImage raw, int x, int y, int w, int h, int type) {
        BufferedImage out = new BufferedImage(w, h, type);
        Graphics2D g = out.createGraphics();
        g.drawImage(raw, -x, -y, null);
        g.dispose();
        return out;
    }

    // ------------------------------------------------------------------ faces, words and lines

    /** The face of a player: "attack" or "shock". */
    static BufferedImage face(PlayerColor color, String mood) {
        String file = "/damascus/faces/" + color.name().toLowerCase(Locale.ROOT) + "-" + mood + ".jpg";
        return PICTURES.computeIfAbsent(file, f -> {
            BufferedImage raw = read(f);
            return copy(raw, 0, 0, raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_RGB);
        });
    }

    /** Words in manga letters, in the language of the player: white, with a thick black edge, leaning into the action. */
    static BufferedImage word(String english) {
        String text = Words.plain(english);
        return drawn("word " + text, () -> write(text));
    }

    /** Makes the picture of these words for a later scene. */
    static void keepWord(String english) {
        String text = Words.plain(english);
        WAITING.computeIfAbsent("word " + text, key -> new Rolled(write(text)));
    }

    /** A drawn picture of the scenes. It is drawn once in a game and waits in little memory for the next scene. */
    private static BufferedImage drawn(String name, Supplier<BufferedImage> maker) {
        return PICTURES.computeIfAbsent(name, key -> {
            Rolled waiting = WAITING.get(key);
            if (waiting != null) {
                return waiting.open();
            }
            BufferedImage made = maker.get();
            WAITING.put(key, new Rolled(made));
            return made;
        });
    }

    private static BufferedImage write(String text) {
        Font font = Theme.manga(WORD_SIZE).deriveFont(AffineTransform.getShearInstance(-0.16, 0));
        TextLayout layout = new TextLayout(text, font, new FontRenderContext(null, true, true));
        Shape letters = layout.getOutline(null);
        var box = letters.getBounds2D();
        BufferedImage out = new BufferedImage((int) box.getWidth() + 2 * WORD_EDGE, (int) box.getHeight() + 2 * WORD_EDGE,
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(out.createGraphics());
        g.translate(WORD_EDGE - box.getX(), WORD_EDGE - box.getY());
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(WORD_SIZE * 0.13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(letters);
        g.setColor(Color.WHITE);
        g.fill(letters);
        g.dispose();
        return out;
    }

    /** Speed lines that point at the middle. */
    static BufferedImage rays() {
        return drawn("rays", CutInPictures::drawRays);
    }

    private static BufferedImage drawRays() {
        BufferedImage out = new BufferedImage(1600, 1000, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(out.createGraphics());
        g.setColor(Color.WHITE);
        Random r = new Random(5);
        int count = 96;
        for (int i = 0; i < count; i++) {
            double a = (i + r.nextDouble()) / count * Math.PI * 2;
            double from = 1 + r.nextDouble() * 0.55;
            double thin = 0.002 + r.nextDouble() * 0.008;
            g.fill(shape(800 + Math.cos(a) * 620 * from, 500 + Math.sin(a) * 390 * from,
                    800 + Math.cos(a - thin) * 1700, 500 + Math.sin(a - thin) * 1700,
                    800 + Math.cos(a + thin) * 1700, 500 + Math.sin(a + thin) * 1700));
        }
        g.dispose();
        return out;
    }

    /** Long thin lines on a clear picture. It goes on at its right side as it starts at its left. */
    static BufferedImage streaks() {
        return drawn("streaks", CutInPictures::drawStreaks);
    }

    private static BufferedImage drawStreaks() {
        BufferedImage out = new BufferedImage(1600, 460, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(out.createGraphics());
        Random r = new Random(11);
        for (int i = 0; i < 70; i++) {
            double y = r.nextDouble() * 460;
            double x = r.nextDouble() * 1600;
            double length = 250 + r.nextDouble() * 900;
            double thick = 0.6 + r.nextDouble() * 2.6;
            g.setColor(Theme.alpha(Color.WHITE, 0.10f + 0.5f * r.nextFloat() * r.nextFloat()));
            for (int side = -1; side <= 0; side++) {
                g.fill(shape(x + side * 1600, y, x + side * 1600 + length, y - thick, x + side * 1600 + length, y + thick));
            }
        }
        g.dispose();
        return out;
    }

    static Shape shape(double... points) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        return path;
    }
}
