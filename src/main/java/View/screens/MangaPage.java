package View.screens;

import Model.GameStory;
import Model.PlayerColor;
import Model.QuestionLevel;
import View.ui.Settings;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Draws the best moments of a finished game as one manga page: black ink on paper, with color only where
 * something happens. In Hebrew and Arabic the page is read from the right, so the whole layout is turned.
 *
 * <p>It is slow (big pictures), so it is called from a side thread.
 */
final class MangaPage {
    static final int W = 1600;
    static final int H = 2262;
    private static final Color PAPER = new Color(0xF5F1E8);
    private static final Color INK = new Color(0x0B0A09);
    private static final Color LETTERS = new Color(0xFFF4DF);
    private static final Color BRASS = new Color(0xE3B765);

    private final GameStory story;
    private final List<ResultsScreen.Place> places;
    private final long seconds;
    private final boolean team;
    private final LocalDate day;
    private final boolean fromRight = Words.rightToLeft();
    private Graphics2D g;

    /**
     * @param places players in finishing order
     * @param team   true if the first two won together
     */
    MangaPage(GameStory story, List<ResultsScreen.Place> places, long seconds, boolean team, LocalDate day) {
        this.story = story;
        this.places = List.copyOf(places);
        this.seconds = seconds;
        this.team = team;
        this.day = day;
    }

    /**
     * The page, {@code scale} times 1600 x 2262. One at a time: the page for the screen and the one for the file
     * can be asked for by two threads at the same moment.
     */
    synchronized BufferedImage draw(double scale) {
        BufferedImage page = new BufferedImage((int) Math.round(W * scale), (int) Math.round(H * scale),
                BufferedImage.TYPE_INT_RGB);
        g = page.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(scale, scale);
        g.setColor(PAPER);
        g.fillRect(0, 0, W, H);
        title();
        begin();
        capture();
        answer();
        winner();
        g.setColor(INK);
        String game = "LUDO ALLIGATOR";
        line(game, Theme.pageName(24), (W - width(game, Theme.pageName(24))) / 2, 2243, false);
        g.dispose();
        return page;
    }

    // ---------------------------------------------------------------- the panels

