package View.game;

import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The short rule above the dice, from right to left. An HTML label can't use the
 * fonts inside the jar, so in Hebrew and Arabic the lines are drawn here. Lines
 * that are too long get smaller letters.
 */
final class Hint extends JComponent {
    private static final Pattern PIECE = Pattern.compile("<font color='(#[0-9A-F]{6})'>(.*?)</font>|([^<]+)");
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);

    private final List<TextLayout> lines = new ArrayList<>();

    static JComponent of(String text, Font font, Color color) {
        return Words.rightToLeft() && text.startsWith("<html>") ? new Hint(Words.say(text), font, color)
                : Text.label(text, font, color);
    }

    private Hint(String html, Font font, Color color) {
        StringBuilder spoken = new StringBuilder();
        for (String line : html.replaceAll("</?(html|div)[^>]*>", "").split("<br>")) {
            StringBuilder plain = new StringBuilder();
            List<int[]> places = new ArrayList<>();
            List<Color> colors = new ArrayList<>();
            Matcher piece = PIECE.matcher(line);
            while (piece.find()) {
                int from = plain.length();
                plain.append(piece.group(1) == null ? piece.group(3) : piece.group(2));
                places.add(new int[]{from, plain.length()});
                colors.add(piece.group(1) == null ? color : Color.decode(piece.group(1)));
            }
            AttributedString letters = new AttributedString(plain.toString());
            letters.addAttribute(TextAttribute.FONT, font);
            letters.addAttribute(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_RTL);
            for (int i = 0; i < places.size(); i++) {
                letters.addAttribute(TextAttribute.FOREGROUND, colors.get(i), places.get(i)[0], places.get(i)[1]);
            }
            lines.add(new TextLayout(letters.getIterator(), CONTEXT));
            spoken.append(plain).append(' ');
        }
        getAccessibleContext().setAccessibleName(spoken.toString().trim());
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public AccessibleRole getAccessibleRole() {
                    return AccessibleRole.LABEL;
                }
            };
        }
        return accessibleContext;
    }

    @Override
    public Dimension getPreferredSize() {
        double wide = 0;
        double high = 0;
        for (TextLayout line : lines) {
            wide = Math.max(wide, line.getAdvance());
            high += height(line);
        }
        return new Dimension((int) Math.ceil(wide), (int) Math.ceil(high));
    }

    private static double height(TextLayout line) {
        return line.getAscent() + line.getDescent();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        double k = 1;
        for (TextLayout line : lines) {
            k = Math.min(k, getWidth() / (double) line.getAdvance());
        }
        Graphics2D g = Theme.quality(g0);
        double y = 0;
        for (TextLayout line : lines) {
            Graphics2D at = (Graphics2D) g.create();
            at.translate(getWidth() - line.getAdvance() * k, y + line.getAscent());
            at.scale(k, k);
            line.draw(at, 0, 0);
            at.dispose();
            y += height(line);
        }
        g.dispose();
    }
}
