package View.ui;

import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;
import javax.swing.text.StyleConstants;

/**
 * Stops a text field from taking more than it may, while it is typed or pasted: what fits goes in, the rest
 * is left out. The rules themselves are in the model; this only keeps the player from typing for nothing.
 */
public final class Limit extends DocumentFilter {
    /** Decides about one character, with the text that stands before and after it. */
    public interface Rule {
        boolean takes(CharSequence before, char c, CharSequence after);
    }

    /** Hears about what was left out: because the field is full, or because of the character. */
    public interface Refused {
        void refused(boolean full);
    }

    private final int max;
    private final Rule rule;
    private final Refused refused;

    private Limit(int max, Rule rule, Refused refused) {
        this.max = max;
        this.rule = rule;
        this.refused = refused;
    }

    public static void put(JTextComponent field, int max, Rule rule, Refused refused) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new Limit(max, rule, refused));
    }

    /** Any text without control characters and without the invisible ones that turn a line around. */
    public static boolean plain(CharSequence before, char c, CharSequence after) {
        return c == '\n' || c == '\t' || !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT;
    }

    @Override
    public void insertString(FilterBypass to, int at, String text, AttributeSet style) throws BadLocationException {
        replace(to, at, 0, text, style);
    }

    @Override
    public void replace(FilterBypass to, int at, int length, String text, AttributeSet style) throws BadLocationException {
        // letters that are still being put together by the keyboard (accents, Asian scripts) come again when they are ready
        if (text == null || style != null && style.isDefined(StyleConstants.ComposedTextAttribute)) {
            to.replace(at, length, text, style);
            return;
        }
        int all = to.getDocument().getLength();
        StringBuilder before = new StringBuilder(to.getDocument().getText(0, at));
        String after = to.getDocument().getText(at + length, all - at - length);
        boolean full = false;
        boolean wrong = false;
        for (int i = 0; i < text.length() && !full; i++) {
            char c = text.charAt(i);
            if (!rule.takes(before, c, after)) {
                wrong = true;
            } else if (before.length() + after.length() >= max) {
                full = true;
            } else {
                before.append(c);
            }
        }
        if (before.length() > at && Character.isHighSurrogate(before.charAt(before.length() - 1))) {
            before.setLength(before.length() - 1); // the other half of this sign had no room
        }
        to.replace(at, length, before.substring(at), style);
        if (full || wrong) {
            refused.refused(full);
        }
    }
}
