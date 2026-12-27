package View.ui;

import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.ComponentOrientation;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The texts of the game in the language of the player. The code and the
 * saved files stay in English; a text is translated only when it is shown.
 * The translations are in {@code words/words.txt}.
 */
public final class Words {
    /** Stands in front of a translated text: it makes the whole line run from right to left. */
    static final char MARK = '\u200F';
    private static final String FILE = "/words/words.txt";
    private static final Pattern IN_A_LIST = Pattern.compile("(?<=^|, )Player \\d(?=$|, | \\d)");
    private static final Pattern HOLE = Pattern.compile("\\{([nkwt])}");
    private static final Pattern GIVEN_NAME = Pattern.compile("Player \\d");
    private static final int KEPT = 4000;
    /** What stands between two texts that are shown as one. */
    private static final List<String> BETWEEN = List.of(". ", "   \u00B7   ", ": ", ", ");

    private static final Map<String, String> SAID = new ConcurrentHashMap<>();
    private static volatile Book book;
    /** Gets every text that has no translation; only the tests listen. */
    private static volatile Consumer<String> onMissing = text -> { };

    private Words() { }

    /** One line of the file. */
    record Entry(String english, String hebrew, String arabic) {
        String in(Settings.Language language) {
            return language == Settings.Language.HEBREW ? hebrew : arabic;
        }
    }

    /** A text with holes in it, such as "{t} starts!". */
    private record Shape(Pattern pattern, String kinds, Entry entry) { }

    private record Book(Map<String, Entry> whole, List<Shape> shapes) { }

    /** True when the language is written from right to left. */
    public static boolean rightToLeft() {
        return Settings.language() != Settings.Language.ENGLISH;
    }

    /** The text in the language of the player. An English text comes back as it is. */
    public static String say(String english) {
        if (english == null || !rightToLeft() || !hasLetters(english) || english.charAt(0) == MARK) {
            return english;
        }
        String said = SAID.get(english);
        if (said == null) {
            if (SAID.size() > KEPT) {
                SAID.clear();
            }
            said = translate(english, Settings.language());
            SAID.put(english, said);
        }
        return said;
    }

    /** A name stays as it was typed. Only the names the game gives itself, such as "Player 2", are translated. */
    public static String name(String typed) {
        if (!rightToLeft() || !GIVEN_NAME.matcher(typed).matches()) {
            return typed;
        }
        return say(typed).substring(1);
    }

    /** The same as {@link #say} with nothing in front of the text, for letters that are drawn as shapes. */
    public static String plain(String english) {
        String said = say(english);
        return !said.isEmpty() && said.charAt(0) == MARK ? said.substring(1) : said;
    }

    /** True when the first letter of the text belongs to a language from right to left. */
    static boolean startsRight(String text) {
        for (int i = 0; i < text.length(); i++) {
            byte kind = Character.getDirectionality(text.charAt(i));
            if (kind == Character.DIRECTIONALITY_LEFT_TO_RIGHT) {
                return false;
            }
            if (kind == Character.DIRECTIONALITY_RIGHT_TO_LEFT || kind == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) {
                return true;
            }
        }
        return rightToLeft();
    }

