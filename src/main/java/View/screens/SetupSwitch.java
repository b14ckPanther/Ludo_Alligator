package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** A switch over the players for something extra, as the powers or Blitz. It is off unless somebody turns it on. */
final class SetupSwitch extends A11yComponent {
    private static final int HIGH = 42;
    private static final Font FONT = Theme.display(900, 16.5f);

    private final String title;
    private final Runnable onChange;
    private boolean on;
    private boolean hover;
    private double slide;

    /** @param about what on and off mean, shown when the mouse rests on it */
    SetupSwitch(String title, String about, boolean on, Runnable onChange) {
        super(AccessibleRole.TOGGLE_BUTTON);
        this.title = title;
        this.on = on;
        this.onChange = onChange;
        slide = on ? 1 : 0;
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension((int) Words.width(getFontMetrics(FONT), title) + 96, HIGH));
        setToolTipText(Words.say(about));
        name();
        for (String key : new String[]{"SPACE", "ENTER"}) {
            getInputMap().put(KeyStroke.getKeyStroke(key), "turn");
        }
        getActionMap().put("turn", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                turn();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                turn();
            }

            @Override
            public void mouseEntered(MouseEvent e) { hover(true); }

            @Override
            public void mouseExited(MouseEvent e) { hover(false); }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) { repaint(); }

            @Override
            public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    private void hover(boolean now) {
        hover = now;
        repaint();
    }

    private void name() {
        getAccessibleContext().setAccessibleName(Words.say(title) + ": " + Words.say(on ? "On" : "Off"));
    }

    boolean isOn() {
        return on;
    }

    /** Turns it off without a sound, because something else was chosen that doesn't go with it. */
    void off() {
        if (on) {
            on = false;
            slide = 0;
            name();
            repaint();
            onChange.run();
        }
    }

    void turn() {
        on = !on;
        name();
        Sfx.get().play(Sfx.Sound.CLICK, 0.7f, on ? 1.25f : 1f);
        double from = slide;
        double to = on ? 1 : 0;
        Anim.run(180, Anim.Ease.OUT_CUBIC, t -> {
            slide = from + (to - from) * t;
            repaint();
        });
        onChange.run();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        boolean lit = hover || hasFocus();
        g.setColor(new Color(27, 13, 6, 200));
        g.fill(DamascusCard.plate(1, 1, w - 2, h - 2, 10));
        g.setColor(lit ? Theme.mix(DamascusCard.BRASS, Color.WHITE, 0.3f) : DamascusCard.BRASS);
        g.setStroke(new BasicStroke(lit ? 2.2f : 1.5f));
        g.draw(DamascusCard.plate(1, 1, w - 2, h - 2, 10));
        g.setFont(FONT);
        g.setColor(Theme.CHALK);
        Words.draw(g, title, 18, h / 2f + 6);
        double x = w - 60;
        double y = h / 2.0 - 11;
        g.setColor(Theme.mix(new Color(0x4A3322), new Color(0xDDA63A), (float) slide));
        g.fill(new RoundRectangle2D.Double(x, y, 44, 22, 22, 22));
        g.setColor(Theme.mix(new Color(0xCDBFA8), new Color(0x2A1508), (float) slide));
        g.fill(new Ellipse2D.Double(x + 2.5 + 22 * slide, y + 2.5, 17, 17));
        g.dispose();
    }
}
