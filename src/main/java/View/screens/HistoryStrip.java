package View.screens;

import Model.GameRecord;
import Model.PlayerColor;
import View.game.DamascusArt;
import View.ui.DamascusCard;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;

/** Draws one saved game of the history as a strip of glass. */
final class HistoryStrip {
    // rows saved before the DB-2 columns have no player colors, so their places use medal colors
    private static final Color[] PLACE_COLORS = {
        new Color(0xFFC94A), new Color(0xC9D3D6), new Color(0xD08A4E), new Color(0x7E9A98)
    };
    /** The medal of each place: gold, silver, bronze, and a plain one for the last. */
    private static final Color[] MEDALS = {
        new Color(0xFFC94A), new Color(0xD5DEE2), new Color(0xD8925A), new Color(0x5E7A79)
    };
    private static Font badge() {
        return Theme.spaced(Theme.ui(800, 11f), 0.08f);
    }

    private HistoryStrip() { }

    /**
     * One saved game on a strip of glass: when it ended, the level in its
     * color, how long it took, and the places as a podium, 1st with a crown.
     */
    static void paint(Graphics2D g0, GameRecord r, int w, int h, boolean hover, boolean focus) {
        Graphics2D g = (Graphics2D) g0.create();
        Words.turn(g, w);
        Color levelColor = HistoryScreen.levelColor(r.difficulty());
        PlayerColor winner = r.colors().get(0);
        DamascusCard.tile(g, w, h, winner == null ? Theme.GOLD : Theme.player(winner), hover, focus);

        double mid = h / 2.0;
        boolean narrow = w < 980;
        // when: the day big, the time and the game number under it
        double x = 22;
        if (!narrow) {
            // the man who won it; old rows have no colors, so they get a crown
            if (winner != null) {
                DamascusArt.medallion(g, winner, 42, mid, 26);
            } else {
                DamascusCard.seal(g, 42, mid, 26, Theme.GOLD);
                Icons.draw(g, Icon.CROWN, 30, mid - 12, 24, Theme.GOLD);
            }
            x = 82;
        }
        g.setFont(Theme.ui(700, 15f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        Words.draw(g, HistoryScreen.day(r.endedAt()), (float) x, (float) (mid - 4));
        g.setFont(Theme.mono(600, 12f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK_FAINT);
        Words.draw(g, HistoryScreen.TIME.format(r.endedAt()) + "  \u00b7  #" + r.id(), (float) x, (float) (mid + 4 + fm.getAscent()));
        x += narrow ? 140 : 160;

        // the level badge in the level's color
        String levelName = r.difficulty().displayName().toUpperCase(Locale.ROOT);
        g.setFont(badge());
        fm = g.getFontMetrics();
        double badgeW = 72;
        RoundRectangle2D badge = new RoundRectangle2D.Double(x, mid - 12, badgeW, 24, 24, 24);
        g.setColor(Theme.alpha(levelColor, 0.20f));
        g.fill(badge);
        g.setColor(Theme.alpha(levelColor, 0.55f));
        g.setStroke(new BasicStroke(1f));
        g.draw(badge);
        g.setColor(Theme.mix(levelColor, Color.WHITE, 0.45f));
        Words.draw(g, levelName, (float) (x + (badgeW - Words.width(fm, levelName)) / 2.0), middle(fm, mid));
        x += badgeW + 16;

        // the length, with a clock
        Icons.draw(g, Icon.CLOCK, x, mid - 8, 16, Theme.CHALK_DIM);
        g.setFont(Theme.mono(700, 14f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        String length = Theme.formatDuration(r.durationSeconds());
        Words.draw(g, length, (float) (x + 22), middle(fm, mid));
        x += 22 + Words.width(fm, "0:00:00") + 12;
        g.setColor(Theme.alpha(Color.WHITE, 0.10f));
        g.draw(new Line2D.Double(x, 16, x, h - 16));
        x += 16;

        // the podium: one chip per place
        int n = r.places().size();
        double gap = 8;
        double room = w - 14 - x;
        double chipW = Math.min(214, (room - gap * (n - 1)) / n);
        for (int i = 0; i < n; i++) {
            paintChip(g, r, i, x, mid, chipW);
            x += chipW + gap;
        }
        g.dispose();
    }

    /** One place: the medal with the place (a crown for 1st), the player's color, the name, and a robot for the computer. */
    private static void paintChip(Graphics2D g, GameRecord r, int i, double x, double mid, double chipW) {
        double chipH = 40;
        Color medal = MEDALS[i];
        Color color = placeColor(r, i);
        Shape chip = DamascusCard.plate(x, mid - chipH / 2, chipW, chipH, 8);
        g.setColor(i == 0 ? Theme.alpha(medal, 0.14f) : Theme.alpha(Color.WHITE, 0.04f));
        g.fill(chip);
        g.setColor(i == 0 ? Theme.alpha(medal, 0.50f) : Theme.alpha(Color.WHITE, 0.10f));
        g.setStroke(new BasicStroke(1f));
        g.draw(chip);

        double m = 28;
        double mx = x + 6;
        double my = mid - m / 2;
        g.setColor(i == 3 ? Theme.alpha(medal, 0.6f) : medal);
        g.fill(DamascusCard.star(mx + m / 2, mid, m / 2 + 2));
        Color ink = new Color(0x1B1A12);
        if (i == 0) {
            Icons.draw(g, Icon.CROWN, mx + 6.5, my + 6.5, 15, ink);
        } else {
            g.setFont(Theme.display(800, 12f));
            FontMetrics fm = g.getFontMetrics();
            String place = String.valueOf(i + 1);
            g.setColor(i == 3 ? Theme.CHALK : ink);
            Words.draw(g, place, (float) (mx + (m - Words.width(fm, place)) / 2.0), middle(fm, mid));
        }

        double x2 = mx + m + 9;
        if (chipW < 160) {
            // little room: the player's color goes around the medal, so the name keeps its room
            g.setColor(color);
            g.setStroke(new BasicStroke(2.2f));
            g.draw(new Ellipse2D.Double(mx - 1.5, my - 1.5, m + 3, m + 3));
            g.setStroke(new BasicStroke(1f));
            x2 -= 2;
        } else {
            double dot = 9;
            g.setColor(color);
            g.fill(new Ellipse2D.Double(x2, mid - dot / 2, dot, dot));
            x2 += dot + 7;
        }
        boolean computer = r.computers().get(i);
        double end = x + chipW - 12 - (computer ? 20 : 0);
        g.setFont(Theme.ui(i == 0 ? 700 : 600, 14f));
        FontMetrics fm = g.getFontMetrics();
        String name = Text.fit(r.places().get(i), (int) Math.max(0, end - x2), fm::stringWidth);
        g.setColor(i == 0 ? Theme.CHALK : Theme.alpha(Theme.CHALK, 0.88f));
        Words.drawAsIs(g, name, (float) x2, middle(fm, mid));
        if (computer) {
            // DB-2: this place was played by the computer
            Icons.draw(g, Icon.BOT, x2 + Words.width(fm, name) + 6, mid - 8, 16, Theme.CHALK_DIM);
        }
    }

    private static Color placeColor(GameRecord r, int i) {
        PlayerColor c = r.colors().get(i);
        return c != null ? Theme.player(c) : PLACE_COLORS[i];
    }

    /** The baseline that puts a line of text round this height. */
    static float middle(FontMetrics fm, double center) {
        return (float) (center - fm.getHeight() / 2.0 + fm.getAscent());
    }
}