    private static boolean hasLetters(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') {
                return true;
            }
        }
        return false;
    }

    private static String translate(String english, Settings.Language language) {
        String said = find(english, language);
        if (said == null) {
            said = inParts(english, language);
        }
        return said;
    }

    /** The translation of the whole text, or null if the file has none. */
    private static String find(String english, Settings.Language language) {
        Entry entry = book().whole().get(english);
        if (entry != null) {
            return marked(entry.in(language));
        }
        for (Shape shape : book().shapes()) {
            Matcher m = shape.pattern().matcher(english);
            if (m.matches()) {
                return marked(fill(shape, m, language));
            }
        }
        return null;
    }

    /** A text made of more than one, such as "Easy, 12:30": each one by itself. */
    private static String inParts(String english, Settings.Language language) {
        if (english.endsWith(".")) {
            String said = find(english.substring(0, english.length() - 1), language);
            if (said != null) {
                return said + ".";
            }
        }
        for (String between : BETWEEN) {
            int at = english.indexOf(between);
            if (at > 0 && at + between.length() < english.length()) {
                return say(english.substring(0, between.equals(". ") ? at + 1 : at)) + (between.equals(". ") ? " " : between) + say(english.substring(at + between.length()));
            }
        }
        onMissing.accept(english);
        return english;
    }

    private static String marked(String text) {
        return text.startsWith("<html>") ? text : MARK + text;
    }

    private static String fill(Shape shape, Matcher found, Settings.Language language) {
        StringBuilder out = new StringBuilder();
        Matcher hole = HOLE.matcher(shape.entry().in(language));
        int i = 0;
        while (hole.find()) {
            String part = found.group(i + 1);
            if (shape.kinds().charAt(i) == 'w') {
                part = say(part);
                part = part.isEmpty() || part.charAt(0) != MARK ? part : part.substring(1);
            }
            hole.appendReplacement(out, Matcher.quoteReplacement(shape.kinds().charAt(i) == 't' ? names(part) : part));
            i++;
        }
        hole.appendTail(out);
        return out.toString();
    }

    /** One name or a list of them, such as "Aya, Player 3" or "Aya 2, Player 3 0". */
    private static String names(String part) {
        String whole = name(part);
        if (!whole.equals(part) || !rightToLeft() || !part.contains(", ")) {
            return whole;
        }
        // the marks keep every name next to its own number when English and Arabic names meet
        return IN_A_LIST.matcher(part).replaceAll(m -> Matcher.quoteReplacement(name(m.group())))
                .replace(", ", MARK + ", " + MARK);
    }

    // ---------------------------------------------------------------- the file

    private static Book book() {
        Book now = book;
        if (now == null) {
            now = open(entries());
            book = now;
        }
        return now;
    }

    static List<Entry> entries() {
        List<Entry> all = new ArrayList<>();
        try (InputStream in = Words.class.getResourceAsStream(FILE)) {
            if (in == null) {
                return all; // the game still works, in English
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] parts = line.startsWith("#") ? new String[0] : line.split(" \\| ", -1);
                if (parts.length == 3) {
                    all.add(new Entry(parts[0], parts[1], parts[2]));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return all;
    }

    private static Book open(List<Entry> entries) {
        Map<String, Entry> whole = new HashMap<>();
        List<Shape> shapes = new ArrayList<>();
        for (Entry entry : entries) {
            if (HOLE.matcher(entry.english()).find()) {
                shapes.add(shape(entry));
            } else {
                whole.put(entry.english(), entry);
            }
        }
        // the text that says the most itself is tried first, and 3 to 10 before any number
        shapes.sort(Comparator.comparingInt((Shape s) -> -HOLE.matcher(s.entry().english()).replaceAll("").length())
                .thenComparing(s -> !s.kinds().contains("k")));
        return new Book(whole, shapes);
    }

    private static Shape shape(Entry entry) {
        StringBuilder pattern = new StringBuilder();
        String kinds = kinds(entry.english());
        Matcher hole = HOLE.matcher(entry.english());
        int from = 0;
        while (hole.find()) {
            pattern.append(Pattern.quote(entry.english().substring(from, hole.start())));
            pattern.append(switch (hole.group(1)) {
                case "n" -> "(\\d+)";
                case "k" -> "(10|[3-9])";
                default -> "(.+?)";
            });
            from = hole.end();
        }
        pattern.append(Pattern.quote(entry.english().substring(from)));
        return new Shape(Pattern.compile(pattern.toString()), kinds, entry);
    }

    /** The kinds of the holes, in their order. */
    static String kinds(String text) {
        StringBuilder kinds = new StringBuilder();
        Matcher hole = HOLE.matcher(text);
        while (hole.find()) {
            kinds.append(hole.group(1));
        }
        return kinds.toString();
    }

    static void listenForMissing(Consumer<String> listener) {
        SAID.clear();
        onMissing = listener;
    }

    /** Called when the language changes. */
    static void forget() {
        SAID.clear();
    }

    // ---------------------------------------------------------------- drawing

    /**
     * Turns the drawing round for a language from right to left: what is
     * drawn at the left edge comes out at the right edge. Text and icons
     * drawn after this are still the right way round.
     */
    public static void turn(Graphics2D g, double width) {
        if (rightToLeft()) {
            g.translate(width, 0);
            g.scale(-1, 1);
        }
    }

    /** Where a click at x is in a drawing that was turned round. */
    public static int turned(int x, int width) {
        return rightToLeft() ? width - x : x;
    }

    static boolean isTurned(Graphics2D g) {
        return rightToLeft() && g.getTransform().getDeterminant() < 0;
    }

    /** How wide the text is in the language of the player. */
    public static int width(FontMetrics metrics, String text) {
        String said = say(text);
        Font font = fontFor(metrics.getFont(), said);
        return font == metrics.getFont() ? metrics.stringWidth(said)
                : (int) Math.ceil(font.getStringBounds(said, metrics.getFontRenderContext()).getWidth());
    }

    /** Draws a text of the game in the language of the player. */
    public static void draw(Graphics2D g, String text, double x, double y) {
        drawAsIs(g, say(text), x, y);
    }

    /** Draws a text that is never translated, such as a name or a question. */
    public static void drawAsIs(Graphics2D g, String asTyped, double x, double y) {
        String text = name(asTyped);
        Font before = g.getFont();
        Font font = fontFor(before, text);
        if (font != before) {
            g.setFont(font);
        }
        if (isTurned(g)) {
            Graphics2D back = (Graphics2D) g.create();
            back.translate(x + advance(font, text, g.getFontRenderContext()), 0);
            back.scale(-1, 1);
            back.drawString(text, 0f, (float) y);
            back.dispose();
        } else {
            g.drawString(text, (float) x, (float) y);
        }
        if (font != before) {
            g.setFont(before);
        }
    }

    private static double advance(Font font, String text, FontRenderContext context) {
        return text.isEmpty() ? 0 : font.getStringBounds(text, context).getWidth();
    }

    /** The same font, or one that has the letters when somebody typed a Hebrew or Arabic name. */
    public static Font fontFor(Font font, String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x590 && c < 0x780) {
                return font.canDisplayUpTo(text) < 0 ? font : Theme.everyLetter(font);
            }
        }
        return font;
    }

    /** Lets a field for typing follow what is typed in it: a font that has the letters, and the side it starts from. */
    static void follow(JTextComponent field) {
        if (rightToLeft()) {
            field.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        }
        Font[] own = new Font[1];
        Runnable look = () -> SwingUtilities.invokeLater(() -> {
            String text = field.getText();
            own[0] = own[0] == null ? field.getFont() : own[0];
            Font font = fontFor(own[0], text);
            if (!font.equals(field.getFont())) {
                field.setFont(font);
            }
            if (rightToLeft()) {
                field.setComponentOrientation(startsRight(text) ? ComponentOrientation.RIGHT_TO_LEFT
                        : ComponentOrientation.LEFT_TO_RIGHT);
            }
        });
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { look.run(); }
            @Override public void removeUpdate(DocumentEvent e) { look.run(); }
            @Override public void changedUpdate(DocumentEvent e) { }
        });
    }
}
