package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Sfx;
import View.ui.Skin;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** A free seat on the Setup screen: one big button that adds a player. */
final class SetupJoin extends A11yComponent {
    private final int index;
    /** Called when the button is pressed: the seat takes a player. */
    private final Runnable onJoin;
    private float hover;
    private final Skin free = new Skin();

    SetupJoin(int index, Runnable onJoin) {
        super(AccessibleRole.PUSH_BUTTON);
        this.index = index;
        this.onJoin = onJoin;
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(Words.say("Add player " + (index + 1)));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) t; repaint(); });
            }

            @Override
            public void mouseExited(MouseEvent e) {
                Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) (1 - t); repaint(); });
            }

            @Override
            public void mousePressed(MouseEvent e) {
                join();
            }
        });
        getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "join");
        getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "join");
        getActionMap().put("join", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                join();
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) { repaint(); }

            @Override
            public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    /** Every seat up to this one gets a player; the new player can type a name at once. */
    private void join() {
        hover = 0;
        Sfx.get().play(Sfx.Sound.ENTER, 0.7f, 1f);
        onJoin.run();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        float glow = Math.max(hover, hasFocus() ? 0.7f : 0);
        if (hover == 0 || hover == 1) {
            free.paint(g, getWidth(), getHeight(), String.valueOf(glow), gs -> paintFree(gs, glow));
        } else {
            paintFree(g, glow);
        }
        g.dispose();
    }

    private void paintFree(Graphics2D g, float glow) {
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D card = new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, 26, 26);
        g.setColor(new Color(27, 13, 7, (int) (120 + 50 * glow)));
        g.fill(card);
        g.setColor(Theme.alpha(Theme.CHALK, 0.26f + 0.5f * glow));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{7f, 7f}, 0f));
        g.draw(card);

        // an empty stand waits for a pawn
        double cx = w / 2.0;
        double cy = h * 0.44;
        double rx = Math.min(w * 0.3, 78);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(Theme.alpha(Theme.CHALK, 0.14f + 0.2f * glow));
        g.draw(new Ellipse2D.Double(cx - rx, cy + 34, rx * 2, rx * 0.68));
        g.draw(new Ellipse2D.Double(cx - rx * 0.7, cy + 34 + rx * 0.1, rx * 1.4, rx * 0.48));

        double r = 27 + glow * 3;
        g.setColor(Theme.alpha(Theme.CHALK, 0.10f + 0.16f * glow));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(Theme.alpha(Theme.CHALK, 0.5f + 0.5f * glow));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        Icons.draw(g, Icon.PLUS, cx - 12, cy - 12, 24, Theme.mix(Theme.CHALK_DIM, Theme.CHALK, 0.4f + 0.6f * glow));

        g.setFont(Theme.ui(700, 16f));
        FontMetrics fm = g.getFontMetrics();
        String title = "Add player";
        g.setColor(Theme.mix(Theme.CHALK_DIM, Theme.CHALK, 0.5f + 0.5f * glow));
        Words.draw(g, title, (float) (cx - Words.width(fm, title) / 2.0), (float) (cy + 34 + rx * 0.68 + 30));
        g.setFont(SetupScreen.spaced(Theme.ui(700, 11.5f), 0.12));
        fm = g.getFontMetrics();
        String seatLabel = "SEAT " + (index + 1) + " IS FREE";
        g.setColor(Theme.CHALK_FAINT);
        Words.draw(g, seatLabel, (float) (cx - Words.width(fm, seatLabel) / 2.0), 29);
    }
}
