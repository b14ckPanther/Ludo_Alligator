package View.game;

import Model.Hunt;
import Model.HuntStage;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/** The life of the alligator: one part of the bar for every hit it can still take. */
final class HuntBar extends JComponent {
    private final int full;
    private final String name;
    private int life;
    private int lost;
    private double fading;

    HuntBar(Hunt hunt) {
        full = hunt.fullLife();
        life = hunt.life();
        name = hunt.alligator() == null ? null : hunt.alligator().name();
        setPreferredSize(new Dimension(360, 82));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
    }

    void show(int now) {
        lost = life - now;
        life = now;
        Anim.run(700, Anim.Ease.OUT_CUBIC, t -> {
            fading = 1 - t;
            repaint();
        });
    }

    private static String mood(HuntStage stage) {
        return switch (stage) {
            case CALM -> "Calm";
            case WOUNDED -> "Wounded";
            case FURIOUS -> "Furious";
        };
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        DamascusCard.quiet(g, w, getHeight());
        g.setFont(Theme.display(900, 17f));
        g.setColor(Theme.CHALK);
        if (name == null) {
            Words.draw(g, "The alligator", 18, 30);
        } else {
            Words.drawAsIs(g, name, 18, 30);
        }
        String right = life == 0 ? "Beaten" : Words.say(mood(HuntStage.of(life, full))) + "  " + life + "/" + full;
        g.setFont(Theme.ui(700, 14f));
        g.setColor(Theme.GOLD);
        Words.draw(g, right, w - 18 - Words.width(g.getFontMetrics(), right), 30);
        double gap = 4;
        double one = (w - 36 - gap * (full - 1)) / full;
        for (int i = 0; i < full; i++) {
            RoundRectangle2D part = new RoundRectangle2D.Double(18 + i * (one + gap), 44, one, 18, 6, 6);
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(part);
            if (i < life) {
                g.setColor(new Color(0xE0382C));
                g.fill(part);
            } else if (i < life + lost && fading > 0) {
                g.setColor(Theme.alpha(Color.WHITE, (float) fading));
                g.fill(part);
            }
        }
        g.dispose();
    }
}
