package View.ui;

import View.ui.Icons.Icon;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * A volume bar: an icon, a name, a track you can click or drag, and the value in
 * percent. The arrow keys change it by 10%. Used for the effects and the music.
 */
public final class VolumeSlider extends A11yComponent {
    private static final int BAR_HEIGHT = 40;
    private static final int LABEL = 92;
    private static final int PERCENT = 46;

    private final Icon icon;
    private final String name;
    private final Consumer<Float> onChange;
    private float value;
    private boolean hover;

    public VolumeSlider(Icon icon, String name, float value, Consumer<Float> onChange) {
        super(AccessibleRole.SLIDER);
        this.icon = icon;
        this.name = name;
        this.value = value;
        this.onChange = onChange;
        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(Words.say(name + " volume"));
        getAccessibleContext().setAccessibleName(Words.say(name + " volume"));
        followMouse();
        followKeys();
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    private void followMouse() {
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                setFromX(e.getX());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                setFromX(e.getX());
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** The arrow keys go one step down or up from where the bar is now. */
    private void followKeys() {
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == (Words.rightToLeft() ? KeyEvent.VK_RIGHT : KeyEvent.VK_LEFT)) {
                    setValue(value - 0.1f, true);
                } else if (e.getKeyCode() == (Words.rightToLeft() ? KeyEvent.VK_LEFT : KeyEvent.VK_RIGHT)) {
                    setValue(value + 0.1f, true);
                }
            }
        });
    }

    public float value() {
        return value;
    }

    /** Changes the value; tell = also call the listener. */
    public void setValue(float v, boolean tell) {
        float next = Math.round(Math.max(0f, Math.min(1f, v)) * 100) / 100f;
        if (next == value) {
            return;
        }
        value = next;
        if (tell) {
            onChange.accept(value);
        }
        repaint();
    }

    private double trackX() {
        return LABEL;
    }

    private double trackWidth() {
        return Math.max(40, getWidth() - LABEL - PERCENT);
    }

    private void setFromX(int clicked) {
        int x = Words.turned(clicked, getWidth());
        setValue((float) ((x - trackX()) / trackWidth()), true);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(360, BAR_HEIGHT);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, BAR_HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int h = getHeight();
        double mid = h / 2.0;

        Icons.draw(g, value == 0 ? muted(icon) : icon, 0, mid - 9, 18, Theme.CHALK_DIM);
        g.setFont(Theme.ui(600, 13.5f));
        g.setColor(Theme.CHALK);
        FontMetrics fm = g.getFontMetrics();
        Words.draw(g, name, 26, (float) (mid + fm.getAscent() / 2.0 - 2));

        double x = trackX();
        double w = trackWidth();
        double th = 6;
        g.setColor(Theme.LINE_STRONG);
        g.fill(new RoundRectangle2D.Double(x, mid - th / 2, w, th, th, th));
        g.setColor(Theme.GOLD);
        g.fill(new RoundRectangle2D.Double(x, mid - th / 2, w * value, th, th, th));

        double knob = hover || isFocusOwner() ? 18 : 15;
        double kx = x + w * value;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new Ellipse2D.Double(kx - knob / 2, mid - knob / 2 + 2, knob, knob));
        g.setColor(Theme.CHALK);
        g.fill(new Ellipse2D.Double(kx - knob / 2, mid - knob / 2, knob, knob));
        if (isFocusOwner()) {
            g.setColor(Theme.GOLD);
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(kx - knob / 2 - 3, mid - knob / 2 - 3, knob + 6, knob + 6));
        }

        String pct = Math.round(value * 100) + "%";
        g.setFont(Theme.mono(600, 13f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, pct, (float) (getWidth() - Words.width(fm, pct)), (float) (mid + fm.getAscent() / 2.0 - 2));
        g.dispose();
    }

    private static Icon muted(Icon icon) {
        return icon == Icon.MUSIC ? Icon.MUSIC_OFF : icon == Icon.SOUND ? Icon.SOUND_OFF : icon;
    }
}
