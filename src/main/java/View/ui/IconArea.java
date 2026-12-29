package View.ui;

import View.ui.Icons.Icon;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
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
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;

/**
 * A field for a few lines of text, in the same box as {@link IconField}
 * with an icon in front. Long text wraps and scrolls inside the box. Tab
 * leaves the field instead of typing a tab.
 */
public final class IconArea extends JPanel {
    private static final int PAD = IconField.PAD;

    private final JTextArea input = new JTextArea();
    private final Icon icon;
    private final String placeholder;
    private boolean focused;
    private boolean error;

    public IconArea(Icon icon, String placeholder) {
        super(new BorderLayout());
        this.icon = icon;
        this.placeholder = placeholder;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(PAD + 13, PAD + 46, PAD + 10, PAD + 6));
        setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));

        input.setOpaque(false);
        input.setBorder(IconField.sides(0, 0, 6));
        Words.follow(input);
        input.setFont(Theme.ui(500, 15.5f));
        input.setForeground(Theme.CHALK);
        input.setCaretColor(Theme.CHALK);
        input.setSelectionColor(Theme.alpha(Theme.CHALK, 0.25f));
        input.setSelectedTextColor(Theme.CHALK);
        input.setLineWrap(true);
        input.setWrapStyleWord(true);
        // Tab moves on to the next field instead of typing a tab into the text
        input.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        input.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        JScrollPane scroll = Text.scroll(input);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);

        input.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) {
                focused = true;
                repaint();
            }

            @Override public void focusLost(FocusEvent e) {
                focused = false;
                repaint();
            }
        });
        onChange(this::repaint);
        Turned.round(this);
        // a click anywhere in the box puts the cursor in the field
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { input.requestFocusInWindow(); }
        });
    }

    /** The real text area inside, for the accessible name and for tests. */
    public JTextArea input() {
        return input;
    }

    public String text() {
        return input.getText();
    }

    public void setText(String text) {
        input.setText(text);
        input.setCaretPosition(0);
    }

    /** Runs each time the text changes. */
    public IconArea onChange(Runnable action) {
        input.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { action.run(); }
            @Override public void removeUpdate(DocumentEvent e) { action.run(); }
            @Override public void changedUpdate(DocumentEvent e) { action.run(); }
        });
        return this;
    }

    /** Takes at most this many characters. The action runs when more is typed or pasted. */
    public IconArea limit(int max, Runnable whenFull) {
        Limit.put(input, max, Limit::plain, full -> {
            if (full) {
                whenFull.run();
            }
        });
        return this;
    }

    /** The name a screen reader says for the field. */
    public IconArea named(String name) {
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

    /** True while the field shows the red border. */
    public boolean hasError() {
        return error;
    }

    /** Shakes the field from side to side, to point at a mistake in it. */
    public void shake() {
        Shake.run(this);
    }

    @Override
    public boolean requestFocusInWindow() {
        return input.requestFocusInWindow();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(260, 96);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        IconField.paintBox(g, w, h, focused, error, false);
        Color iconColor = error ? Theme.DANGER : focused ? Theme.CHALK : Theme.CHALK_FAINT;
        Icons.draw(g, icon, PAD + 16, PAD + 14, 19, iconColor);
        g.setColor(Theme.alpha(Color.WHITE, 0.10f));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(PAD + 44.5, PAD + 13, PAD + 44.5, h - PAD - 13));
        if (input.getDocument().getLength() == 0) {
            g.setFont(input.getFont());
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Theme.CHALK_FAINT);
            Words.draw(g, placeholder, PAD + 46, getInsets().top + fm.getAscent());
        }
        g.dispose();
    }
}
