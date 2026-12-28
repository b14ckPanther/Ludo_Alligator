package View.game;

import View.ui.DamascusCard;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Beside the board, while the X-ray is on: the calls in the order in which they ran. Code is written from left to right in every language. */
final class XrayList extends JComponent {
    private final Xray xray;
    private int seen = -1;

    XrayList(Xray xray) {
        this.xray = xray;
    }

    /** Draws again when a row was added; called by the clock of the board. */
    void update() {
        int now = xray.rows().hashCode();
        if (now != seen) {
            seen = now;
            repaint();
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        DamascusCard.quiet(g, getWidth(), getHeight());
        g.setFont(Theme.ui(700, 13.5f));
        g.setColor(Theme.CHALK);
        Words.draw(g, "What just ran", 18, 27);
        g.dispose();
        Graphics2D code = Theme.quality(g0);
        int y = 52;
        for (Xray.Row row : xray.rows()) {
            if (y > getHeight() - 8) {
                break;
            }
            code.setFont(Theme.mono(700, 13f));
            code.setColor(Theme.GOLD);
            code.drawString(String.valueOf(row.number()), 18, y);
            code.setFont(Theme.mono(500, 13f));
            code.setColor(Xray.color(row.event()));
            code.drawString(row.text(), 42, y);
            y += 21;
        }
        code.dispose();
    }
}
