package View.screens;

import View.ui.A11yComponent;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The help line under an admin card: a dark pill with an icon. Every second
 * part of its text is shown stronger, in the font for numbers.
 */
final class HintPill extends A11yComponent {
    private static final int HEIGHT = 34;
    private final Icon icon;
    private final String[] parts;

    HintPill(Icon icon, String... parts) {
        super(AccessibleRole.LABEL);
        this.icon = icon;
        this.parts = parts.clone();
        for (int i = 0; i < parts.length; i++) {
            this.parts[i] = Words.say(parts[i]);
        }
        setOpaque(false);
        setFocusable(false);
        getAccessibleContext().setAccessibleName(String.join("", this.parts));
    }

    /** Changes one part of the text, for example the time that is left. */
    void setPart(int index, String text) {
        if (!parts[index].equals(text)) {
            boolean sameLength = parts[index].length() == text.length();
            parts[index] = text;
            getAccessibleContext().setAccessibleName(Words.say(String.join("", parts)));
            if (!sameLength) {
                revalidate();
            }
            repaint();
        }
    }

    private Font font(int part) {
        return part % 2 == 1 ? Theme.mono(700, 12.5f) : Theme.ui(500, 13.5f);
    }

    @Override
    public Dimension getPreferredSize() {
        int w = 16 + 16 + 9 + 18;
        for (int i = 0; i < parts.length; i++) {
            w += Words.width(getFontMetrics(font(i)), parts[i]);
        }
        return new Dimension(w, HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D pill = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, h, h);
        g.setColor(new Color(18, 8, 3, 150));
        g.fill(pill);
        g.setColor(Theme.LINE);
        g.draw(pill);
        Icons.draw(g, icon, 16, (h - 15) / 2.0, 15, Theme.GOLD);
        double x = 16 + 16 + 9;
        FontMetrics base = getFontMetrics(font(0));
        float baseline = (float) ((h - base.getHeight()) / 2.0 + base.getAscent());
        for (int i = 0; i < parts.length; i++) {
            g.setFont(font(i));
            g.setColor(i % 2 == 1 ? Theme.CHALK : Theme.CHALK_DIM);
            Words.draw(g, parts[i], (float) x, baseline);
            x += Words.width(g.getFontMetrics(), parts[i]);
        }
        g.dispose();
    }
}
