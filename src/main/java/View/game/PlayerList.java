package View.game;

import Model.Player;
import Model.Game;
import View.ui.DamascusCard;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.OldLook;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** List of the players in turn order. The current one is highlighted. */
final class PlayerList extends JComponent {
    private final Game game;
    private final Supplier<Player> shown;
    private final StillFrame still = new StillFrame();

    /** The list asks for the player whose turn is shown each time it is drawn. */
    PlayerList(Game game, Supplier<Player> shown) {
        this.game = game;
        this.shown = shown;
        int rows = game.players().size();
        Dimension d = new Dimension(360, 40 + rows * 40);
        setPreferredSize(d);
        setMaximumSize(new Dimension(Integer.MAX_VALUE, d.height));
    }

    /** In turn order, and with teams the partners stand together. */
    private List<Player> inOrder() {
        List<Player> all = game.players();
        return game.teams().areOn() ? List.of(all.get(0), all.get(2), all.get(1), all.get(3)) : all;
    }

    /** A golden bond from one partner to the other, and a thin line between the teams. */
    private static void paintTeam(Graphics2D g, int y, int w, int row) {
        if (row % 2 == 0) {
            g.setColor(Manga.GOLD);
            g.setStroke(new BasicStroke(3f));
            g.draw(new Line2D.Double(28, y + 34, 28, y + 46));
        }
        if (row == 2) {
            g.setColor(Theme.alpha(DamascusCard.BRASS, 0.5f));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Line2D.Double(16, y - 0.5, w - 16, y - 0.5));
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        List<Object> now = new ArrayList<>(List.of(shown.get().color(), game.teams().areOn()));
        for (Player p : inOrder()) {
            now.add(List.of(p.color(), p.name(), p.isComputer(), p.hasFinished(), p.rank(), game.finishedCount(p)));
        }
        still.paint(g0, getWidth(), getHeight(), now, this::paintPlayers);
    }

    private void paintPlayers(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        DamascusCard.quiet(g, w, getHeight());
        g.setFont(Theme.ui(700, 13f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, "Players", 18, 26);
        g.setFont(Theme.ui(500, 12f));
        String right = "Pieces home";
        Words.draw(g, right, w - 18 - Words.width(g.getFontMetrics(), right), 26);

        int y = 40;
        for (Player p : inOrder()) {
            if (game.teams().areOn()) {
                paintTeam(g, y, w, (y - 40) / 40);
            }
            paintRow(g, p, y, w);
            y += 40;
        }
        g.dispose();
    }

    private void paintRow(Graphics2D g, Player p, int y, int w) {
        boolean current = p == shown.get();
        if (current) {
            g.setColor(Theme.alpha(Theme.player(p.color()), 0.14f));
            g.fill(DamascusCard.plate(8, y + 1, w - 16, 37, 8));
        }
        DamascusArt.medallion(g, p.color(), 28, y + 19.5, 15);
        if (!OldLook.on()) {
            PieceMark.paint(g, p.color(), 39, y + 30, 6.5); // the sign on the pieces of this player
        }
        if (current && !OldLook.on()) {
            g.setColor(Theme.player(p.color()));
            g.fill(new RoundRectangle2D.Double(8, y + 10, 3, 19, 3, 3));
        }
        if (!OldLook.on()) {
            paintWay(g, p, y, w);
        }
        g.setFont(Theme.ui(current ? 700 : 600, 15f));
        g.setColor(p.hasFinished() ? Theme.CHALK_DIM : Theme.CHALK);
        Words.drawAsIs(g, p.name(), 52, y + 23);
        if (p.isComputer()) {
            // computer players get a small robot after the name (US-19)
            double bx = 52 + Words.width(g.getFontMetrics(), p.name()) + 8;
            Icons.draw(g, Icon.BOT, bx, y + 11, 15, Theme.CHALK_FAINT);
        }
        if (p.hasFinished()) {
            g.setFont(Theme.display(900, 13f));
            g.setColor(Theme.GOLD);
            Words.draw(g, "#" + p.rank(), w - 120, y + 24);
        }
        paintHome(g, p, y, w);
    }

    /** A star for every piece: full when it is home. */
    private void paintHome(Graphics2D g, Player p, int y, int w) {
        long home = game.finishedCount(p);
        for (int i = 0; i < game.piecesEach(); i++) {
            double dotX = w - 26 - (game.piecesEach() - 1 - i) * 17;
            if (i < home) {
                g.setColor(Theme.player(p.color()));
                g.fill(DamascusCard.star(dotX, y + 18, 8));
            } else {
                g.setColor(Theme.alpha(DamascusCard.BRASS, 0.55f));
                g.setStroke(new BasicStroke(1.1f));
                g.draw(DamascusCard.star(dotX, y + 18, 6.5));
            }
        }
    }

    /** How far the player is: one part of the bar for every piece that is home. */
    private void paintWay(Graphics2D g, Player p, int y, int w) {
        double barW = w - 52 - 112;
        long done = game.finishedCount(p);
        g.setColor(new Color(255, 255, 255, 18));
        g.fill(new RoundRectangle2D.Double(52, y + 31, barW, 3, 3, 3));
        if (done > 0) {
            g.setPaint(new GradientPaint(52, 0, Theme.playerDeep(p.color()), (float) (52 + barW), 0,
                    Theme.mix(Theme.player(p.color()), Color.WHITE, 0.3f)));
            g.fill(new RoundRectangle2D.Double(52, y + 31, barW * done / game.piecesEach(), 3, 3, 3));
        }
    }
}
