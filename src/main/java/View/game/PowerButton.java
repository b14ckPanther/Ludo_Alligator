package View.game;

import Model.Power;
import View.ui.A11yComponent;
import View.ui.DamascusCard;
import View.ui.PowerArt;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/** The guardian on the turn card of a player who still has the power. It glows when it can be used now. */
final class PowerButton extends A11yComponent {
    static final int SIZE = 78;
    private static final double R = 27;

    private Power power;
    private boolean ready;
    private boolean hover;

    PowerButton(Runnable onPress) {
        super(AccessibleRole.PUSH_BUTTON);
        setVisible(false);
        setFocusable(false); // Space must roll the dice
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                onPress.run();
            }

            @Override
            public void mouseEntered(MouseEvent e) { hover(true); }

            @Override
            public void mouseExited(MouseEvent e) { hover(false); }
        });
    }

    private void hover(boolean on) {
        hover = on;
        repaint();
    }

    /** @param now the power of the player on the card, or null when there is none to use any more */
    void show(Power now, boolean canUse) {
        if (now != power) {
            power = now;
            setVisible(now != null);
            if (now != null) {
                getAccessibleContext().setAccessibleName(Words.say(now.title()));
                setToolTipText(Words.say(now.text()));
            }
        }
        ready = canUse;
        setCursor(Cursor.getPredefinedCursor(canUse ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    boolean isReady() {
        return ready;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        double x = SIZE / 2.0;
        double y = SIZE / 2.0 - 3;
        if (ready) {
            Color c = Theme.player(power.color());
            float r = SIZE / 2f;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), r, new float[]{0, 0.7f, 1},
                    new Color[]{Theme.alpha(c, 0.9f), Theme.alpha(c, hover ? 0.8f : 0.55f), Theme.alpha(c, 0)}));
            g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        }
        PowerArt.sign(g, power, x, y, R);
        if (ready) {
            RoundRectangle2D key = new RoundRectangle2D.Double(x - 9, y + R - 6, 18, 16, 6, 6);
            g.setColor(new Color(20, 11, 6));
            g.fill(key);
            g.setColor(DamascusCard.BRASS);
            g.setStroke(new BasicStroke(1.2f));
            g.draw(key);
            g.setFont(Theme.ui(800, 11.5f));
            g.setColor(Theme.CHALK);
            g.drawString("P", (float) (x - g.getFontMetrics().stringWidth("P") / 2.0), (float) (y + R + 6));
        } else {
            g.setColor(new Color(16, 9, 5, 110));
            g.fill(new Ellipse2D.Double(x - R, y - R, 2 * R, 2 * R));
        }
        g.dispose();
    }
}
