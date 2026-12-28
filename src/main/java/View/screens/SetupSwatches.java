package View.screens;

import Model.PlayerColor;
import View.ui.A11yComponent;
import View.ui.Skin;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The four colors a seat on the Setup screen can pick from.
 * Colors of other players are faded and crossed out.
 */
final class SetupSwatches extends A11yComponent {
    private static final int DOT = 20;
    private static final int GAP = 14;
    /** The seat these colors belong to. */
    private final SetupSeat seat;
    private boolean error;
    private final Skin skin = new Skin();

    SetupSwatches(SetupSeat seat) {
        super(AccessibleRole.COMBO_BOX);
        this.seat = seat;
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(Words.say("Color of player " + (seat.index + 1)));
        setToolTipText(Words.say(""));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                PlayerColor c = at(e.getX());
                if (c != null) {
                    seat.pick(c);
                }
            }
        });
        getInputMap().put(KeyStroke.getKeyStroke("LEFT"), "before");
        getInputMap().put(KeyStroke.getKeyStroke("RIGHT"), "after");
        getActionMap().put("before", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step(-1);
            }
        });
        getActionMap().put("after", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step(1);
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) { repaint(); }

            @Override
            public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    private double first() {
        PlayerColor[] all = PlayerColor.values();
        return (getWidth() - (all.length * DOT + (all.length - 1) * GAP)) / 2.0;
    }

    /** The color under this x, or null between and beside the dots. */
    private PlayerColor at(int x) {
        int i = (int) Math.floor((x - first() + GAP / 2.0) / (DOT + GAP));
        return i >= 0 && i < PlayerColor.values().length ? PlayerColor.values()[i] : null;
    }

    /** The arrow keys go to the next color that no other player has. */
    private void step(int by) {
        PlayerColor[] all = PlayerColor.values();
        for (int k = 1; k < all.length; k++) {
            PlayerColor c = all[Math.floorMod(seat.color.ordinal() + by * k, all.length)];
            if (!seat.takenByOther(c)) {
                seat.pick(c);
                return;
            }
        }
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        PlayerColor c = at(e.getX());
        if (c == null) {
            return null;
        }
        return seat.takenByOther(c) ? c.displayName() + " is taken" : c.displayName();
    }

    void flagError(boolean value) {
        error = value;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        PlayerColor color = seat.color;
        getAccessibleContext().setAccessibleDescription(Words.say(color.displayName()));
        StringBuilder key = new StringBuilder(color + "/" + error + "/" + hasFocus());
        for (PlayerColor c : PlayerColor.values()) {
            key.append('/').append(seat.takenByOther(c));
        }
        Graphics2D g = Theme.quality(g0);
        if (seat.pop < 1) {
            paintDots(g, color); // the picked dot moves
        } else {
            skin.paint(g, getWidth(), getHeight(), key.toString(), gs -> paintDots(gs, color));
        }
        g.dispose();
    }

    private void paintDots(Graphics2D g, PlayerColor color) {
        double x0 = first();
        double cy = getHeight() / 2.0;
        PlayerColor[] all = PlayerColor.values();
        if (hasFocus()) {
            g.setColor(Theme.alpha(Theme.CHALK, 0.6f));
            g.setStroke(new BasicStroke(1.4f));
            double fw = all.length * DOT + (all.length - 1) * GAP + 18;
            g.draw(new RoundRectangle2D.Double(x0 - 9, 0.7, fw, getHeight() - 1.4, getHeight(), getHeight()));
        }
        for (int i = 0; i < all.length; i++) {
            PlayerColor c = all[i];
            double x = x0 + i * (DOT + GAP);
            boolean busy = seat.takenByOther(c);
            // the picked dot pops: bigger for a moment, then back
            double big = c == color && seat.pop < 1 ? Math.sin(seat.pop * Math.PI) * 3 : 0;
            double d = (c == color ? DOT - 6 : DOT - 4) + big * 2;
            g.setColor(Theme.alpha(Theme.player(c), busy ? 0.28f : 1f));
            g.fill(new Ellipse2D.Double(x + (DOT - d) / 2, cy - d / 2, d, d));
            if (busy) {
                g.setColor(Theme.alpha(Theme.CHALK, 0.55f));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(x + 5, cy - 5, x + DOT - 5, cy + 5));
            }
            if (c == color) {
                g.setColor(error ? Theme.DANGER : Theme.CHALK);
                g.setStroke(new BasicStroke(2f));
                g.draw(new Ellipse2D.Double(x - 1, cy - DOT / 2.0 - 1, DOT + 2, DOT + 2));
            }
        }
    }
}
