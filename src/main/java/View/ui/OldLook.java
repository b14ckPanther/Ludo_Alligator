package View.ui;

import Model.PlayerColor;
import View.ui.Icons.Icon;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The look the game had when iteration 3 was handed in: dark teal, round
 * corners and round pieces. The key L in a game brings it back.
 *
 * <p>It is only on while a screen paints itself inside {@link #paint}. So
 * nothing outside of that screen, and nothing that is drawn on another
 * thread at the same time, can get the old colors by mistake.
 */
public final class OldLook {
    private static final String TODAY = "font of today";
    private static volatile Thread painting;

    private OldLook() { }

    /** True while this thread paints something in the old look. */
    public static boolean on() {
        return painting != null && painting == Thread.currentThread();
    }

    /** Everything that is drawn in here has the old look. */
    public static void paint(Runnable painter) {
        Thread before = painting;
        painting = Thread.currentThread();
        try {
            painter.run();
        } finally {
            painting = before;
        }
    }

    /** One color for today, another one for the old look. */
    public static Color or(Color old, Color today) {
        return on() ? old : today;
    }

    /** Cards had round corners, where today they are cut. */
    static Shape plate(double x, double y, double w, double h, double cut) {
        double arc = Math.min(cut * 2.2, Math.min(w, h));
        return new RoundRectangle2D.Double(x, y, w, h, arc, arc);
    }

    /** And dots, where today there are stars. */
    static Shape dot(double cx, double cy, double r) {
        double d = r * 0.8;
        return new Ellipse2D.Double(cx - d, cy - d, d * 2, d * 2);
    }

    static void card(Graphics2D g0, double x, double y, double w, double h, Color accent) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(x + 3, y + 9, w, h, 28, 28));
        Shape card = new RoundRectangle2D.Double(x, y, w, h, 28, 28);
        g.setPaint(new GradientPaint(0, (float) y, new Color(0x123139), 0, (float) (y + h), new Color(0x0B2228)));
        g.fill(card);
        g.setColor(accent);
        g.fill(new RoundRectangle2D.Double(x + 26, y, 72, 4, 4, 4));
        g.setColor(Theme.alpha(accent, 0.5f));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(card);
        g.dispose();
    }

    /** The body of a round button. Returns the color of the words on it. */
    static Color button(Graphics2D g, GameButton.Variant variant, Color accent, double hover, int w, int h) {
        Shape shape = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, h, h);
        Shape inner = new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, h, h);
        float over = (float) hover;
        g.setStroke(new BasicStroke(1.2f));
        switch (variant) {
            case PRIMARY, ACCENT, DANGER -> {
                Color base = variant == GameButton.Variant.PRIMARY ? Theme.CHALK
                        : variant == GameButton.Variant.DANGER ? Theme.DANGER : accent;
                g.setPaint(new GradientPaint(0, 0, Theme.mix(base, Color.WHITE, 0.12f + over * 0.12f), 0, h,
                        Theme.mix(base, Color.BLACK, 0.12f)));
                g.fill(shape);
                g.setColor(new Color(255, 255, 255, 70));
                g.draw(inner);
                return GameButton.luminance(base) > 0.6 ? Theme.INK : Color.WHITE;
            }
            case SECONDARY -> {
                g.setColor(Theme.alpha(Color.WHITE, 0.06f + over * 0.07f));
                g.fill(shape);
                g.setColor(Theme.alpha(Color.WHITE, 0.16f + over * 0.14f));
                g.draw(inner);
                return Theme.CHALK;
            }
            default -> {
                g.setColor(Theme.alpha(Color.WHITE, over * 0.08f));
                g.fill(shape);
                return Theme.mix(Theme.CHALK_DIM, Theme.CHALK, over);
            }
        }
    }

    /** A player: a colored ball, and in the big size a person on it. */
    public static void face(Graphics2D g0, PlayerColor color, double cx, double cy, double r) {
        Graphics2D g = (Graphics2D) g0.create();
        Color c = Theme.player(color);
        if (r < 18) {
            g.setColor(c);
            g.fill(new Ellipse2D.Double(cx - 6, cy - 6, 12, 12));
        } else {
            double d = r * 1.65;
            double x = cx - d / 2;
            double y = cy - d / 2;
            g.setColor(Theme.playerDeep(color));
            g.fill(new Ellipse2D.Double(x, y + 4, d, d));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(x + d * 0.35, y + d * 0.3), (float) d,
                    new float[]{0, 1}, new Color[]{Theme.mix(c, Color.WHITE, 0.45f), c}));
            g.fill(new Ellipse2D.Double(x, y, d, d));
            Icons.draw(g, Icon.USER, x + d * 0.25, y + d * 0.23, d * 0.5, Color.WHITE);
        }
        g.dispose();
    }

    /** Gives every line of text in this part of the screen the font it had, or the one of today again. */
    public static void fonts(Container part, boolean old) {
        for (Component c : part.getComponents()) {
            if (c instanceof JLabel || c instanceof JTextArea) {
                JComponent text = (JComponent) c;
                if (old && Theme.isTitle(c.getFont())) {
                    text.putClientProperty(TODAY, c.getFont());
                    c.setFont(Theme.oldTitle(c.getFont()));
                } else if (!old && text.getClientProperty(TODAY) instanceof Font today) {
                    text.putClientProperty(TODAY, null);
                    c.setFont(today);
                }
            }
            if (c instanceof JLabel label && BasicHTML.isHTMLString(label.getText())) {
                // these words get their color only once, when they are laid out
                Runnable again = () -> {
                    BasicHTML.updateRenderer(label, label.getText());
                    // the lines break where they did before, so the label keeps its height
                    ((View) label.getClientProperty(BasicHTML.propertyKey)).setSize(label.getWidth(), 0);
                };
                if (old) {
                    paint(again);
                } else {
                    again.run();
                }
            }
            if (c instanceof Container inside) {
                fonts(inside, old);
            }
        }
    }
}
