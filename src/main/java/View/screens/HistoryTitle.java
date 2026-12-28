package View.screens;

import View.ui.A11yComponent;
import View.ui.DamascusCard;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;

/** The title of the card, with the history icon in a glass ring. */
final class HistoryTitle extends A11yComponent {
    HistoryTitle() {
        super(AccessibleRole.LABEL);
        setOpaque(false);
        setFocusable(false);
        getAccessibleContext().setAccessibleName(Words.say("Game history"));
        getAccessibleContext().setAccessibleDescription(Words.say("Every finished game, newest first."));
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(300, 52);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int h = getHeight();
        double r = 22;
        double cy = h / 2.0;
        g.setColor(new Color(0x1B0E07));
        g.fill(DamascusCard.star(r, cy, r + 3));
        g.setColor(DamascusCard.BRASS);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(DamascusCard.star(r, cy, r + 1));
        Icons.draw(g, Icon.HISTORY, r - 11, cy - 11, 22, Theme.GOLD);

        double x = r * 2 + 14;
        g.setFont(Theme.display(900, 27f));
        g.setColor(new Color(0xF3D08A));
        Words.draw(g, "Game history", (float) x, (float) (cy - 3));
        g.setFont(Theme.ui(500, 13.5f));
        FontMetrics small = g.getFontMetrics();
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, Text.fit(Words.say("Every finished game, newest first."), (int) (getWidth() - x), small::stringWidth),
                (float) x, (float) (cy + 3 + small.getAscent()));
        g.dispose();
    }
}
