package View.screens;

import Model.BotStyle;
import View.ui.A11yComponent;
import View.ui.BotLook;
import View.ui.DamascusCard;
import View.ui.Icons;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

/** The character of a computer seat. A click, Space or the arrow keys go to the next one. */
final class SetupStyle extends A11yComponent {
    static final int HIGH = 38;

    private final int index;
    private BotStyle style;
    private boolean hover;

    SetupStyle(int index, BotStyle style) {
        super(AccessibleRole.PUSH_BUTTON);
        this.index = index;
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        choose(style);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                step(1);
            }

            @Override
            public void mouseEntered(MouseEvent e) { hover(true); }

            @Override
            public void mouseExited(MouseEvent e) { hover(false); }
        });
        key("SPACE", 1);
        key("ENTER", 1);
        key("RIGHT", 1);
        key("LEFT", -1);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) { repaint(); }

            @Override
            public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    private void key(String name, int by) {
        getInputMap().put(KeyStroke.getKeyStroke(name), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step(by);
            }
        });
    }

    private void hover(boolean on) {
        hover = on;
        repaint();
    }

    BotStyle value() {
        return style;
    }

    void step(int by) {
        choose(style.next(by));
        Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1.1f + style.ordinal() * 0.06f);
    }

    private void choose(BotStyle next) {
        style = next;
        getAccessibleContext().setAccessibleName(Words.say("Character of player " + (index + 1)) + ": "
                + Words.say(style.displayName()));
        setToolTipText(Words.say(style.description()));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        Color color = BotLook.color(style);
        boolean lit = hover || hasFocus();
        g.setColor(new Color(16, 9, 5, 235));
        g.fill(DamascusCard.plate(1, 1, w - 2, HIGH - 2, 8));
        g.setColor(lit ? Theme.mix(color, Color.WHITE, 0.4f) : color);
        g.setStroke(new BasicStroke(lit ? 2.3f : 1.7f));
        g.draw(DamascusCard.plate(1, 1, w - 2, HIGH - 2, 8));

        boolean turned = Words.rightToLeft();
        Icons.draw(g, BotLook.icon(style), turned ? w - 33 : 14, 9.5, 19, color);
        String name = style.displayName();
        g.setFont(Text.shrink(g, Theme.display(900, 16.5f), name, w - 42 - 30));
        g.setColor(Theme.CHALK);
        float x = turned ? w - 42 - Words.width(g.getFontMetrics(), name) : 42;
        Words.draw(g, name, x, 24.5f);

        double tip = turned ? 15 : w - 15;
        double back = turned ? 6 : -6;
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(tip + back, 13);
        arrow.lineTo(tip, 19);
        arrow.lineTo(tip + back, 25);
        g.setColor(DamascusCard.BRASS);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arrow);
        g.dispose();
    }
}
