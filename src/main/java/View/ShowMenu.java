package View;

import View.ui.A11yComponent;
import View.ui.DamascusCard;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * The list for whoever presents the game: a number jumps to that moment. It lies over any screen, and while it is
 * open the keys go to it and not to the game.
 */
public final class ShowMenu extends A11yComponent implements KeyEventDispatcher {
    /** What can be shown, in the order of the numbers. */
    public enum Moment {
        CAPTURE("A capture"), QUESTION("A hard question"), SURPRISE("A surprise"),
        HUNT("The Hunt, before the fury"), BREAK_OUT("The alligator breaks out"), WIN_FILM("The last film"),
        BETRAYAL("Betray a friend"),
        DIE("The die escapes"), GUARDIANS("The four guardians"),
        THOUSAND("A thousand games at once");

        private final String title;

        Moment(String title) {
            this.title = title;
        }
    }

    private static final int W = 460;
    private static final int ROW = 46;
    private static final int HEAD = 92;
    private static final int H = HEAD + ROW * Moment.values().length + 74;
    /** There are more moments than numbers, so the last one has a letter. */
    private static final int LETTER = KeyEvent.VK_T;
    private static final int KEYS = InputEvent.META_DOWN_MASK | InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK;

    private final Consumer<Moment> onPick;
    private int over = -1;

    ShowMenu(Consumer<Moment> onPick) {
        super(AccessibleRole.POPUP_MENU);
        this.onPick = onPick;
        setVisible(false);
        getAccessibleContext().setAccessibleName(Words.say("Show a moment"));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                over = rowAt(e.getX(), e.getY());
                setCursor(Cursor.getPredefinedCursor(over < 0 ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                int row = rowAt(e.getX(), e.getY());
                if (row >= 0) {
                    pick(row);
                } else if (!onCard(e.getX(), e.getY())) {
                    close();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void open() {
        if (!isVisible()) {
            over = -1;
            setVisible(true);
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this);
        }
    }

    void close() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this);
        setVisible(false);
    }

    private void pick(int row) {
        close();
        onPick.accept(Moment.values()[row]);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if ((e.getModifiersEx() & KEYS) != 0) {
            return false; // the shortcuts of the window still work
        }
        if (e.getID() == KeyEvent.KEY_PRESSED) {
            int code = e.getKeyCode();
            int row = code >= KeyEvent.VK_NUMPAD1 ? code - KeyEvent.VK_NUMPAD1 : code - KeyEvent.VK_1;
            if (code == KeyEvent.VK_ESCAPE) {
                close();
            } else if (code == LETTER) {
                pick(Moment.THOUSAND.ordinal());
            } else if (row >= 0 && row < Moment.values().length) {
                pick(row);
            }
        }
        return true;
    }

    private int left() {
        return (getWidth() - W) / 2;
    }

    private int top() {
        return (getHeight() - H) / 2;
    }

    private boolean onCard(int x, int y) {
        return x >= left() && x < left() + W && y >= top() && y < top() + H;
    }

    private int rowAt(int x, int y) {
        int down = y - top() - HEAD;
        return onCard(x, y) && down >= 0 && down < ROW * Moment.values().length ? down / ROW : -1;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        g.setColor(new Color(8, 4, 2, 150));
        g.fillRect(0, 0, getWidth(), getHeight());
        DamascusCard.paint(g, left(), top(), W, H, Theme.GOLD);
        g.setFont(Theme.display(900, 26f));
        g.setColor(Theme.GOLD);
        FontMetrics fm = g.getFontMetrics();
        Words.draw(g, "Show a moment", (getWidth() - Words.width(fm, "Show a moment")) / 2, top() + 68);
        for (Moment moment : Moment.values()) {
            int y = top() + HEAD + ROW * moment.ordinal();
            if (over == moment.ordinal()) {
                g.setColor(new Color(255, 220, 150, 34));
                g.fillRoundRect(left() + 34, y + 2, W - 68, ROW - 4, 12, 12);
            }
            g.setFont(Theme.display(900, 19f));
            g.setColor(Theme.GOLD);
            Words.draw(g, moment == Moment.THOUSAND ? "T" : String.valueOf(moment.ordinal() + 1), left() + 56, y + 30);
            g.setFont(Theme.ui(600, 17f));
            g.setColor(Theme.CHALK);
            Words.draw(g, moment.title, left() + 92, y + 30);
        }
        String hint = "It goes back to the main menu by itself. Esc closes";
        g.setFont(Theme.ui(600, 13f));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, hint, (getWidth() - Words.width(g.getFontMetrics(), hint)) / 2, top() + H - 42);
        g.dispose();
    }
}
