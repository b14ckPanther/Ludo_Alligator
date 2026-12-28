package View;

import Model.HiddenGame;
import Model.SavedGame;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.Optional;
import java.util.stream.Collectors;

/** The picture that is a saved game: the board as it stands, in a frame, and the whole game inside its colors. */
public final class GamePicture {
    private static final int WIDE = 1600;
    private static final int EDGE = 40;
    private static final int WORDS_HIGH = 340;
    /** A bigger file is no picture of ours, and could fill the memory. */
    private static final long MOST_PIXELS = 40_000_000;

    private GamePicture() { }

    /** @param board the board as it is on the screen now */
    public static BufferedImage draw(BufferedImage board, SavedGame game) {
        int wide = WIDE - 2 * EDGE;
        int high = (int) Math.round(board.getHeight() * (double) wide / board.getWidth());
        BufferedImage out = new BufferedImage(WIDE, EDGE + high + WORDS_HIGH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = Theme.quality(out.createGraphics());
        g.setColor(new Color(0x180E0A));
        g.fillRect(0, 0, WIDE, out.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(board, EDGE, EDGE, wide, high, null);
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(4));
        g.drawRect(20, 20, WIDE - 41, out.getHeight() - 41);
        SavedGame.Seat now = game.seats().get(game.current());
        int y = EDGE + high;
        line(g, now.name() + "'s turn", Theme.page(76), Theme.player(now.color()), y + 98);
        line(g, game.seats().stream().map(SavedGame.Seat::name).collect(Collectors.joining(", ")),
                Theme.drawn(600, 38), Theme.CHALK, y + 172);
        line(g, "This picture is a saved game. Drop it on Ludo and keep playing.", Theme.drawn(500, 34),
                Theme.CHALK_DIM, y + 250);
        g.dispose();
        int[] pixels = pixels(out);
        HiddenGame.hide(game, pixels);
        out.setRGB(0, 0, WIDE, out.getHeight(), pixels, 0, WIDE);
        return out;
    }

    private static void line(Graphics2D g, String english, Font font, Color color, int y) {
        int most = WIDE - 120;
        Font fits = font;
        while (Words.width(g.getFontMetrics(fits), english) > most && fits.getSize2D() > 14) {
            fits = fits.deriveFont(fits.getSize2D() - 1);
        }
        g.setFont(fits);
        g.setColor(color);
        double wide = Words.width(g.getFontMetrics(fits), english);
        Words.draw(g, english, Words.rightToLeft() ? WIDE - 60 - wide : 60, y);
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    /** The game inside this picture, or empty if it has none. */
    public static Optional<SavedGame> gameIn(BufferedImage picture) {
        return HiddenGame.find(pixels(picture));
    }

    /** The picture in this file, or null if it is no picture or a much too big one. */
    public static BufferedImage read(File file) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            Iterator<ImageReader> readers = in == null ? java.util.Collections.emptyIterator() : ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                return (long) reader.getWidth(0) * reader.getHeight(0) > MOST_PIXELS ? null : reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }
}
