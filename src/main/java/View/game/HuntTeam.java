package View.game;

import Model.Hunt;
import Model.Piece;
import Model.Player;
import View.ui.DamascusCard;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The team of The Hunt, with a star for every piece that is still on the board. */
final class HuntTeam extends JComponent {
    private final Hunt hunt;
    private final Supplier<Player> shown;
    private final Predicate<Piece> isEaten;

    HuntTeam(Hunt hunt, Supplier<Player> shown, Predicate<Piece> isEaten) {
        this.hunt = hunt;
        this.shown = shown;
        this.isEaten = isEaten;
        Dimension size = new Dimension(360, 44 + hunt.players().size() * 40);
        setPreferredSize(size);
        setMaximumSize(new Dimension(Integer.MAX_VALUE, size.height));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        DamascusCard.quiet(g, w, getHeight());
        g.setFont(Theme.ui(700, 13f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, "Your team", 18, 26);
        g.setFont(Theme.ui(500, 12f));
        String right = "Pieces left";
        Words.draw(g, right, w - 18 - Words.width(g.getFontMetrics(), right), 26);
        int y = 40;
        for (Player p : hunt.players()) {
            boolean current = p == shown.get();
            if (current) {
                g.setColor(Theme.alpha(Theme.player(p.color()), 0.14f));
                g.fill(DamascusCard.plate(8, y + 1, w - 16, 37, 8));
            }
            DamascusArt.medallion(g, p.color(), 28, y + 19.5, 15);
            PieceMark.paint(g, p.color(), 39, y + 30, 6.5);
            boolean out = Hunt.pieces(p).stream().allMatch(isEaten);
            g.setFont(Theme.ui(current ? 700 : 600, 15f));
            g.setColor(out ? Theme.CHALK_FAINT : Theme.CHALK);
            Words.drawAsIs(g, p.name(), 52, y + 25);
            if (p.isComputer()) {
                Icons.draw(g, Icon.BOT, 60 + Words.width(g.getFontMetrics(), p.name()), y + 13, 15, Theme.CHALK_FAINT);
            }
            double x = w - 43;
            for (Piece piece : Hunt.pieces(p)) {
                if (isEaten.test(piece)) {
                    g.setColor(Theme.alpha(DamascusCard.BRASS, 0.55f));
                    g.setStroke(new BasicStroke(1.1f));
                    g.draw(DamascusCard.star(x, y + 20, 6.5));
                } else {
                    g.setColor(Theme.player(p.color()));
                    g.fill(DamascusCard.star(x, y + 20, 8));
                }
                x += 17;
            }
            y += 40;
        }
        g.dispose();
    }
}
