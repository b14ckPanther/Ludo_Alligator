package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The game in Hebrew and Arabic: every text has both, and names stay as they were typed. */
class WordsTest {
    private static final String NODE = "/ludo-alligator-tests/words";
    private String before;

    @BeforeEach
    void freshPlace() throws Exception {
        before = System.getProperty("ludo.prefs");
        System.setProperty("ludo.prefs", NODE);
        Preferences.userRoot().node(NODE).clear();
        Settings.reload();
        Words.forget();
    }

    @AfterEach
    void cleanUp() throws Exception {
        Preferences.userRoot().node(NODE).removeNode();
        if (before == null) {
            System.clearProperty("ludo.prefs");
        } else {
            System.setProperty("ludo.prefs", before);
        }
        Settings.reload();
        Words.forget();
    }

    private static String plain(String said) {
        return said.charAt(0) == Words.MARK ? said.substring(1) : said;
    }

    @Test
    void theGameStartsInEnglishAndEnglishTextsStayTheSame() {
        assertEquals(Settings.Language.ENGLISH, Settings.language());
        String text = "Roll the dice";
        assertSame(text, Words.say(text));
        assertFalse(Words.rightToLeft());
        assertEquals(30, Words.turned(30, 100));
    }

    @Test
    void theLanguageIsKept() {
        Settings.setLanguage(Settings.Language.ARABIC);
        Settings.reload();
        assertEquals(Settings.Language.ARABIC, Settings.language());
    }

    @Test
    void everyTextHasBothLanguagesAndTheSameHoles() {
        Set<String> seen = new HashSet<>();
        assertTrue(Words.entries().size() > 600);
        for (Words.Entry entry : Words.entries()) {
            assertTrue(seen.add(entry.english()), "twice: " + entry.english());
            assertFalse(entry.hebrew().isBlank(), entry.english());
            assertFalse(entry.arabic().isBlank(), entry.english());
            sameHoles(entry.english(), entry.hebrew());
            sameHoles(entry.english(), entry.arabic());
        }
    }

    /** The holes come in the same order. Only a last number may be left out: "1 question" is said in words. */
    private static void sameHoles(String english, String other) {
        String holes = Words.kinds(english);
        String said = Words.kinds(other);
        assertTrue(said.equals(holes) || holes.equals(said + "n"), english + " -> " + other);
    }

    @Test
    void everyLetterOfTheTextsIsInTheFonts() {
        for (Settings.Language language : new Settings.Language[]{Settings.Language.HEBREW, Settings.Language.ARABIC}) {
            Settings.setLanguage(language);
            for (Words.Entry entry : Words.entries()) {
                String text = entry.in(language).replaceAll("<[^>]*>|\\{.}", "");
                assertTrue(Theme.ui(600, 14f).canDisplayUpTo(text) < 0, text);
                assertTrue(Words.fontFor(Theme.display(900, 20f), text).canDisplayUpTo(text) < 0, text);
            }
        }
    }

    @Test
    void namesInsideATextStayAsTheyWereTyped() {
        Settings.setLanguage(Settings.Language.HEBREW);
        assertTrue(Words.say("Easy starts!").contains("Easy"), "a player may be called like a text of the game");
        assertEquals("Easy", Words.name("Easy"));
        assertEquals("שחקן 2", Words.name("Player 2"));
    }

    @Test
    void aTextThatWasTranslatedIsNotTranslatedAgain() {
        Settings.setLanguage(Settings.Language.HEBREW);
        String said = Words.say("Play");
        assertEquals("משחק", plain(said));
        assertSame(said, Words.say(said));
    }

    @Test
    void aTextOfTwoSentencesIsSaidInFull() {
        Settings.setLanguage(Settings.Language.HEBREW);
        String said = Words.say("Easy, Medium");
        assertTrue(said.contains("קל") && said.contains("בינוני"), said);
    }

    @Test
    void partsChangeSidesOnlyFromRightToLeft() {
        assertEquals(0, startOfTheFirstPart());
        Settings.setLanguage(Settings.Language.HEBREW);
        assertEquals(70, startOfTheFirstPart());
    }

    private static int startOfTheFirstPart() {
        JPanel all = new JPanel(new BorderLayout());
        JPanel first = new JPanel();
        first.setPreferredSize(new Dimension(30, 10));
        all.add(first, BorderLayout.WEST);
        Turned.round(all);
        all.setSize(100, 10);
        all.doLayout();
        return first.getX();
    }

    @Test
    void aClickIsFoundWhereTheTurnedDrawingIs() {
        Settings.setLanguage(Settings.Language.ARABIC);
        var g = new BufferedImage(100, 10, BufferedImage.TYPE_INT_RGB).createGraphics();
        Words.turn(g, 100);
        assertTrue(Words.isTurned(g));
        assertEquals(70, Words.turned(30, 100));
        g.dispose();
    }

    @Test
    void aHebrewOrArabicNameCanBeReadInTheEnglishGame() throws Exception {
        JTextField field = Field.text("Player name");
        java.awt.Font own = field.getFont();
        for (String name : new String[]{"\u05E0\u05D5\u05E8", "\u0622\u064A\u0629"}) {
            SwingUtilities.invokeAndWait(() -> field.setText(name));
            SwingUtilities.invokeAndWait(() -> { }); // the font changes right after the letter
            assertTrue(field.getFont().canDisplayUpTo(name) < 0, name);
            assertTrue(Text.label(name, own, java.awt.Color.WHITE).getFont().canDisplayUpTo(name) < 0, name);
            assertTrue(Text.wrapping(name, own, java.awt.Color.WHITE, 100).getFont().canDisplayUpTo(name) < 0, name);
        }
        SwingUtilities.invokeAndWait(() -> field.setText("Nour"));
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(own, field.getFont());
    }

    @Test
    void theWordsOfTheScenesFollowTheLanguage() {
        assertEquals("It's over.", Words.plain("It's over."));
        Settings.setLanguage(Settings.Language.HEBREW);
        assertEquals("\u05E0\u05D2\u05DE\u05E8.", Words.plain("It's over."));
        Settings.setLanguage(Settings.Language.ARABIC);
        String arabic = Words.plain("It's over.");
        assertTrue(Theme.manga(40).canDisplayUpTo(arabic) < 0, arabic);
    }

    @Test
    void hebrewAndArabicHaveOneFontEach() {
        for (Settings.Language language : List.of(Settings.Language.HEBREW, Settings.Language.ARABIC)) {
            Settings.setLanguage(language);
            String title = Theme.display(900, 20).getFontName();
            assertEquals(title, Theme.ui(400, 14).getFontName());
            assertEquals(title, Theme.mono(600, 14).getFontName());
            assertEquals(title, Theme.drawn(600, 14).getFontName());
            assertEquals(title, Theme.drawnMono(600, 14).getFontName());
            for (Words.Entry entry : Words.entries()) {
                String said = entry.in(language).replaceAll("<[^>]*>", "").replaceAll("[\\u2190\\u2192]", "");
                assertTrue(Theme.ui(400, 14).canDisplayUpTo(said) < 0, said);
            }
        }
    }

    @Test
    void namesTheGameGaveAreTranslatedInLists() {
        Settings.setLanguage(Settings.Language.ARABIC);
        String said = Words.say("Pieces home: Aya 2, Player 3 0");
        assertTrue(said.contains("Aya 2") && !said.contains("Player"), said);
    }
}
