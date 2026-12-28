package View.game;

import Model.BotStyle;
import Model.Player;
import View.ui.Anim;
import View.ui.BotLook;
import View.ui.DamascusCard;
import View.ui.Icons;
import View.ui.OldLook;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.util.function.Supplier;

/** Shows whose turn it is, with the player's name and color (P-DIC-1). */
final class TurnCard extends JComponent {
    private final Supplier<Player> shown;
    private TurnTimer timer;
    /** The name of the player of the alligator while it is its turn, or null. */
    private String alligator;
    private double flash;
    /** The guardian of a player who has a power, or null in a normal game. */
    private PowerButton power;
    private String hint = "Roll the dice";

    /** The card asks for the player each time it is drawn. */
    TurnCard(Supplier<Player> shown) {
        this.shown = shown;
        setPreferredSize(new Dimension(360, 96));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
    }

    /** The ring of this timer is drawn on the card while it runs. */
    void setTimer(TurnTimer turnTimer) {
        timer = turnTimer;
    }

    /** The game has powers: the guardian stands at the end of the card. */
    void setPower(PowerButton button) {
        power = button;
        add(button);
    }

    @Override
    public void doLayout() {
        if (power != null) {
            int x = Words.rightToLeft() ? 6 : getWidth() - PowerButton.SIZE - 6;
            power.setBounds(x, (getHeight() - PowerButton.SIZE) / 2, PowerButton.SIZE, PowerButton.SIZE);
        }
    }

    /** The room at the end of the card that the clock and the guardian take. */
    private int taken(boolean timed) {
        return (timed ? 66 : 20) + (power != null && power.isVisible() ? PowerButton.SIZE - 8 : 0);
    }

    /** It is the turn of the alligator, or not when the name is null. */
    void setAlligator(String name) {
        alligator = name;
        repaint();
    }

    /** The character of a computer, next to the words "Yellow's turn". */
    private static void paintStyle(Graphics2D g, BotStyle style, double x, double y, double end) {
        Icons.draw(g, BotLook.icon(style), x, y - 12, 15, BotLook.color(style));
        g.setFont(Text.shrink(g, Theme.ui(700, 13.5f), style.displayName(), (float) (end - x - 20)));
        g.setColor(Theme.mix(BotLook.color(style), Color.WHITE, 0.3f));
        Words.draw(g, style.displayName(), x + 20, y);
    }

    /** Short help text under the name of the player. */
    void setHint(String text) {
        hint = text;
        repaint();
    }

    void flash() {
        Anim.run(700, Anim.Ease.OUT_CUBIC, t -> {
            flash = 1 - t;
            repaint();
        });
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        Player p = shown.get();
        Color c = alligator == null ? Theme.player(p.color()) : new Color(0xEB403A);
        boolean timed = timer != null && timer.isShown();
        int w = getWidth();
        int h = getHeight();
        Shape shape = DamascusCard.plate(1, 1, w - 2, h - 2, 14);
        g.setColor(OldLook.or(new Color(6, 23, 27, 160), new Color(27, 13, 6, 190)));
        g.fill(shape);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(c, 0.42f + (float) flash * 0.3f), w, 0, Theme.alpha(c, 0.04f)));
        g.fill(shape);
        g.setColor(OldLook.or(Theme.alpha(c, 0.7f), DamascusCard.BRASS));
        g.setStroke(new BasicStroke(OldLook.on() ? 1.2f : 1.8f));
        g.draw(shape);
        g.setStroke(new BasicStroke(1f));
        if (!OldLook.on()) {
            g.setColor(Theme.alpha(DamascusCard.BRASS, 0.35f));
            g.draw(DamascusCard.plate(5, 5, w - 10, h - 10, 12));
        }

        // the man who plays now; he comes a little closer when his turn starts
        double d = 68;
        double x = 16;
        double y = (h - 56) / 2.0;
        if (alligator == null) {
            DamascusArt.medallion(g, p.color(), x + d / 2, h / 2.0, d / 2 + flash * 4);
        } else {
            HuntArt.medallion(g, x + d / 2, h / 2.0, d / 2 + flash * 4);
        }

        float tx = (float) (x + d + 16);
        g.setFont(Theme.ui(600, 12.5f));
        g.setColor(Theme.alpha(Theme.CHALK, 0.75f));
        String turn = alligator == null ? p.color().displayName() + "'s turn" : "The alligator's turn";
        Words.draw(g, turn, tx, (float) (y + 16));
        if (alligator == null && p.style() != BotStyle.NORMAL) {
            paintStyle(g, p.style(), tx + Words.width(g.getFontMetrics(), turn) + 12, y + 16, w - taken(timed));
        }
        g.setFont(Theme.display(900, 21f));
        g.setColor(Theme.CHALK);
        FontMetrics fm = g.getFontMetrics();
        String name = alligator == null ? p.name() : alligator;
        while (Words.width(fm, name) > w - tx - taken(timed) && name.length() > 3) {
            name = name.substring(0, name.length() - 1);
        }
        Words.drawAsIs(g, name, tx, (float) (y + 40));
        g.setFont(Text.shrink(g, Theme.ui(500, 13.5f), hint, w - tx - (power != null && power.isVisible() ? PowerButton.SIZE + 4 : 8)));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, hint, tx, (float) (y + 60));
        if (timed) {
            timer.paint(g, w + 28 - taken(true), 36, 20);
        }
        g.dispose();
    }
}
