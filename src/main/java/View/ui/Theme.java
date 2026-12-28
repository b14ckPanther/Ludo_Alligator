package View.ui;

import Model.PlayerColor;
import Model.QuestionLevel;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Colors, fonts and a few drawing helpers used by all the screens.
 * Keeping them here means every screen looks the same, and a color is
 * changed in one place only.
 *
 * <p>Look: a night in old Damascus. Dark wood, brass lines, warm light text, and the
 * four player colors as the only strong colors on screen.
 */
public final class Theme {
    private Theme() { }

    // background and text
    public static final Color INK = live(new Color(0x120A06), new Color(0x120A06), new Color(0x06171B));
    public static final Color INK_2 = live(new Color(0x1E120B), new Color(0x1E120B), new Color(0x0B2228));
    public static final Color INK_3 = live(new Color(0x342013), new Color(0x342013), new Color(0x123139));
    public static final Color LINE = live(new Color(255, 205, 130, 40), new Color(255, 225, 170, 150), new Color(255, 255, 255, 26));
    public static final Color LINE_STRONG = live(new Color(255, 205, 130, 84), new Color(255, 232, 190, 235), new Color(255, 255, 255, 52));
    public static final Color CHALK = live(new Color(0xF7ECD8), Color.WHITE, new Color(0xF4EFE6));
    public static final Color CHALK_DIM = live(new Color(0xD0B994), new Color(0xFBEFD6), new Color(0xA8BDBA));
    public static final Color CHALK_FAINT = live(new Color(0xA0885F), new Color(0xEBD9B4), new Color(0x6E8A88));
    public static final Color DANGER = live(new Color(0xFF6B6B), new Color(0xFF9A94));
    public static final Color SUCCESS = new Color(0x4ADE80);
    public static final Color GOLD = live(new Color(0xF0B84C), new Color(0xFFD678), new Color(0xFFC94A));

    // board
    public static final Color SLAB = new Color(0xEDE6D8);
    public static final Color SLAB_EDGE = new Color(0xC9BFAA);
    public static final Color TILE = new Color(0xFFFCF6);
    public static final Color TILE_LINE = new Color(0xDCD3C2);
    public static final Color TILE_INK = new Color(0x2B3A3D);

    // difficulty colors (green / yellow / red, like the question levels in the brief)
    public static final Color LEVEL_EASY = new Color(0x22B573);
    public static final Color LEVEL_MEDIUM = new Color(0xF2B21B);
    public static final Color LEVEL_HARD = new Color(0xE5484D);

    /** A color that turns into a brighter one while the high contrast option is on. */
    private static Color live(Color normal, Color strong) {
        return live(normal, strong, normal);
    }

    /** The same, with the color it had in the {@link OldLook}. */
    static Color live(Color normal, Color strong, Color old) {
        return new Contrast(normal, strong, old);
    }

    /** Every part of the game keeps its colors as constants, so the color itself follows the option. */
    private static final class Contrast extends Color {
        private static final long serialVersionUID = 1L;
        private final int strong;
        private final int old;

        Contrast(Color normal, Color strong, Color old) {
            super(normal.getRGB(), true);
            this.strong = strong.getRGB();
            this.old = old.getRGB();
        }

        @Override
        public int getRGB() {
            return OldLook.on() ? old : Settings.on(Settings.Flag.HIGH_CONTRAST) ? strong : super.getRGB();
        }

        @Override
        public boolean equals(Object other) {
            return super.equals(other);
        }

        @Override
        public int hashCode() {
            return super.hashCode();
        }
    }

    /** Color of a question level: green easy, yellow medium, red hard (P-QUE-1). */
    public static Color level(QuestionLevel level) {
        return switch (level) {
            case EASY -> LEVEL_EASY;
            case MEDIUM -> LEVEL_MEDIUM;
            case HARD -> LEVEL_HARD;
        };
    }

    public static Color player(PlayerColor color) {
        return switch (color) {
            case RED -> new Color(0xEF4B4F);
            case GREEN -> new Color(0x1DB36B);
            case YELLOW -> new Color(0xFFBF1F);
            case BLUE -> new Color(0x3A78F2);
        };
    }

    /** Darker version of the player color, for shadows and edges. */
    public static Color playerDeep(PlayerColor color) {
        return switch (color) {
            case RED -> new Color(0xA81D2A);
            case GREEN -> new Color(0x0B6E40);
            case YELLOW -> new Color(0xB57C00);
            case BLUE -> new Color(0x1C44A6);
        };
    }

    public static Color playerLight(PlayerColor color) {
        return mix(player(color), Color.WHITE, 0.72f);
    }

    /** Mixes two colors. t = 0 gives a, t = 1 gives b. */
    public static Color mix(Color a, Color b, float t) {
        float u = 1 - t;
        return new Color(
                Math.round(a.getRed() * u + b.getRed() * t),
                Math.round(a.getGreen() * u + b.getGreen() * t),
                Math.round(a.getBlue() * u + b.getBlue() * t),
                Math.round(a.getAlpha() * u + b.getAlpha() * t));
    }

