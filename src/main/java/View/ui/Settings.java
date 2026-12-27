package View.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * The player's options (US-OPT): graphics quality, animations and window mode.
 * They are kept in the same place as the volume (java.util.prefs), so they
 * are still there the next time the game is opened.
 *
 * <p>The place can be changed with {@code -Dludo.prefs=/some/node}, so the
 * tests and screenshots never touch the player's real options.
 */
public final class Settings {
    /** How much eye candy is drawn. Auto draws all of it, unless the computer is too slow ({@link AutoGraphics}). */
    public enum Graphics { AUTO, HIGH, LOW }

    /** Full animations, or short ones (reduced motion). */
    public enum Motion { FULL, REDUCED }

    /** The window covers the whole screen, or is a normal window. */
    public enum Window { FULLSCREEN, WINDOWED }

    /** The table the game is played on. The rules are the same on all of them. */
    public enum Board {
        COURTYARD("Courtyard", "A night in an old courtyard, with lanterns of colored glass."),
        SUNSET("Bab al-Hara", "The gate at sunset. The alligator watches every move."),
        COFFEEHOUSE("Coffeehouse", "The storyteller's coffeehouse, with coffee and brass lamps.");

        private final String title;
        private final String about;

        Board(String title, String about) {
            this.title = title;
            this.about = about;
        }

        public String title() { return title; }

        public String about() { return about; }

        /** The start of the names of its pictures. */
        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** The weather over the board. It only changes the look, never the rules. */
    public enum Weather {
        OFF("Off"), CHANGING("Changing"), RAIN("Rain"), THUNDER("Thunder"), SNOW("Snow"), SAND("Sand");

        private final String title;

        Weather(String title) { this.title = title; }

        public String title() { return title; }
    }

    /** How long a player may think about each roll and each choice. */
    public enum TurnTime {
        OFF(0), SEC_15(15), SEC_30(30), SEC_60(60);

        private final int seconds;

        TurnTime(int seconds) { this.seconds = seconds; }

        public int seconds() { return seconds; }

        public String title() { return seconds == 0 ? "Off" : seconds + " s"; }
    }

    /** Size of the normal text. Titles are big already and stay as they are. */
    public enum TextSize {
        NORMAL("Normal", 1f), LARGE("Large", 1.14f), EXTRA("Extra large", 1.28f);

        private final String title;
        private final float scale;

        TextSize(String title, float scale) {
            this.title = title;
            this.scale = scale;
        }

        public String title() { return title; }

        public float scale() { return scale; }
    }

    /** The language of the game. The names are written the way their readers write them. */
    public enum Language {
        ENGLISH("English", java.util.Locale.ENGLISH), HEBREW("\u05e2\u05d1\u05e8\u05d9\u05ea", java.util.Locale.forLanguageTag("he")),
        ARABIC("\u0627\u0644\u0639\u0631\u0628\u064a\u0629", java.util.Locale.forLanguageTag("ar"));

        private final String title;
        private final java.util.Locale locale;

        Language(String title, java.util.Locale locale) {
            this.title = title;
            this.locale = locale;
        }

        public String title() { return title; }

        public java.util.Locale locale() { return locale; }
    }

    /** Options that are only on or off. */
    public enum Flag {
        /** The anime scenes and films during a game. */
        SCENES(true),
        /** The camera swings round the first capture of a game in slow motion. */
        BULLET_TIME(true),
        /** The guardian of a color comes once in a game, on a six. */
        GUARDIANS(true),
        /** The alligator may come out of the window onto the desktop. */
        DESKTOP(true),
        /** The camera flies over a board before the first game on it. */
        FLIGHT(true),
        /** The camera follows the pieces and goes close to big moments. */
        FILM_CAMERA(false),
        /** The trailer when the game is opened. */
        TRAILER(true),
        /** The words in the scenes. */
        SUBTITLES(true),
        /** Short tips the first time something happens. */
        TIPS(true),
        /** Brighter text and lines. */
        HIGH_CONTRAST(false);

        private final boolean first;
        /** What is set now, or null when it was not read yet. */
        private volatile Boolean on;

        Flag(boolean first) { this.first = first; }

        String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private static final String TIP_SEEN = "tip.";

    static final String NODE = "/View/ui";
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static Graphics graphics;
    private static Motion motion;
    private static Window window;
    private static Board board;
    private static TurnTime turnTime;
    private static Weather weather;
    private static TextSize textSize;
    private static volatile Language language;

    private Settings() { }

    /** Where the options are kept. The sound volume lives here too. */
    public static Preferences node() {
        return Preferences.userRoot().node(System.getProperty("ludo.prefs", NODE));
    }

    public static synchronized Graphics graphics() {
        if (graphics == null) graphics = read("graphics", Graphics.AUTO);
        return graphics;
    }

    public static synchronized Motion motion() {
        if (motion == null) {
            motion = Boolean.getBoolean("reducedMotion") ? Motion.REDUCED : read("motion", Motion.FULL);
        }
        return motion;
    }

