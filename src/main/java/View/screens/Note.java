package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.List;

/**
 * One or more lines of text on an admin card, with a small sign in front
 * for errors and notices. The text wraps to the width it gets and stands in
 * the middle of it, or on the left after {@link #left()}.
 */
final class Note extends A11yComponent {
    /** What kind of text it is; the kind gives the color and the sign. */
    enum Kind { PLAIN, ERROR, NOTICE, GOOD }

    private final Font font;
    private final int width;
    private boolean centered = true;
    private Kind kind = Kind.PLAIN;
    private String text = "";
    private List<String> lines = List.of();
    private int wrappedFor = -1;
    private double shown = 1;

    /** A note as wide as the rows of the sign-in card. */
    Note(Font font) {
        this(font, AuthScreen.ROW_W);
    }

    /** @param width the width the note asks for; it also wraps to it until it is laid out */
    Note(Font font, int width) {
        super(AccessibleRole.LABEL);
        this.font = font;
        this.width = width;
        setOpaque(false);
        setFocusable(false);
    }

    /** Text from the left edge instead of in the middle. */
    Note left() {
        centered = false;
        return this;
    }

    /** Changes the text; an empty text keeps the room of one line, so the card does not jump. */
    void say(Kind kind, String text) {
        String next = text == null ? "" : text.trim();
        boolean fresh = !next.isEmpty() && !(next.equals(this.text) && kind == this.kind);
        this.kind = kind;
        this.text = next;
        getAccessibleContext().setAccessibleName(Words.say(next));
        int before = lines.size();
        wrap(Math.max(getWidth(), width));
        if (lines.size() != before) {
            setMaximumSize(null);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, getPreferredSize().height));
            revalidate();
        }
        if (fresh && kind != Kind.PLAIN && !Anim.reducedMotion()) {
            Anim.run(240, Anim.Ease.OUT_CUBIC, t -> {
                shown = t;
                repaint();
            });
        }
        repaint();
    }

    String text() {
        return text;
    }

    private int signWidth() {
        return kind == Kind.PLAIN ? 0 : 24;
    }

    /**
     * Breaks the text into lines for the given width. When it needs more
     * than one line, the lines are made about the same length, so no
     * single word is left alone on the last line.
     */
    private void wrap(int width) {
        wrappedFor = width;
        List<String> widest = linesFor(width);
        lines = widest;
        for (int narrower = width - 12; widest.size() > 1 && narrower > width / 2; narrower -= 12) {
            List<String> tighter = linesFor(narrower);
            if (tighter.size() > widest.size()) {
                break;
            }
            lines = tighter;
        }
    }

    private List<String> linesFor(int width) {
        FontMetrics fm = getFontMetrics(font);
        return Text.wrap(Words.say(text), width, signWidth(), fm::stringWidth);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(font);
        return new Dimension(width, Math.max(1, lines.size()) * (fm.getHeight() + 1));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (text.isEmpty()) {
            return;
        }
        if (wrappedFor != getWidth()) {
            wrap(getWidth());
        }
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(shown)));
        g.translate(0, (1 - shown) * 5);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int lineH = fm.getHeight() + 1;
        Color color = switch (kind) {
            case PLAIN -> Theme.CHALK_DIM;
            case ERROR -> Theme.DANGER;
            case NOTICE -> Theme.GOLD;
            case GOOD -> Theme.SUCCESS;
        };
        // a short note keeps to the middle of the height it was given
        double top = Math.max(0, (getHeight() - lines.size() * lineH) / 2.0);
        for (int i = 0; i < lines.size(); i++) {
            int textW = Words.width(fm, lines.get(i));
            int sign = i == 0 ? signWidth() : 0;
            double x = centered ? (getWidth() - textW - sign) / 2.0 : 0;
            double baseline = top + i * lineH + fm.getAscent();
            if (sign > 0) {
                paintSign(g, x, top + i * lineH + (lineH - 17) / 2.0, color);
            }
            g.setColor(color);
            Words.draw(g, lines.get(i), (float) (x + sign), (float) baseline);
        }
        g.dispose();
    }

    /** The small round sign before the text: ! for an error, a clock for a notice, a check when all is well. */
    private void paintSign(Graphics2D g, double x, double y, Color color) {
        double side = 17;
        switch (kind) {
            case ERROR -> {
                g.setColor(Theme.alpha(color, 0.18f));
                g.fill(new Ellipse2D.Double(x, y, side, side));
                g.setColor(color);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(x + side / 2, y + 4.4, x + side / 2, y + 9.4));
                g.fill(new Ellipse2D.Double(x + side / 2 - 1.2, y + 11.6, 2.4, 2.4));
            }
            case NOTICE -> Icons.draw(g, Icon.CLOCK, x, y, side, color);
            case GOOD -> Icons.draw(g, Icon.CHECK, x, y, side, color);
            default -> { }
        }
    }
}
