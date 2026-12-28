package View.screens;

import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.geom.Ellipse2D;

/** Shown in place of the rows when no question matches the search. */
final class NoQuestions extends JPanel {
    /** @param onClear empties the search and the filter */
    NoQuestions(Runnable onClear) {
        super(null);
        setOpaque(false);
        getAccessibleContext().setAccessibleName(Words.say("No question matches. Try other words or another level."));
        GameButton clear = new GameButton("Clear the search", Icon.CLOSE, GameButton.Variant.SECONDARY)
                .size(38, 13.5f).onClick(onClear);
        add(clear);
    }

    @Override
    public void doLayout() {
        Dimension d = getComponent(0).getPreferredSize();
        getComponent(0).setBounds((getWidth() - d.width) / 2, 168, d.width, d.height);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 230);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        double cx = getWidth() / 2.0;
        g.setColor(Theme.alpha(Color.WHITE, 0.06f));
        g.fill(new Ellipse2D.Double(cx - 34, 26, 68, 68));
        g.setColor(Theme.alpha(Color.WHITE, 0.12f));
        g.draw(new Ellipse2D.Double(cx - 34, 26, 68, 68));
        Icons.draw(g, Icon.SEARCH, cx - 14, 46, 28, Theme.CHALK_DIM);
        g.setFont(Theme.ui(700, 17f));
        g.setColor(Theme.CHALK);
        String title = "No question matches";
        Words.draw(g, title, (float) (cx - Words.width(g.getFontMetrics(), title) / 2.0), 124f);
        g.setFont(Theme.ui(500, 14.5f));
        g.setColor(Theme.CHALK_DIM);
        String hint = "Try other words or another level.";
        Words.draw(g, hint, (float) (cx - Words.width(g.getFontMetrics(), hint) / 2.0), 148f);
        g.dispose();
    }
}
