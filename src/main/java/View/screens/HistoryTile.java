package View.screens;

import Model.PlayerColor;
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
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.geom.Ellipse2D;
import java.util.Locale;
import java.util.function.LongFunction;

/**
 * One number on a small glass tile, with an icon in a ring of its color.
 * The number counts up from 0 when it changes.
 */
final class HistoryTile extends A11yComponent {
    static final int HEIGHT = 86;
    private static Font smallCaps() {
        return Theme.spaced(Theme.ui(700, 11.5f), 0.06f);
    }
    private final String label;
    private final Icon icon;
    private final Color accent;
    private long value = -1;
    private LongFunction<String> format = String::valueOf;
    /** For "most wins": the name and the color of the player. */
    private String name;
    private Color nameColor;
    private double progress = 1;

    HistoryTile(String label, Icon icon, Color accent) {
        super(AccessibleRole.LABEL);
        this.label = label;
        this.icon = icon;
        this.accent = accent;
        setOpaque(false);
        setFocusable(false);
    }

    /** A number; -1 shows a dash. */
    void set(long value, LongFunction<String> format, String name) {
        this.value = value;
        this.format = format;
        this.name = name;
        this.nameColor = null;
        named();
    }

    /** The player with the most wins, in their color, with the number of wins. */
    void setName(String name, PlayerColor color, int wins) {
        this.value = wins;
        this.format = n -> HistoryScreen.count(n) + (n == 1 ? " win" : " wins");
        this.name = name;
        this.nameColor = color == null ? Theme.GOLD : Theme.player(color);
        named();
    }

    private void named() {
        String words = label.charAt(0) + label.substring(1).toLowerCase(Locale.ROOT);
        getAccessibleContext().setAccessibleName(Words.say(words) + ": " + finalText());
        repaint();
    }

    String finalText() {
        if (value < 0) {
            return "-";
        }
        return name == null ? Words.say(format.apply(value)) : name + ", " + Words.say(format.apply(value));
    }

    void progress(double t) {
        if (t != progress) {
            progress = t;
            repaint();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(180, HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        DamascusCard.tile(g, w, h, accent, false, false);

        double ring = 44;
        double rx = 14;
        double ry = (h - ring) / 2.0;
        // the icon on a star of brass
        g.setColor(new Color(0x1B0E07));
        g.fill(DamascusCard.star(rx + ring / 2, h / 2.0, ring / 2 + 3));
        g.setColor(DamascusCard.BRASS);
        g.setStroke(new BasicStroke(1.4f));
        g.draw(DamascusCard.star(rx + ring / 2, h / 2.0, ring / 2 + 1));
        Icons.draw(g, icon, rx + ring / 2 - 10, ry + ring / 2 - 10, 20, accent);

        double x = rx + ring + 14;
        int room = (int) (w - x - 14);
        g.setFont(smallCaps());
        FontMetrics small = g.getFontMetrics();
        g.setColor(Theme.CHALK_FAINT);
        Words.draw(g, Text.fit(Words.say(label), room, small::stringWidth), (float) x, (float) (h / 2.0 - 12));

        long now = value < 0 ? -1 : Math.round(value * progress);
        double base = h / 2.0 + 18;
        if (name == null) {
            g.setFont(Theme.display(800, 22f));
            FontMetrics big = g.getFontMetrics();
            g.setColor(Theme.CHALK);
            String text = now < 0 ? "-" : format.apply(now);
            Words.draw(g, Text.fit(Words.say(text), room, big::stringWidth), (float) x, (float) base);
        } else {
            paintName(g, x, base, now);
        }
        g.dispose();
    }

    /** The color dot, the name, and the number of wins after it. */
    private void paintName(Graphics2D g, double x, double base, long now) {
        int w = getWidth();
        double dot = 10;
        g.setColor(nameColor);
        g.fill(new Ellipse2D.Double(x, base - 8 - dot / 2, dot, dot));
        g.setColor(Theme.alpha(Color.WHITE, 0.5f));
        g.draw(new Ellipse2D.Double(x, base - 8 - dot / 2, dot, dot));
        double nx = x + dot + 8;
        String wins = format.apply(now);
        g.setFont(Theme.ui(600, 13f));
        FontMetrics wfm = g.getFontMetrics();
        g.setFont(Theme.display(800, 18f));
        FontMetrics big = g.getFontMetrics();
        if (Words.width(big, name) + 8 + Words.width(wfm, wins) > w - nx - 14) {
            wins = HistoryScreen.count(now); // the name first: only the number when room is short
        }
        int winsW = Words.width(wfm, wins);
        String shownName = Text.fit(name, (int) Math.max(20, w - nx - 14 - winsW - 8), big::stringWidth);
        g.setColor(Theme.CHALK);
        Words.drawAsIs(g, shownName, (float) nx, (float) base - 2);
        g.setFont(Theme.ui(600, 13f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, wins, (float) (nx + Words.width(big, shownName) + 8), (float) base - 2);
    }
}
