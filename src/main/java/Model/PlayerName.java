package Model;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What a player may be called (P-SET-3): letters of any language, with single spaces, hyphens and
 * apostrophes between them. Digits are only in the names the game gives itself, such as "Player 2".
 */
public final class PlayerName {
    public static final int MAX_LENGTH = 16;
    public static final String LETTERS_ONLY = "A name can only have letters";
    static final String NO_NAME = "This doesn't look like a name";
    public static final String TOO_LONG = "A name can have at most " + MAX_LENGTH + " characters";

    private static final Pattern GIVEN = Pattern.compile("(Player|\u05E9\u05D7\u05E7\u05DF|\u0644\u0627\u0639\u0628) [1-4]");
    /** A letter with its accents, and more of them with one sign between. */
    private static final Pattern LETTERS = Pattern.compile("\\p{L}\\p{M}*(?:[ '-]?\\p{L}\\p{M}*)*");
    private static final Pattern SAME_LETTER = Pattern.compile("(\\p{L})\\1{3}");
    /** Five Latin letters in a row without a vowel, once the accents are off. */
    private static final Pattern NO_VOWEL = Pattern.compile("(?<![a-z])[b-df-hj-np-tv-xz]{5,}(?![a-z])");
    private static final Pattern MANY_CONSONANTS = Pattern.compile("[b-df-hj-np-tv-xz]{8}");

    private PlayerName() { }

    /** The name as the game keeps it: no spaces around it, one space between words. */
    public static String clean(String typed) {
        if (typed == null) {
            return "";
        }
        return Normalizer.normalize(typed, Normalizer.Form.NFC).replace('\u2019', '\'')
                .replaceAll("[\\s\\p{Z}]+", " ").strip();
    }

    /** Why this can't be the name of a player, or null if it can. */
    public static String problem(String name) {
        if (name.length() > MAX_LENGTH) {
            return TOO_LONG;
        }
        if (GIVEN.matcher(name).matches()) {
            return null;
        }
        if (!LETTERS.matcher(name).matches() || name.codePoints().anyMatch(Character::isSupplementaryCodePoint)) {
            return LETTERS_ONLY;
        }
        return isMash(name) ? NO_NAME : null;
    }

    /** Keys pressed at random, such as "mslhndjhnmh". Only Latin letters show it: Hebrew and Arabic leave vowels out. */
    private static boolean isMash(String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return SAME_LETTER.matcher(plain).find() || NO_VOWEL.matcher(plain).find() || MANY_CONSONANTS.matcher(plain).find();
    }

    /** True if this character can be typed between what is already in the field. */
    public static boolean takes(CharSequence before, char c, CharSequence after) {
        if (Character.isLetter(c)) {
            return true;
        }
        char last = before.isEmpty() ? 0 : before.charAt(before.length() - 1);
        if (c == ' ' || c == '-' || c == '\'' || c == '\u2019' || Character.getType(c) == Character.NON_SPACING_MARK) {
            return Character.isLetter(last) || Character.getType(c) == Character.NON_SPACING_MARK
                    && Character.getType(last) == Character.NON_SPACING_MARK;
        }
        return Character.isDigit(c) && after.isEmpty() && GIVEN.matcher(before.toString() + c).matches();
    }
}
