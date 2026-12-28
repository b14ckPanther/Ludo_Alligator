package View;

import View.ui.A11yComponent;
import View.ui.DamascusCard;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * A card that lies over any screen. While it is open the keys go to it and not to the game; Esc or a click beside it
 * closes it.
 */
abstract class KeyCard extends A11yComponent implements KeyEventDispatcher {
    private static final int KEYS = InputEvent.META_DOWN_MASK | InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK;
    private static final float SMALLEST = 9f;

    private final String title;
    private final int wide;
    private final int high;
    private Runnable onClose = () -> { };

    KeyCard(AccessibleRole role, String title, int wide, int high) {
        super(role);
        this.title = title;
        this.wide = wide;
        this.high = high;
        setVisible(false);
        getAccessibleContext().setAccessibleName(Words.say(title));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!onCard(e.getX(), e.getY())) {
                    close();
                }
            }
        });
    }

    void open() {
        if (!isVisible()) {
            setVisible(true);
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this);
        }
    }

    void close() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this);
        setVisible(false);
        Runnable after = onClose;
        onClose = () -> { };
        after.run();
    }

    /** Runs once, when the card is closed the next time. */
    void whenClosed(Runnable action) {
        onClose = action;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if ((e.getModifiersEx() & KEYS) != 0) {
            return false; // the shortcuts of the window still work
        }
        if (e.getID() == KeyEvent.KEY_PRESSED) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                close();
            } else {
                pressed(e.getKeyCode());
            }
        }
        return true;
    }

    /** A key other than Esc. */
    abstract void pressed(int code);

    int left() {
        return (getWidth() - wide) / 2;
    }

    int top() {
        return (getHeight() - high) / 2;
    }

    boolean onCard(int x, int y) {
        return x >= left() && x < left() + wide && y >= top() && y < top() + high;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        g.setColor(new Color(8, 4, 2, 150));
        g.fillRect(0, 0, getWidth(), getHeight());
        DamascusCard.paint(g, left(), top(), wide, high, Theme.GOLD);
        middle(g, title, Theme.display(900, 26f), Theme.GOLD, top() + 68);
        paintRows(g);
        g.dispose();
    }

    abstract void paintRows(Graphics2D g);

    /** A line in the middle of the card. */
    void middle(Graphics2D g, String text, Font font, Color color, int y) {
        g.setFont(font);
        g.setColor(color);
        Words.draw(g, text, (getWidth() - Words.width(g.getFontMetrics(), text)) / 2.0, y);
    }

    /** A line that gets smaller letters if this room is too narrow for it. */
    static void fit(Graphics2D g, String text, Font font, Color color, double x, double y, double room) {
        Font small = font;
        while (Words.width(g.getFontMetrics(small), text) > room && small.getSize2D() > SMALLEST) {
            small = small.deriveFont(small.getSize2D() - 0.5f);
        }
        g.setFont(small);
        g.setColor(color);
        Words.draw(g, text, x, y);
    }
}
