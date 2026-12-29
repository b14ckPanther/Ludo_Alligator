package View.game;

import View.ui.DamascusCard;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** The last game events, newest on top (SRS 3.1.1: log of recent events). */
final class GameLog extends JComponent {
    private final Deque<String> lines = new ArrayDeque<>();
    private final StillFrame still = new StillFrame();

    GameLog() {
        setPreferredSize(new Dimension(360, 200));
    }

    void add(String text) {
        lines.addFirst(text);
        while (lines.size() > 8) {
            lines.removeLast();
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        still.paint(g0, getWidth(), getHeight(), List.copyOf(lines), this::paintLines);
    }

    private void paintLines(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        DamascusCard.quiet(g, w, h);
        g.setFont(Theme.ui(700, 13f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, "Game log", 18, 26);
        g.setFont(Theme.ui(500, 13.5f));
        FontMetrics fm = g.getFontMetrics();
        int y = 50;
        int i = 0;
        for (String line : new ArrayList<>(lines)) {
            if (y > h - 8) {
                break;
            }
            // older lines fade out
            float fade = Math.max(0.25f, 1f - i * 0.16f);
            g.setColor(Theme.alpha(Theme.CHALK_DIM, fade));
            g.fill(DamascusCard.star(21, y - 5, 4));
            String whole = Words.say(line);
            String text = whole;
            while (Words.width(fm, text) > w - 52 && text.length() > 4) {
                text = text.substring(0, text.length() - 2);
            }
            if (!text.equals(whole)) {
                text = text + "...";
            }
            g.setColor(Theme.alpha(Theme.CHALK, fade));
            Words.draw(g, text, 32, y);
            y += fm.getHeight() + 4;
            i++;
        }
        g.dispose();
    }
}
