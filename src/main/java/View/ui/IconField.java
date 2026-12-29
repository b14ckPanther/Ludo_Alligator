package View.ui;

import View.ui.Icons.Icon;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * A text field with an icon in front (or none), used on the admin screens.
 * The password kind also has an eye button that shows or hides what was
 * typed, and tells when Caps Lock is on.
 */
public final class IconField extends JPanel {
    private static final char DOT = '\u2022';
    private static final int HEIGHT = 54;
    /** Room around the box for the light of the focus ring. */
    static final int PAD = 3;

    private final JTextField input;
    private final Icon icon;
    private final String placeholder;
    private final Eye eye;
    private boolean focused;
    private boolean error;
    private boolean capsLock;
    private boolean good;
    private String tag;

    /** A normal text field. */
    public static IconField text(Icon icon, String placeholder) {
        return new IconField(new JTextField(), icon, placeholder);
    }

    /** A text field with no icon in front. */
    public static IconField plain(String placeholder) {
        return new IconField(new JTextField(), null, placeholder);
    }

    /** A password field: dots instead of letters, with the eye button. */
    public static IconField secret(Icon icon, String placeholder) {
        return new IconField(new SecretField(), icon, placeholder);
    }

    private IconField(JTextField input, Icon icon, String placeholder) {
        super(new BorderLayout());
        this.input = input;
        this.icon = icon;
        this.placeholder = placeholder;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(PAD, PAD + (icon == null ? 16 : 46), PAD, PAD + 8));
        setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));

        input.setOpaque(false);
        if (!(input instanceof JPasswordField)) {
            Words.follow(input);
        } else if (Words.rightToLeft()) {
            input.setComponentOrientation(java.awt.ComponentOrientation.RIGHT_TO_LEFT);
        }
        Turned.round(this);
        input.setBorder(BorderFactory.createEmptyBorder());
        input.setFont(Theme.ui(500, 15.5f));
        input.setForeground(Theme.CHALK);
        input.setCaretColor(Theme.CHALK);
        input.setSelectionColor(Theme.alpha(Theme.CHALK, 0.25f));
        input.setSelectedTextColor(Theme.CHALK);
        add(input, BorderLayout.CENTER);

        if (input instanceof JPasswordField secret) {
            secret.setEchoChar(input.getFont().canDisplay(DOT) ? DOT : '*');
            eye = new Eye();
            add(eye, BorderLayout.EAST);
        } else {
            eye = null;
        }

        followFocus();
        onChange(this::repaint);
        // a click anywhere in the box puts the cursor in the field
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { input.requestFocusInWindow(); }
        });
    }

    /** Shows where the cursor is, and looks at Caps Lock while something is typed. */
    private void followFocus() {
        input.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) {
                focused = true;
                checkCapsLock();
                repaint();
            }

            @Override public void focusLost(FocusEvent e) {
                focused = false;
                capsLock = false;
                repaint();
            }
        });
        input.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { checkCapsLock(); }
            @Override public void keyReleased(KeyEvent e) { checkCapsLock(); }
        });
    }

    /** An empty border with this much room where a line starts and where it ends. */
    static javax.swing.border.Border sides(int height, int start, int end) {
        return Words.rightToLeft() ? BorderFactory.createEmptyBorder(height, end, height, start)
                : BorderFactory.createEmptyBorder(height, start, height, end);
    }

    /** The real text field inside, for the accessible name and for tests. */
    public JTextField input() {
        return input;
    }

    public String text() {
        return input.getText();
    }

    /** What was typed, as characters; the caller wipes the array when it is done with it. */
    public char[] secret() {
        return input instanceof JPasswordField secret ? secret.getPassword() : input.getText().toCharArray();
    }

    public void clear() {
        input.setText("");
    }

    /** Runs when Enter is pressed in the field. */
    public IconField onEnter(Runnable action) {
        input.addActionListener(e -> action.run());
        return this;
    }

    /** Runs each time the text changes. */
    public IconField onChange(Runnable action) {
        input.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { action.run(); }
            @Override public void removeUpdate(DocumentEvent e) { action.run(); }
            @Override public void changedUpdate(DocumentEvent e) { action.run(); }
        });
        return this;
    }

    /** Takes at most this many characters. The action runs when more is typed or pasted. */
    public IconField limit(int max, Runnable whenFull) {
        Limit.put(input, max, Limit::plain, full -> {
            if (full) {
                whenFull.run();
            }
        });
        return this;
    }

    /** The name a screen reader says for the field. */
    public IconField named(String name) {
        input.getAccessibleContext().setAccessibleName(Words.say(name));
        return this;
    }

    /** Shows or hides the red border. */
    public void setError(boolean error) {
        if (this.error != error) {
            this.error = error;
            repaint();
        }
    }

    /** A green border, for the field that holds the right answer. */
    public void setGood(boolean good) {
        if (this.good != good) {
            this.good = good;
            repaint();
        }
    }

    /** A short green note at the end of the field, or none for null. */
    public void setTag(String tag) {
        this.tag = tag;
        int room = tag == null ? 0 : Words.width(getFontMetrics(Theme.ui(800, 10.5f)), tag) + 26;
        input.setBorder(sides(0, 0, room));
        repaint();
    }

    public void setText(String text) {
        input.setText(text);
    }

    /** True while the field shows the red border. */
    public boolean hasError() {
        return error;
    }

    /** Shakes the field from side to side, to point at a mistake in it. */
    public void shake() {
        Shake.run(this);
    }

    /** A field that can't be typed in, for the moment after a sign-in that worked. */
    public void setEditable(boolean editable) {
        input.setEditable(editable);
        input.setFocusable(editable);
        if (eye != null) {
            eye.setEnabled(editable);
            eye.setFocusable(editable);
        }
    }

    @Override
    public boolean requestFocusInWindow() {
        return input.requestFocusInWindow();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(260, HEIGHT);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, HEIGHT);
    }

    /** Caps Lock matters only where the letters can't be seen. */
    private void checkCapsLock() {
        boolean on = false;
        if (eye != null && focused && !eye.showing) {
            try {
                on = Toolkit.getDefaultToolkit().getLockingKeyState(KeyEvent.VK_CAPS_LOCK);
            } catch (UnsupportedOperationException e) {
                // this system can't tell; no warning then
            }
        }
        if (on != capsLock) {
            capsLock = on;
            input.setBorder(sides(0, 0, on ? 62 : 0));
            repaint();
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        paintBox(g, w, h, focused, error, good);
        if (icon != null) {
            Color iconColor = error ? Theme.DANGER : focused ? Theme.CHALK : Theme.CHALK_FAINT;
            Icons.draw(g, icon, PAD + 16, (h - 19) / 2.0, 19, iconColor);
            g.setColor(Theme.alpha(Color.WHITE, 0.10f));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Line2D.Double(PAD + 44.5, PAD + 13, PAD + 44.5, h - PAD - 13));
        }

        int start = Words.rightToLeft() ? w - input.getX() - input.getWidth() : input.getX();
        g.setFont(input.getFont());
        FontMetrics fm = g.getFontMetrics();
        float baseline = (float) ((h - fm.getHeight()) / 2.0 + fm.getAscent());
        if (isEmpty()) {
            g.setColor(Theme.CHALK_FAINT);
            Words.draw(g, placeholder, start, baseline);
        }
        if (capsLock) {
            paintPill(g, "CAPS", Theme.GOLD, start + input.getWidth() - 4, h);
        } else if (tag != null) {
            paintPill(g, tag, Theme.SUCCESS, start + input.getWidth() - 4, h);
        }
        g.dispose();
    }

    /** A small note in a pill that ends at {@code right}, in the middle of the field's height. */
    private static void paintPill(Graphics2D g, String note, Color color, double right, int h) {
        g.setFont(Theme.ui(800, 10.5f));
        FontMetrics small = g.getFontMetrics();
        double noteW = Words.width(small, note) + 16;
        double x = right - noteW;
        double y = (h - 20) / 2.0;
        g.setColor(Theme.alpha(color, 0.16f));
        g.fill(new RoundRectangle2D.Double(x, y, noteW, 20, 20, 20));
        g.setColor(color);
        Words.draw(g, note, (float) (x + 8), (float) (y + (20 - small.getHeight()) / 2.0 + small.getAscent()));
    }

    /**
     * The dark box of a field with its border: light while the field has the
     * focus, red for a mistake, green for the right answer. {@link IconArea}
     * paints the same box.
     */
    static void paintBox(Graphics2D g, int w, int h, boolean focused, boolean error, boolean good) {
        RoundRectangle2D box = new RoundRectangle2D.Double(PAD + 0.5, PAD + 0.5, w - 2 * PAD - 1, h - 2 * PAD - 1, 16, 16);
        g.setColor(new Color(13, 6, 2, focused ? 130 : 105));
        g.fill(box);
        Color ring = error ? Theme.DANGER : focused ? Theme.alpha(Theme.CHALK, 0.8f)
                : good ? Theme.alpha(Theme.SUCCESS, 0.6f) : Theme.LINE_STRONG;
        if (focused || error) {
            // a soft light around the box
            g.setColor(Theme.alpha(error ? Theme.DANGER : Theme.CHALK, 0.16f));
            g.setStroke(new BasicStroke(4f));
            g.draw(new RoundRectangle2D.Double(PAD - 0.5, PAD - 0.5, w - 2 * PAD + 1, h - 2 * PAD + 1, 18, 18));
        }
        g.setColor(ring);
        g.setStroke(new BasicStroke(focused || error ? 1.6f : 1f));
        g.draw(box);
    }

    private boolean isEmpty() {
        return input.getDocument().getLength() == 0;
    }

    /** The eye button at the end of a password field: shows the letters, or hides them again. */
    private final class Eye extends A11yComponent {
        private boolean showing;
        private boolean hover;
        private boolean eyeFocused;

        Eye() {
            super(AccessibleRole.TOGGLE_BUTTON);
            setOpaque(false);
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(38, 38));
            getAccessibleContext().setAccessibleName(Words.say("Show password"));
            setToolTipText(Words.say("Show password"));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) {
                    if (isEnabled() && e.getButton() == MouseEvent.BUTTON1) {
                        toggle();
                    }
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { eyeFocused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { eyeFocused = false; repaint(); }
            });
            getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "toggle");
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "toggle");
            getActionMap().put("toggle", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    if (isEnabled()) {
                        toggle();
                    }
                }
            });
        }

        private void toggle() {
            showing = !showing;
            JPasswordField secret = (JPasswordField) input;
            secret.setEchoChar(showing ? (char) 0 : input.getFont().canDisplay(DOT) ? DOT : '*');
            String name = showing ? "Hide password" : "Show password";
            getAccessibleContext().setAccessibleName(Words.say(name));
            setToolTipText(Words.say(name));
            Sfx.get().play(Sfx.Sound.HOVER);
            checkCapsLock();
            IconField.this.repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            double side = 30;
            double x = (w - side) / 2.0;
            double y = (h - side) / 2.0;
            if (hover || eyeFocused) {
                g.setColor(Theme.alpha(Color.WHITE, 0.09f));
                g.fill(new Ellipse2D.Double(x, y, side, side));
            }
            if (eyeFocused) {
                g.setColor(Theme.alpha(Theme.CHALK, 0.85f));
                g.setStroke(new BasicStroke(1.6f));
                g.draw(new Ellipse2D.Double(x + 0.5, y + 0.5, side - 1, side - 1));
            }
            // drawn in a 24 x 24 box, like the other icons
            g.translate((w - 20) / 2.0, (h - 20) / 2.0);
            g.scale(20 / 24.0, 20 / 24.0);
            g.setColor(showing || hover || eyeFocused ? Theme.CHALK : Theme.CHALK_DIM);
            g.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D lids = new Path2D.Double();
            lids.moveTo(2.5, 12);
            lids.curveTo(6.5, 5, 17.5, 5, 21.5, 12);
            lids.curveTo(17.5, 19, 6.5, 19, 2.5, 12);
            lids.closePath();
            g.draw(lids);
            g.fill(new Ellipse2D.Double(9, 9, 6, 6));
            if (showing) {
                // a line through the eye: a click hides the letters again
                g.draw(new Line2D.Double(4.5, 4, 19.5, 20));
            }
            g.dispose();
        }
    }
}
