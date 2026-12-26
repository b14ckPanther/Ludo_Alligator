package View.screens;

import View.ui.A11yComponent;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;

/** How many games are shown, over the list, and the order on the right. */
final class HistoryStatusLine extends A11yComponent {
    private String text = "";

    HistoryStatusLine() {
        super(AccessibleRole.LABEL);
        setOpaque(false);
        setFocusable(false);
    }

    void say(String text) {
        this.text = text;
        getAccessibleContext().setAccessibleName(Words.say(text));
        repaint();
    }

    String text() {
        return text;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 26);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int h = getHeight();
        g.setFont(Theme.ui(600, 13.5f));
        FontMetrics fm = g.getFontMetrics();
        String order = "Newest first";
        int orderW = Words.width(fm, order);
        g.setColor(Theme.CHALK);
        Words.draw(g, Text.fit(Words.say(text), getWidth() - orderW - 40, fm::stringWidth), 2f, HistoryStrip.middle(fm, h / 2.0));
        g.setColor(Theme.CHALK_FAINT);
        Words.draw(g, order, getWidth() - 2 - orderW, HistoryStrip.middle(fm, h / 2.0));
        Icons.draw(g, Icon.ARROW, getWidth() - orderW - 22, h / 2.0 - 7, 14, Theme.CHALK_FAINT);
        g.dispose();
    }
}
