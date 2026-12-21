package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The line left of Start on the Setup screen: who plays on which board,
 * or what is wrong with the setup.
 */
final class SetupStatus extends A11yComponent {
    private final SetupScreen screen;
    private String problem;
    private double shake = 1;

    SetupStatus(SetupScreen screen) {
        super(AccessibleRole.LABEL);
        this.screen = screen;
        setPreferredSize(new Dimension(300, 60));
    }

    void fail(String message) {
        problem = message;
        getAccessibleContext().setAccessibleName(message);
        Anim.run(420, Anim.Ease.LINEAR, t -> {
            shake = t;
            repaint();
        });
    }

    void clear() {
        problem = null;
        repaint();
    }

    private String summary() {
        int players = screen.playerCount();
        int computers = 0;
        for (int i = 0; i < players; i++) {
            if (screen.seats().get(i).who.value()) {
                computers++;
            }
        }
        int people = players - computers;
        String who = computers == 0 ? players + " players"
                : people == 0 ? players + " computers, you watch"
                : people + (people == 1 ? " person" : " people") + " and " + computers
                    + (computers == 1 ? " computer" : " computers");
        return who + "   \u00B7   " + screen.difficulty().displayName() + " board";
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int h = getHeight();
        if (problem == null) {
            String text = summary();
            getAccessibleContext().setAccessibleName(text);
            g.setFont(Theme.ui(600, 15f));
            FontMetrics fm = g.getFontMetrics();
            Icons.draw(g, Icon.FLAG, 2, (h - 18) / 2.0, 18, Theme.CHALK_DIM);
            g.setColor(Theme.CHALK_DIM);
            g.drawString(text, 30, (h - fm.getHeight()) / 2f + fm.getAscent());
        } else {
            // the problem, on a red plate that shakes once
            g.setFont(Theme.ui(700, 15f));
            FontMetrics fm = g.getFontMetrics();
            double dx = shake < 1 ? Math.sin(shake * Math.PI * 6) * (1 - shake) * 8 : 0;
            double w = Math.min(getWidth() - 10, fm.stringWidth(problem) + 60);
            RoundRectangle2D plate = new RoundRectangle2D.Double(1 + dx, (h - 42) / 2.0, w, 42, 42, 42);
            g.setColor(new Color(60, 12, 16, 215));
            g.fill(plate);
            g.setColor(Theme.DANGER);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(plate);
            g.fill(new Ellipse2D.Double(11 + dx, (h - 22) / 2.0, 22, 22));
            g.setColor(new Color(60, 12, 16));
            g.setFont(Theme.display(900, 13f));
            FontMetrics bang = g.getFontMetrics();
            g.drawString("!", (float) (22 + dx - bang.stringWidth("!") / 2.0), (h - bang.getHeight()) / 2f + bang.getAscent());
            g.setFont(Theme.ui(700, 15f));
            g.setColor(new Color(0xFFD9D9));
            g.drawString(problem, (float) (42 + dx), (h - fm.getHeight()) / 2f + fm.getAscent());
        }
        g.dispose();
    }
}