    /**
     * Every launch opens fullscreen. Options or F11 switch to a window for this run only;
     * the choice is not kept, so the next start is fullscreen again.
     */
    public static synchronized Window window() {
        if (window == null) window = Window.FULLSCREEN;
        return window;
    }

    public static synchronized Board board() {
        if (board == null) board = read("board", Board.COURTYARD);
        return board;
    }

    public static void setBoard(Board value) {
        synchronized (Settings.class) {
            if (value == board()) return;
            board = value;
        }
        write("board", value);
        changed();
    }

    /** Off until the player chooses a time, so a normal game has no limit. */
    public static synchronized TurnTime turnTime() {
        if (turnTime == null) turnTime = read("turnTime", TurnTime.OFF);
        return turnTime;
    }

    public static void setTurnTime(TurnTime value) {
        synchronized (Settings.class) {
            if (value == turnTime()) return;
            turnTime = value;
        }
        write("turnTime", value);
        changed();
    }

    /** Off until the player chooses one, so a normal game looks as always. */
    public static synchronized Weather weather() {
        if (weather == null) weather = read("weather", Weather.OFF);
        return weather;
    }

    public static void setWeather(Weather value) {
        synchronized (Settings.class) {
            if (value == weather()) return;
            weather = value;
        }
        write("weather", value);
        changed();
    }

    public static synchronized TextSize textSize() {
        if (textSize == null) textSize = read("textSize", TextSize.NORMAL);
        return textSize;
    }

    public static void setTextSize(TextSize value) {
        synchronized (Settings.class) {
            if (value == textSize()) return;
            textSize = value;
        }
        write("textSize", value);
        changed();
    }

    /** English until the player chooses another one. Asked while drawing, so it is read only once. */
    public static Language language() {
        Language now = language;
        if (now == null) {
            now = read("language", Language.ENGLISH);
            language = now;
        }
        return now;
    }

    public static void setLanguage(Language value) {
        if (value == language()) {
            return;
        }
        language = value;
        Words.forget();
        write("language", value);
        changed();
    }

    /** Asked while drawing, so it is read from the disk only once. */
    public static boolean on(Flag flag) {
        Boolean now = flag.on;
        if (now == null) {
            now = node().getBoolean(flag.key(), flag.first);
            flag.on = now;
        }
        return now;
    }

    public static void set(Flag flag, boolean on) {
        if (on == on(flag)) {
            return;
        }
        flag.on = on;
        node().putBoolean(flag.key(), on);
        changed();
    }

    /** True the first time only, for each tip. */
    public static boolean firstTime(String tip) {
        if (node().getBoolean(TIP_SEEN + tip, false)) {
            return false;
        }
        node().putBoolean(TIP_SEEN + tip, true);
        return true;
    }

    /** All tips are shown once more. */
    public static void forgetTips(Iterable<String> tips) {
        tips.forEach(tip -> node().remove(TIP_SEEN + tip));
    }

    public static void setGraphics(Graphics value) {
        synchronized (Settings.class) {
            if (value == graphics()) return;
            graphics = value;
        }
        if (value == Graphics.AUTO) {
            AutoGraphics.again();
        }
        write("graphics", value);
        changed();
    }

    public static void setMotion(Motion value) {
        synchronized (Settings.class) {
            if (value == motion()) return;
            motion = value;
        }
        write("motion", value);
        Anim.setReducedMotion(value == Motion.REDUCED);
        changed();
    }

    public static void setWindow(Window value) {
        synchronized (Settings.class) {
            if (value == window()) return;
            window = value;
        }
        changed();
    }

    /** Called after any option changed, so the screen can follow at once. */
    public static synchronized void onChange(Runnable listener) {
        LISTENERS.add(listener);
    }

    public static synchronized void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    /** Forgets what was read, so the next call reads the stored options again (for tests). */
    static synchronized void reload() {
        graphics = null;
        motion = null;
        window = null;
        board = null;
        turnTime = null;
        weather = null;
        textSize = null;
        language = null;
        Words.forget();
        for (Flag flag : Flag.values()) {
            flag.on = null;
        }
        AutoGraphics.reload();
    }

    static void changed() {
        List<Runnable> copy;
        synchronized (Settings.class) {
            copy = new ArrayList<>(LISTENERS);
        }
        copy.forEach(Runnable::run);
    }

    private static <E extends Enum<E>> E read(String key, E fallback) {
        try {
            String stored = node().get(key, fallback.name());
            return Enum.valueOf(fallback.getDeclaringClass(), stored);
        } catch (IllegalArgumentException e) {
            return fallback; // an old or broken value
        } catch (Exception | Error e) {
            return fallback; // no place to keep settings
        }
    }

    private static void write(String key, Enum<?> value) {
        try {
            Preferences node = node();
            node.put(key, value.name());
            node.flush();
        } catch (Exception | Error e) {
            // can't keep it; it still works for this run
        }
    }
}
