package View.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Breaking and shortening the text the admin screens draw themselves. */
class TextWrapTest {
    /** Every letter is 10 wide, so the widths are easy to follow. */
    private static final ToIntFunction<String> TEN_EACH = s -> s.length() * 10;

    @Test
    void aShortTextStaysOnOneLine() {
        assertEquals(List.of("one two"), Text.wrap("one two", 100, 0, TEN_EACH));
    }

    @Test
    void aLineBreaksBeforeTheWordThatDoesNotFit() {
        assertEquals(List.of("one two", "three", "four"), Text.wrap("one two three four", 70, 0, TEN_EACH));
    }

    @Test
    void theFirstLineIsShorterByItsIndent() {
        // "one two" is 70 wide, but 30 of the first line are taken
        assertEquals(List.of("one", "two"), Text.wrap("one two", 70, 30, TEN_EACH));
        assertEquals(List.of("one", "two six"), Text.wrap("one two six", 70, 30, TEN_EACH));
    }

    @Test
    void aLineBreakInTheTextStartsANewLine() {
        assertEquals(List.of("one", "two three"), Text.wrap("one\ntwo three", 200, 0, TEN_EACH));
    }

    @Test
    void aWordWiderThanTheLineIsCut() {
        List<String> lines = Text.wrap("abcdefghijkl end", 50, 0, TEN_EACH);
        assertEquals(List.of("abcde", "fghij", "kl", "end"), lines);
        for (String line : lines) {
            assertTrue(TEN_EACH.applyAsInt(line) <= 50, line);
        }
    }

    @Test
    void anEmptyTextHasNoLines() {
        assertTrue(Text.wrap("", 100, 0, TEN_EACH).isEmpty());
    }

    @Test
    void fitKeepsATextThatIsNarrowEnough() {
        assertEquals("Singleton", Text.fit("Singleton", 90, TEN_EACH));
    }

    @Test
    void fitEndsATooLongTextWithDots() {
        String fitted = Text.fit("The observer pattern", 100, TEN_EACH);
        assertEquals("The obs...", fitted);
        assertTrue(TEN_EACH.applyAsInt(fitted) <= 100);
        // no space is left in front of the dots
        assertEquals("The...", Text.fit("The observer pattern", 70, TEN_EACH));
    }
}
