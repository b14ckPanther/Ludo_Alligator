package View.screens;

import View.ui.A11yComponent;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;

/** How many questions are shown, on the right of the counts, with a green note after a save or a delete. */
final class QuestionStatus extends A11yComponent {
    private String text = "";
    private String note = "";

    QuestionStatus() {
        super(AccessibleRole.LABEL);
        setOpaque(false);
        setFocusable(false);
    }

    void say(String text, String note) {
        this.text = text;
        this.note = note;
        getAccessibleContext().setAccessibleName(Words.say(text + note));
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(120, QuestionCount.HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        g.setFont(Theme.ui(600, 13.5f));
        FontMetrics fm = g.getFontMetrics();
        float baseline = (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent());
        String text = Words.say(this.text);
        String all = Text.fit(text + Words.say(note), getWidth() - 2, fm::stringWidth);
        int x = getWidth() - 2 - Words.width(fm, all);
        String first = all.length() >= text.length() ? text : all;
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, first, x, baseline);
        if (all.length() > first.length()) {
            g.setColor(Theme.SUCCESS);
            Words.draw(g, all.substring(first.length()), x + Words.width(fm, first), baseline);
        }
        g.dispose();
    }
}
