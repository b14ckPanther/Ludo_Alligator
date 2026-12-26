package View.screens;

import Model.Question;
import Model.QuestionLevel;
import View.ui.A11yComponent;
import View.ui.DamascusCard;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.util.List;

/** One number on top: all questions (level null), or the questions of one level. */
final class QuestionCount extends A11yComponent {
    static final int HEIGHT = 34;
    private final String label;
    private final QuestionLevel level;
    private final Color color;
    private int value;

    QuestionCount(String label, QuestionLevel level, Color color) {
        super(AccessibleRole.LABEL);
        this.label = label;
        this.level = level;
        this.color = color;
        setOpaque(false);
        setFocusable(false);
    }

    /** Counts again, after a delete. */
    void update(List<Question> questions) {
        int before = value;
        value = (int) questions.stream().filter(q -> level == null || q.level() == level).count();
        getAccessibleContext().setAccessibleName(Words.say(label + ": " + value));
        if (String.valueOf(before).length() != String.valueOf(value).length()) {
            revalidate();
        }
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        int labelW = Words.width(getFontMetrics(Theme.ui(600, 13f)), label);
        int valueW = Words.width(getFontMetrics(Theme.display(700, 13f)), String.valueOf(value));
        return new Dimension(14 + 8 + 8 + labelW + 8 + valueW + 14, HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        Shape pill = DamascusCard.plate(0.5, 0.5, w - 1, h - 1, 8);
        g.setColor(new Color(13, 6, 2, 100));
        g.fill(pill);
        g.setColor(Theme.alpha(DamascusCard.BRASS, 0.42f));
        g.draw(pill);
        g.setColor(color);
        g.fill(new Ellipse2D.Double(14, (h - 8) / 2.0, 8, 8));
        g.setFont(Theme.ui(600, 13f));
        FontMetrics fm = g.getFontMetrics();
        float baseline = (float) ((h - fm.getHeight()) / 2.0 + fm.getAscent());
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, label, 30f, baseline);
        int x = 30 + Words.width(fm, label) + 8;
        g.setFont(Theme.display(700, 13f));
        FontMetrics big = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        Words.draw(g, String.valueOf(value), (float) x, (float) ((h - big.getHeight()) / 2.0 + big.getAscent()));
        g.dispose();
    }
}