    public static Color alpha(Color c, float alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, Math.round(alpha * 255))));
    }

    // ---------------------------------------------------------------- fonts
    // The .ttf files are inside the jar (resources/fonts, OFL license), so the
    // game looks the same on Windows and macOS. If a file is missing we fall
    // back to the system font.

    private static final Map<String, Font> BASE = new HashMap<>();
    private static final Map<String, Font> CACHE = new HashMap<>();

    /** Rakkas is narrow and low for its size, so titles are set a little bigger. */
    private static final float DISPLAY_SCALE = 1.24f;
    /** Marhey is wide: where the sizes were made for narrow letters, it is set smaller. */
    private static final float ARABIC_SCENES = 0.8f;
    private static final float BIG_TEXT = 22f;

    /**
     * Rakkas, used for titles and buttons: heavy letters after old Arabic film
     * posters. It has one weight, so every weight looks the same. Hebrew and
     * Arabic have letters of their own.
     */
    public static Font display(int weight, float size) {
        if (Settings.language() == Settings.Language.HEBREW) {
            return font("SuezOne-400", size, Font.SERIF, Font.BOLD); // Rakkas has no Hebrew letters
        }
        if (Settings.language() == Settings.Language.ARABIC) {
            return arabic(size);
        }
        return OldLook.on() ? unbounded(size) : rakkas(size);
    }

    /** The name of the game and of our group: in Arabic they keep the letters they have in English. */
    public static Font logo(float size) {
        return Settings.language() == Settings.Language.ARABIC ? rakkas(size) : display(900, size);
    }

    private static Font unbounded(float size) {
        return font("Unbounded-700", size, Font.SANS_SERIF, Font.BOLD);
    }

    /** True for the font of titles and buttons in English. */
    static boolean isTitle(Font font) {
        return !Words.rightToLeft() && font != null && font.getName().startsWith("Rakkas");
    }

    /** The font this title had in the {@link OldLook}. */
    static Font oldTitle(Font today) {
        return unbounded(today.getSize2D() / DISPLAY_SCALE);
    }

    /** Marhey: round, open letters that are easy to read when they are small too. One weight for the whole game. */
    private static Font arabic(float size) {
        return font("Marhey-600", size, Font.SANS_SERIF, Font.BOLD);
    }

    private static Font rakkas(float size) {
        return font("Rakkas-400", size * DISPLAY_SCALE, Font.SERIF, Font.BOLD);
    }

    /** Bricolage Grotesque, used for normal text and buttons. Weights 400 to 800. Hebrew and Arabic have one font for everything. */
    public static Font ui(int weight, float size) {
        return drawn(weight, readable(size));
    }

    /** JetBrains Mono, used for numbers that should line up (times, dates). */
    public static Font mono(int weight, float size) {
        return drawnMono(weight, readable(size));
    }

    /** Text inside a drawing with fixed boxes: it doesn't follow the text size option. */
    public static Font drawn(int weight, float size) {
        return Words.rightToLeft() ? display(weight, size)
                : font(uiFile(weight), size, Font.SANS_SERIF, weight >= 600 ? Font.BOLD : Font.PLAIN);
    }

    /** Like {@link #drawn}, with the letters of {@link #mono}. */
    public static Font drawnMono(int weight, float size) {
        return Words.rightToLeft() ? display(weight, size) : font(monoFile(weight), size, Font.MONOSPACED, Font.PLAIN);
    }

    /** Normal text follows the text size option; what is big already stays. */
    private static float readable(float size) {
        return size >= BIG_TEXT ? size : Math.min(BIG_TEXT, size * Settings.textSize().scale());
    }

    /** The sign on a key of the keyboard: the same letters in every language, so a 0 is never taken for an o. */
    public static Font keyboard(float size) {
        return font("JetBrainsMono-700", size, Font.MONOSPACED, Font.BOLD);
    }

    /** Manga letters for the anime scenes. */
    public static Font manga(float size) {
        if (Settings.language() == Settings.Language.ARABIC) {
            return arabic(size * ARABIC_SCENES);
        }
        return font("Karantina-700", size, Font.SANS_SERIF, Font.BOLD);
    }

    /** The letters of the drawn page at the end of a game. */
    public static Font page(float size) {
        return Settings.language() == Settings.Language.ARABIC ? arabic(size * ARABIC_SCENES)
                : font("SuezOne-400", size, Font.SERIF, Font.BOLD);
    }

    /** Names on the drawn page: these letters are there in every language. */
    public static Font pageName(float size) {
        return font("Rubik-600", size, Font.SANS_SERIF, Font.BOLD);
    }

    private static String uiFile(int weight) {
        return "Bricolage-" + weight;
    }

    private static String monoFile(int weight) {
        return "JetBrainsMono-" + weight;
    }

    /** Rubik in the size of this font: it has English, Hebrew and Arabic letters. */
    static Font everyLetter(Font font) {
        return font("Rubik-600", font.getSize2D(), Font.SANS_SERIF, Font.BOLD);
    }

    private static synchronized Font font(String file, float size, String fallback, int style) {
        String key = file + "@" + size;
        Font cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        Font base = BASE.computeIfAbsent(file, Theme::load);
        Font result = base != null ? base.deriveFont(size) : new Font(fallback, style, Math.round(size));
        CACHE.put(key, result);
        return result;
    }

    private static Font load(String file) {
        try (InputStream in = Theme.class.getResourceAsStream("/fonts/" + file + ".ttf")) {
            if (in == null) {
                return null;
            }
            // the font is used as an object only, so it is not registered with the system:
            // registering makes the system load all its own fonts, which is slow on some computers
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException | FontFormatException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Copy of the graphics with antialiasing turned on. Remember to dispose() it. */
    public static Graphics2D quality(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g2;
    }

    /** Elapsed time as MM:SS, or H:MM:SS from one hour (SRS 3.1.1). */
    public static String formatDuration(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    /** The font with a little room between its letters. Arabic letters have to touch, so there it stays as it is. */
    public static Font spaced(Font font, float tracking) {
        return Words.rightToLeft() ? font
                : font.deriveFont(java.util.Map.of(java.awt.font.TextAttribute.TRACKING, tracking));
    }
}
