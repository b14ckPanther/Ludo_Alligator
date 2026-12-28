package View.ui;

import View.ui.Icons.Icon;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.AbstractAction;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * The button used on all screens. We paint it ourselves to match the theme.
 * Works with the mouse and with Space / Enter when it has focus, and shows a
 * ring around it when focused.
 */
public class GameButton extends A11yComponent {
    public enum Variant { PRIMARY, SECONDARY, GHOST, DANGER, ACCENT }

    private String text;
    private Icon icon;
    private Variant variant;
    private Color accent = Theme.CHALK;
    private final List<Runnable> actions = new ArrayList<>();
    private float hover;
    private float press;
    private boolean focused;
    private Anim.Tween hoverTween;
    private Font font = Theme.display(700, 15f);
    private float wanted = 15f;
    private int height = 46;
    private final StillFrame still = new StillFrame();
    private String stillOf;

    public GameButton(String text, Icon icon, Variant variant) {
        super(javax.accessibility.AccessibleRole.PUSH_BUTTON);
        this.text = Words.say(text);
        this.icon = icon;
        this.variant = variant;
        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(Words.say(text));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                if (isEnabled()) {
                    animateHover(1);
                }
            }
            @Override public void mouseExited(MouseEvent e) { animateHover(0); }
            @Override public void mousePressed(MouseEvent e) {
                if (isEnabled()) { press = 1; repaint(); }
            }
            @Override public void mouseReleased(MouseEvent e) {
                boolean inside = contains(e.getPoint());
                Anim.run(180, Anim.Ease.OUT_CUBIC, t -> { press = (float) (1 - t); repaint(); });
                if (inside && isEnabled() && e.getButton() == MouseEvent.BUTTON1) fire();
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { focused = true; repaint(); }
            @Override public void focusLost(FocusEvent e) { focused = false; repaint(); }
        });
        getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "press");
        getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "press");
        getActionMap().put("press", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (isEnabled()) fire(); }
        });
    }

    public GameButton(String text, Variant variant) { this(text, null, variant); }

    public GameButton onClick(Runnable action) {
        actions.add(action);
        return this;
    }

    public GameButton accent(Color color) {
        this.accent = color;
        repaint();
        return this;
    }

    public GameButton size(int height, float fontSize) {
        this.height = height;
        this.font = Theme.display(700, fontSize);
        this.wanted = fontSize;
        revalidate();
        return this;
    }

    public void setText(String english) {
        String text = Words.say(english);
        this.text = text;
        getAccessibleContext().setAccessibleName(Words.say(text));
        revalidate();
        repaint();
    }

    public String getText() { return text; }

    public void setIcon(Icon icon) {
        this.icon = icon;
        repaint();
    }

    public void setVariant(Variant variant) {
        this.variant = variant;
        repaint();
    }

    /** Does what a click does, for a key of the screen. */
    public void press() {
        if (isEnabled()) {
            fire();
        }
    }

    private void fire() {
        Sfx.get().play(Sfx.Sound.CLICK);
        for (Runnable r : List.copyOf(actions)) r.run();
    }

    private void animateHover(float target) {
        if (hoverTween != null) hoverTween.cancel();
        float from = hover;
        hoverTween = Anim.run(160, Anim.Ease.OUT_CUBIC, t -> {
            hover = (float) Anim.lerp(from, target, t);
            repaint();
        });
    }

    /** For a button that paints itself: how far the pointer is over it, 0 to 1. */
    protected final float hoverAmount() {
        return hover;
    }

    /** For a button that paints itself: how far it is pressed in, 0 to 1. */
    protected final float pressAmount() {
        return press;
    }

    /** For a button that paints itself: true while it has to show the focus ring. */
    protected final boolean showsFocus() {
        return focused && isEnabled();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setCursor(Cursor.getPredefinedCursor(enabled ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        if (!enabled) hover = 0;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(font);
        int w = text == null || text.isEmpty() ? 0 : Words.width(fm, text);
        int iconW = icon == null ? 0 : (int) (height * 0.42) + (w > 0 ? 10 : 0);
        int pad = w == 0 ? (height - (int) (height * 0.42)) : 26;
        return new Dimension(w + iconW + pad * 2 - (w == 0 ? 0 : 4), height);
    }

    @Override
    public Dimension getMaximumSize() {
        if (isMaximumSizeSet()) return super.getMaximumSize();
        return new Dimension(Integer.MAX_VALUE, height);
    }

    /** A button that does not move is kept as a picture: over a living scene it is copied in every frame. */
    @Override
    protected void paintComponent(Graphics g0) {
        boolean moving = press > 0 || (hover > 0 && hover < 1);
        if (moving) {
            paintButton(g0);
            return;
        }
        String now = text + "/" + icon + "/" + variant + "/" + accent + "/" + hover + "/" + focused + "/" + isEnabled()
                + "/" + font.getSize2D();
        if (!now.equals(stillOf)) {
            still.clear();
            stillOf = now;
        }
        still.paint(g0, getWidth(), getHeight(), this::paintButton);
    }

    private void paintButton(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        if (!isEnabled()) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.38f));
        double scale = 1 - press * 0.035;
        g.translate(w / 2.0, h / 2.0);
        g.scale(scale, scale);
        g.translate(-w / 2.0, -h / 2.0);
        Shape shape = OldLook.on() ? new RoundRectangle2D.Double(1, 1, w - 2, h - 2, h, h) : plate(1, 1, w - 2, h - 2, h * 0.24);
        Color fg = OldLook.on() ? OldLook.button(g, variant, accent, hover, w, h) : body(g, shape, w, h);

        if (focused && isEnabled()) {
            g.setColor(Theme.alpha(Theme.CHALK, 0.85f));
            g.setStroke(new BasicStroke(2f));
            // drawn just inside the button, so the parent never cuts it off
            g.draw(shape);
        }

        g.setFont(OldLook.on() ? Theme.ui(700, wanted) : font);
        FontMetrics fm = g.getFontMetrics();
        int textW = text == null ? 0 : Words.width(fm, text);
        double iconSize = h * 0.42;
        double gap = (icon != null && textW > 0) ? 10 : 0;
        double total = textW + (icon != null ? iconSize + gap : 0);
        double x = (w - total) / 2.0;
        if (icon != null) {
            Icons.draw(g, icon, x, (h - iconSize) / 2.0, iconSize, fg);
            x += iconSize + gap;
        }
        if (textW > 0) {
            g.setColor(fg);
            Words.draw(g, text, (float) x, (float) ((h - fm.getHeight()) / 2.0 + fm.getAscent()));
        }
        g.dispose();
    }

    /** The body of the button. Returns the color of the words on it. */
    private Color body(Graphics2D g, Shape shape, int w, int h) {
        Shape inner = plate(4.5, 4.5, w - 9, h - 9, h * 0.19);

        Color fg;
        switch (variant) {
            case PRIMARY -> {
                g.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0f, 0.48f, 0.52f, 1f}, new Color[]{
                    Theme.mix(new Color(0xF9DD96), Color.WHITE, hover * 0.35f), Theme.mix(new Color(0xE9B24B), Color.WHITE, hover * 0.25f),
                    Theme.mix(new Color(0xD39A35), Color.WHITE, hover * 0.2f), Theme.mix(new Color(0xEDBE62), Color.WHITE, hover * 0.25f)}));
                g.fill(shape);
                g.setColor(new Color(70, 36, 8, 150));
                g.setStroke(new BasicStroke(1.2f));
                g.draw(inner);
                fg = Theme.INK;
            }
            case ACCENT, DANGER -> {
                Color base = variant == Variant.DANGER ? Theme.DANGER : accent;
                g.setPaint(new GradientPaint(0, 0, Theme.mix(base, Color.WHITE, 0.12f + hover * 0.12f), 0, h,
                        Theme.mix(base, Color.BLACK, 0.12f)));
                g.fill(shape);
                g.setColor(new Color(255, 255, 255, 80));
                g.draw(inner);
                fg = luminance(base) > 0.6 ? Theme.INK : Color.WHITE;
            }
            case SECONDARY -> {
                g.setColor(Theme.alpha(Theme.mix(Theme.INK, Theme.GOLD, 0.06f + hover * 0.16f), 0.72f));
                g.fill(shape);
                g.setColor(Theme.alpha(Theme.GOLD, 0.50f + hover * 0.45f));
                g.setStroke(new BasicStroke(1.3f));
                g.draw(shape);
                g.setColor(Theme.alpha(Theme.GOLD, 0.16f + hover * 0.24f));
                g.setStroke(new BasicStroke(1f));
                g.draw(inner);
                fg = Theme.mix(Theme.CHALK, Theme.GOLD, hover * 0.5f);
            }
            default -> {
                g.setColor(Theme.alpha(Color.WHITE, hover * 0.08f));
                g.fill(shape);
                fg = Theme.mix(Theme.CHALK_DIM, Theme.CHALK, hover);
            }
        }
        return fg;
    }

    /** A plate with cut corners, like the brass plates on an old door. */
    private static Shape plate(double x, double y, double w, double h, double cut) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x + cut, y);
        p.lineTo(x + w - cut, y);
        p.lineTo(x + w, y + cut);
        p.lineTo(x + w, y + h - cut);
        p.lineTo(x + w - cut, y + h);
        p.lineTo(x + cut, y + h);
        p.lineTo(x, y + h - cut);
        p.lineTo(x, y + cut);
        p.closePath();
        return p;
    }

    static double luminance(Color c) {
        return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255.0;
    }
}
