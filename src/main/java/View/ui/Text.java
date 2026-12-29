package View.ui;

import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JScrollPane;
import javax.swing.JScrollBar;
import javax.swing.BorderFactory;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Helpers for labels and scroll panes in the game style. */
public final class Text {
    private static final String AS_TYPED = "as typed";

    private Text() { }

    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel() {
            @Override
            public void setText(String english) {
                super.setText(Words.say(english));
            }

            /** A Hebrew or Arabic name needs a font with its letters. */
            @Override
            public Font getFont() {
                Font font = super.getFont();
                return font == null || getText() == null ? font : Words.fontFor(font, getText());
            }
        };
        l.setText(text);
        if (Words.rightToLeft()) {
            l.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        }
        // a few pixels extra on the right: with antialiased text the last letter can be cut off otherwise
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** A label that wraps its text to the given width (in pixels). */
    public static JLabel paragraph(String text, Font font, Color color, int width) {
        JLabel l = new JLabel("<html><div style='width:" + width + "px'>" + escape(Words.say(text)) + "</div></html>");
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** This area shows what somebody wrote, such as a question: it is never translated. */
    public static JTextArea typed(JTextArea area) {
        area.putClientProperty(AS_TYPED, true);
        return area;
    }

    /**
     * Text that wraps to the width it really gets from the layout, up to
     * maxWidth. Safer than an HTML label, whose wrap width is drawn a bit
     * differently on Windows and macOS.
     */
    public static JTextArea wrapping(String text, Font font, Color color, int maxWidth) {
        JTextArea area = new JTextArea() {
            private Font own;

            /** The text starts at the side where its own language starts. */
            @Override
            public void setText(String next) {
                String said = getClientProperty(AS_TYPED) == null ? Words.say(next) : next;
                setComponentOrientation(Words.startsRight(said) ? ComponentOrientation.RIGHT_TO_LEFT
                        : ComponentOrientation.LEFT_TO_RIGHT);
                super.setText(said);
                own = own == null ? getFont() : own;
                super.setFont(Words.fontFor(own, said));
            }

            @Override
            public void setFont(Font font) {
                own = font;
                super.setFont(font == null || getDocument() == null ? font : Words.fontFor(font, getText()));
            }

            @Override
            public Dimension getMaximumSize() {
                return new Dimension(maxWidth, super.getPreferredSize().height);
            }
        };
        area.setText(text);
        area.setFont(font);
        area.setForeground(color);
        area.setOpaque(false);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setHighlighter(null);
        return area;
    }

    /**
     * Breaks a text into lines that are not wider than {@code width}, for
     * text we draw ourselves. A line break in the text starts a new line, and
     * a word that is wider than a whole line is cut.
     *
     * @param firstIndent room that is already taken at the start of the first line
     * @param measure     the width of a piece of text, from the font it is drawn in
     */
    public static List<String> wrap(String text, int width, int firstIndent, ToIntFunction<String> measure) {
        List<String> out = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                int room = width - (out.isEmpty() ? firstIndent : 0);
                String longer = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && measure.applyAsInt(longer) > room) {
                    out.add(line.toString());
                    line = new StringBuilder(word);
                    room = width;
                } else {
                    line = new StringBuilder(longer);
                }
                // one word alone that does not fit: cut it where the line ends
                while (line.length() > 1 && measure.applyAsInt(line.toString()) > room) {
                    int fits = line.length() - 1;
                    while (fits > 1 && measure.applyAsInt(line.substring(0, fits)) > room) {
                        fits--;
                    }
                    out.add(line.substring(0, fits));
                    line = new StringBuilder(line.substring(fits));
                    room = width;
                }
            }
            if (line.length() > 0) {
                out.add(line.toString());
            }
        }
        return out;
    }

    /** The same font, made smaller only if the text would not fit into the width. */
    public static Font shrink(Graphics g, Font font, String text, double width) {
        int needed = Words.width(g.getFontMetrics(font), text);
        return needed <= width ? font : font.deriveFont((float) (font.getSize2D() * width / needed * 0.99));
    }

    /** The text, or its start with three dots when it is wider than {@code width}. */
    public static String fit(String text, int width, ToIntFunction<String> measure) {
        if (measure.applyAsInt(text) <= width) {
            return text;
        }
        String dots = "...";
        int keep = text.length();
        while (keep > 0 && measure.applyAsInt(text.substring(0, keep).stripTrailing() + dots) > width) {
            keep--;
        }
        return text.substring(0, keep).stripTrailing() + dots;
    }

    public static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    public static JScrollPane scroll(Component view) {
        return dressed(new JScrollPane(view));
    }

    /** The same look for a scroll pane that was made somewhere else. */
    static JScrollPane dressed(JScrollPane sp) {
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setViewportBorder(null);
        styleBar(sp.getVerticalScrollBar());
        styleBar(sp.getHorizontalScrollBar());
        sp.getVerticalScrollBar().setUnitIncrement(18);
        return sp;
    }

    private static void styleBar(JScrollBar bar) {
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(10, 10));
        bar.setUI(new BasicScrollBarUI() {
            @Override protected void paintTrack(Graphics g, javax.swing.JComponent c, Rectangle r) { }

            private final StillFrame thumb = new StillFrame();

            @Override protected void paintThumb(Graphics g0, javax.swing.JComponent c, Rectangle r) {
                Graphics gr = g0.create();
                gr.translate(r.x, r.y);
                thumb.paint(gr, r.width, r.height, isThumbRollover(), still -> {
                    Graphics2D g = Theme.quality(still);
                    g.setColor(isThumbRollover() ? Theme.alpha(Theme.CHALK, 0.4f) : Theme.alpha(Theme.CHALK, 0.18f));
                    g.fill(new RoundRectangle2D.Double(2, 2, r.width - 4, r.height - 4, 6, 6));
                    g.dispose();
                });
                gr.dispose();
            }

            // a long list still has a thumb that can be seen and grabbed
            @Override protected Dimension getMinimumThumbSize() { return new Dimension(10, 36); }

            @Override protected JButton createDecreaseButton(int o) { return zero(); }
            @Override protected JButton createIncreaseButton(int o) { return zero(); }

            private JButton zero() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
    }
}
