package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.geom.Rectangle2D;

/** One line of text that appears letter by letter, but keeps its final place from the start. */
final class TypedLine extends A11yComponent {
    private String text;
    private Color color = Theme.CHALK_DIM;
    private double shown = 1;

    TypedLine(String text) {
        super(AccessibleRole.LABEL);
        this.text = text;
        setPreferredSize(new Dimension(200, 32));
        getAccessibleContext().setAccessibleName(text);
    }

    void set(String text, Color color) {
        this.text = text;
        this.color = color;
        getAccessibleContext().setAccessibleName(text);
        repaint();
    }

    /** Shows this much of the text, 0 to 1. */
    void type(double part) {
        shown = part;
        repaint();
    }

    int length() {
        return text.length();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        float size = 15f;
        Font font = Theme.ui(500, size);
        FontMetrics fm = g.getFontMetrics(font);
        // a long message gets smaller letters, it is never cut off
        while (fm.stringWidth(text) > getWidth() - 8 && size > 10f) {
            size -= 0.5f;
            font = Theme.ui(500, size);
            fm = g.getFontMetrics(font);
        }
        int count = (int) Math.round(Anim.clamp01(shown) * text.length());
        float x = (getWidth() - fm.stringWidth(text)) / 2f;
        float y = (getHeight() - fm.getHeight()) / 2f + fm.getAscent();
        g.setFont(font);
        g.setColor(color);
        g.drawString(text.substring(0, count), x, y);
        if (count < text.length() && count > 0) {
            g.setColor(Theme.alpha(Theme.CHALK, 0.8f));
            g.fill(new Rectangle2D.Double(x + fm.stringWidth(text.substring(0, count)) + 2, y - fm.getAscent() + 2, 2,
                    fm.getAscent()));
        }
        g.dispose();
    }
}