    private void title() {
        g.setColor(INK);
        String title = Words.say("The game of " + day.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
        Font font = Theme.page(58);
        line(title, font, 44, 90, false);
        double room = W - 88 - width(title, font) - 60;
        float size = 29;
        while (size > 14 && namesWidth(size) > room) {
            size--;
        }
        double x = W - 44 - namesWidth(size);
        for (ResultsScreen.Place place : places) {
            g.setColor(ink(place.color()));
            String name = Words.name(place.name());
            line(name, Theme.pageName(size), x, 80, false);
            x += width(name, Theme.pageName(size)) + size;
        }
    }

    private double namesWidth(float size) {
        double sum = -size;
        for (ResultsScreen.Place place : places) {
            sum += width(Words.name(place.name()), Theme.pageName(size)) + size;
        }
        return sum;
    }

    private void begin() {
        panel("room-" + Settings.board().key(), 0.55, 40, 128, 1560, 128, 1560, 650, 40, 740);
        sprite("die-6.png", 1130, 395, 360, -9, false);
        caption(158, null, null, story.firstSix()
                .map(six -> "Minute " + six.minute() + ". " + Words.name(six.name()) + " rolls a six.")
                .orElse("The game begins."), false);
    }

    private void capture() {
        GameStory.Capture best = story.capture().orElse(null);
        ResultsScreen.Place first = places.get(0);
        ResultsScreen.Place last = places.get(places.size() - 1);
        PlayerColor by = best == null ? first.color() : best.byColor();
        PlayerColor of = best == null ? last.color() : best.ofColor();
        panel(by.name().toLowerCase(Locale.ROOT) + "-attack", 0.75, 40, 762, 905, 711, 835, 1210, 40, 1210);
        panel("back", 0, 928, 710, 1560, 672, 1560, 1210, 858, 1210);
        panel(of.name().toLowerCase(Locale.ROOT) + "-shock", 0.75, 40, 1232, 730, 1232, 800, 1700, 40, 1700);
        if (best == null) {
            sprite("smash/whole-" + by.name().toLowerCase(Locale.ROOT) + ".png", 1140, 730, 170, 0, false);
            caption(1096, first.name(), by, "Nobody in the way.", false);
            caption(1586, last.name(), of, "Not today.", false);
            return;
        }
        sprite("smash/hit-" + by.name().toLowerCase(Locale.ROOT) + ".png", 915, 700, 269, 0, fromRight);
        sprite("smash/break-" + of.name().toLowerCase(Locale.ROOT) + "-10.png", 1135, 726, 417, 0, false);
        crack();
        caption(1096, best.by(), by, "Too close.", false);
        caption(1586, best.of(), of, best.stepsLeft() + " steps from home.", false);
    }

    /** The sound of the piece that breaks, turned a little and over the frames. */
    private void crack() {
        String word = Words.say("CRACK");
        Font font = Theme.manga(176);
        Graphics2D before = g;
        g = (Graphics2D) before.create();
        double middle = fromRight ? W - 1090 : 1090;
        g.rotate(Math.toRadians(fromRight ? 7 : -7), middle, 1118);
        bigLetters(word, font, middle - width(word, font) / 2, 1170, LETTERS);
        g.dispose();
        g = before;
    }

    private void answer() {
        GameStory.Answer best = story.answer().orElse(null);
        ResultsScreen.Place second = places.get(1);
        PlayerColor color = best == null ? second.color() : best.color();
        panel(color.name().toLowerCase(Locale.ROOT) + "-attack", 0.75, 753, 1232, 1560, 1232, 1560, 1700, 823, 1700);
        caption(1586, best == null ? second.name() : best.name(), color,
                best == null ? "Next time." : question(best.level()), true);
    }

    private static String question(QuestionLevel level) {
        return level.displayName() + " question. Right answer.";
    }

    private void winner() {
        PlayerColor color = places.get(0).color();
        Shape frame = frame(40, 1722, 1560, 1722, 1560, 2205, 40, 2205);
        Shape before = g.getClip();
        g.setColor(new Color(0x060606));
        g.fill(frame);
        g.clip(frame);
        BufferedImage face = read("manga/" + color.name().toLowerCase(Locale.ROOT) + "-attack.jpg");
        double high = 1130.0 * face.getHeight() / face.getWidth();
        double k = 1130.0 / face.getWidth();
        g.drawImage(face, new AffineTransform(k, 0, 0, k, fromRight ? 40 - 215 : 1560 + 60 - 1130,
                1722 + (483 - high) * 0.38), null);
        // the side with the letters goes into the dark
        Color dark = new Color(0x060606);
        float from = fromRight ? 1560 : 40;
        float way = fromRight ? -1520 : 1520;
        g.setPaint(new LinearGradientPaint(from, 0, from + way, 0, fromRight ? new float[] {0.40f, 0.54f, 0.72f} : new float[] {0.27f, 0.44f, 0.66f},
                new Color[] {dark, Theme.alpha(dark, 0.62f), Theme.alpha(dark, 0)}));
        g.fill(frame);
        g.setClip(before);
        outline(frame);

        String name = Words.name(places.get(0).name());
        if (team) {
            name += " + " + Words.name(places.get(1).name());
        }
        String wins = Words.say(name.toUpperCase(Locale.ROOT) + (team ? " WIN" : " WINS"));
        float size = 186;
        while (size > 60 && width(wins, Theme.manga(size)) > 900) {
            size -= 4;
        }
        Font font = Theme.manga(size);
        bigLetters(wins, font, fromSide(86, width(wins, font)), 1965, Color.WHITE);
        numbers(color);
    }

    /** Minutes always; the rest only if the page knows the whole game, and answers only if there were questions. */
    private void numbers(PlayerColor color) {
        double at = 86;
        long minutes = Math.max(1, Math.round(seconds / 60.0));
        at = number(at, String.valueOf(minutes), minutes == 1 ? "minute" : "minutes", color);
        if (story.isWhole()) {
            at = number(at, String.valueOf(story.captures()), story.captures() == 1 ? "capture" : "captures", color);
            if (story.asked() > 0) {
                number(at, story.right() + " / " + story.asked(), "right answers", color);
            }
        }
    }

    private double number(double at, String value, String english, PlayerColor color) {
        String under = Words.say(english);
        double wide = Math.max(width(value, Theme.page(54)), width(under, Theme.pageName(26)));
        g.setColor(Theme.playerLight(color));
        line(value, Theme.page(54), fromSide(at, width(value, Theme.page(54))), 2068, true);
        g.setColor(new Color(0xE8DAC0));
        line(under, Theme.pageName(26), fromSide(at, width(under, Theme.pageName(26))), 2108, true);
        return at + wide + 54;
    }

    // ---------------------------------------------------------------- drawing

    /** A text this far from the side where reading starts: its left edge. */
    private double fromSide(double away, double wide) {
        return fromRight ? W - away - wide : away;
    }

    /** The corners are written for a page read from the left. */
    private Shape frame(double... corners) {
        Path2D path = new Path2D.Double();
        for (int i = 0; i < corners.length; i += 2) {
            double x = fromRight ? W - corners[i] : corners[i];
            if (i == 0) {
                path.moveTo(x, corners[1]);
            } else {
                path.lineTo(x, corners[i + 1]);
            }
        }
        path.closePath();
        return path;
    }

    private void outline(Shape frame) {
        g.setColor(INK);
        g.setStroke(new BasicStroke(7, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.draw(frame);
    }

    /** A picture that fills its frame; {@code shade} is how dark it gets at the bottom, under the text. */
    private void panel(String picture, double shade, double... corners) {
        Shape frame = frame(corners);
        Rectangle2D box = frame.getBounds2D();
        BufferedImage art = read("manga/" + picture + ".jpg");
        double k = Math.max(box.getWidth() / art.getWidth(), box.getHeight() / art.getHeight());
        Shape before = g.getClip();
        g.clip(frame);
        g.drawImage(art, new AffineTransform(k, 0, 0, k, box.getCenterX() - art.getWidth() * k / 2,
                box.getCenterY() - art.getHeight() * k / 2), null);
        if (shade > 0) {
            Color dark = new Color(0x050505);
            g.setPaint(new GradientPaint(0, (float) box.getMaxY(), Theme.alpha(dark, (float) shade),
                    0, (float) (box.getMaxY() - box.getHeight() * 0.55), Theme.alpha(dark, 0)));
            g.fill(box);
        }
        g.setClip(before);
        outline(frame);
    }

    /** A colored picture that stands out of the frames, with a soft shadow. */
    private void sprite(String file, double x, double y, double wide, double degrees, boolean mirrored) {
        BufferedImage picture = read(file);
        double k = wide / picture.getWidth();
        AffineTransform at = AffineTransform.getTranslateInstance(fromRight ? W - x - wide : x, y);
        at.rotate(Math.toRadians(degrees), wide / 2, picture.getHeight() * k / 2);
        if (mirrored) {
            at.translate(wide, 0);
            at.scale(-1, 1);
        }
        at.scale(k, k);
        AffineTransform low = AffineTransform.getTranslateInstance(0, 8);
        low.concatenate(at);
        g.drawImage(shadow(picture), low, null);
        g.drawImage(picture, at, null);
    }

    /** The picture as a dark cloud: made very small and big again, which is a cheap blur. */
    private static BufferedImage shadow(BufferedImage picture) {
        int w = Math.max(1, picture.getWidth() / 14);
        int h = Math.max(1, picture.getHeight() / 14);
        BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture.getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING), 0, 0, null);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(new Color(0, 0, 0, 185));
        g.fillRect(0, 0, w, h);
        g.dispose();
        BufferedImage big = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(small, 0, 0, big.getWidth(), big.getHeight(), null);
        g.dispose();
        return big;
    }

    /** A black box with the name of the player over the text; {@code atEnd} puts it at the other side of the page. */
    private void caption(double top, String player, PlayerColor color, String english, boolean atEnd) {
        String text = Words.say(english);
        String name = player == null ? null : Words.name(player);
        Font big = Theme.page(35);
        float size = 25;
        while (name != null && size > 14 && width(name, Theme.pageName(size)) > 560) {
            size--;
        }
        Font small = Theme.pageName(size);
        double wide = Math.max(width(text, big), name == null ? 0 : width(name, small)) + 48;
        double high = name == null ? 66 : 96;
        boolean right = fromRight != atEnd;
        double x = right ? W - 70 - wide : 70;
        g.setColor(INK);
        g.fill(new Rectangle2D.Double(x, top, wide, high));
        g.setColor(color == null ? BRASS : Theme.player(color));
        g.fill(new Rectangle2D.Double(fromRight ? x + wide - 4 : x, top, 4, high));
        if (name != null) {
            line(name, small, fromRight ? x + wide - 26 - width(name, small) : x + 26, top + 34, false);
        }
        g.setColor(LETTERS);
        line(text, big, fromRight ? x + wide - 26 - width(text, big) : x + 26, top + high - 21, false);
    }

    private double width(String text, Font font) {
        return Words.fontFor(font, text).getStringBounds(text, g.getFontRenderContext()).getWidth();
    }

    private void line(String text, Font font, double x, double y, boolean shadow) {
        g.setFont(Words.fontFor(font, text));
        if (shadow) {
            Color color = g.getColor();
            g.setColor(new Color(0, 0, 0, 170));
            g.drawString(text, (float) x, (float) y + 3);
            g.setColor(color);
        }
        g.drawString(text, (float) x, (float) y);
    }

    /** Big letters with a black line round them, readable on every picture. */
    private void bigLetters(String text, Font font, double x, double y, Color color) {
        Font has = Words.fontFor(font, text);
        // a layout keeps Arabic letters joined and Hebrew in its order
        Shape letters = new TextLayout(text, has, g.getFontRenderContext())
                .getOutline(AffineTransform.getTranslateInstance(x, y));
        g.setColor(new Color(0, 0, 0, 70));
        for (int wide = 34; wide >= 14; wide -= 10) {
            g.setStroke(new BasicStroke(wide, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(letters);
        }
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(9, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(letters);
        g.setColor(color);
        g.fill(letters);
    }

    /** The colors of the players, dark enough for letters on paper. */
    private static Color ink(PlayerColor color) {
        return switch (color) {
            case RED -> new Color(0xC22F25);
            case GREEN -> new Color(0x1B8A50);
            case YELLOW -> new Color(0xB47A00);
            case BLUE -> new Color(0x2E5FD0);
        };
    }

    /** Read every time and not kept: the page is made once at the end of a game. */
    private static BufferedImage read(String file) {
        try (InputStream in = MangaPage.class.getResourceAsStream("/damascus/" + file)) {
            if (in == null) {
                throw new IOException("Missing picture " + file);
            }
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
