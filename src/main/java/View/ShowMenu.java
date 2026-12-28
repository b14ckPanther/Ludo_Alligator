package View;

import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * The list for whoever presents the game: a number or a letter jumps to that moment. The moments of the game itself
 * are on the first side, and what can be turned on in it on the other one.
 */
public final class ShowMenu extends KeyCard {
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

    /** What can be turned on or done in a game, each with its own letter. H is the key of the controls. */
    public enum Extra {
        DUEL('A', "The last duel"), POWERS('B', "The power of a guardian"), TEAMS('C', "Two against two"),
        TURN_BACK('D', "Turn back time"), FLIGHT('E', "The opening flight"), WEATHER('F', "The weather"),
        XRAY('G', "X-ray of the code"), OLD_LOOK('I', "The look of iteration 3"), THROW('J', "Throw the dice"),
        MANGA('K', "The manga page");

        private final char key;
        private final String title;

        Extra(char key, String title) {
            this.key = key;
            this.title = title;
        }
    }

    private static final int W = 860;
    private static final int ROW = 46;
    private static final int HEAD = 92;
    private static final int ROWS = Math.max(Moment.values().length, Extra.values().length);
    private static final int H = HEAD + ROW * ROWS + 92;
    private static final int SIDE = 34;
    private static final int COLUMN = (W - 2 * SIDE) / 2;
    /** There are more moments than numbers, so the last one has a letter. */
    private static final int LETTER = KeyEvent.VK_T;

    private final Consumer<Moment> onPick;
    private final Consumer<Extra> onExtra;
    private Runnable onControls = () -> { };
    /** The row under the mouse, counted down the first side and then the other one; -1 for none. */
    private int over = -1;

    ShowMenu(Consumer<Moment> onPick) {
        this(onPick, extra -> { });
    }

    ShowMenu(Consumer<Moment> onPick, Consumer<Extra> onExtra) {
        super(AccessibleRole.POPUP_MENU, "Show a moment", W, H);
        this.onPick = onPick;
        this.onExtra = onExtra;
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
                if (row >= ROWS) {
                    pick(Extra.values()[row - ROWS]);
                } else if (row >= 0) {
                    pick(Moment.values()[row]);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** What H does: it opens the card with the controls. */
    void onControls(Runnable action) {
        onControls = action;
    }

    @Override
    void open() {
        over = -1;
        super.open();
    }

    private void pick(Moment moment) {
        close();
        onPick.accept(moment);
    }

    private void pick(Extra extra) {
        close();
        onExtra.accept(extra);
    }

    @Override
    void pressed(int code) {
        int row = code >= KeyEvent.VK_NUMPAD1 ? code - KeyEvent.VK_NUMPAD1 : code - KeyEvent.VK_1;
        if (code == LETTER) {
            pick(Moment.THOUSAND);
        } else if (code == KeyEvent.VK_H) {
            close();
            onControls.run();
        } else if (row >= 0 && row < Moment.values().length) {
            pick(Moment.values()[row]);
        } else {
            for (Extra extra : Extra.values()) {
                if (code == extra.key) { // the code of a letter key is the capital letter
                    pick(extra);
                    return;
                }
            }
        }
    }

    int rowAt(int x, int y) {
        int across = Words.turned(x, getWidth()) - left() - SIDE;
        int down = y - top() - HEAD;
        if (across < 0 || across >= 2 * COLUMN || down < 0 || down >= ROW * ROWS) {
            return -1;
        }
        return down / ROW + across / COLUMN * ROWS;
    }

    @Override
    void paintRows(Graphics2D g) {
        for (Moment moment : Moment.values()) {
            row(g, moment.ordinal(), moment == Moment.THOUSAND ? "T" : String.valueOf(moment.ordinal() + 1), moment.title);
        }
        for (Extra extra : Extra.values()) {
            row(g, ROWS + extra.ordinal(), String.valueOf(extra.key), extra.title);
        }
        g.setColor(new Color(255, 220, 150, 40));
        g.fillRect(left() + W / 2, top() + HEAD + 8, 1, ROW * ROWS - 16);
        middle(g, "It goes back to the main menu by itself. Esc closes", Theme.ui(600, 13f), Theme.CHALK_DIM, top() + H - 60);
        middle(g, "H: controls", Theme.ui(600, 13f), Theme.GOLD, top() + H - 40);
    }

    private void row(Graphics2D g, int row, String key, String title) {
        int x = left() + SIDE + row / ROWS * COLUMN;
        int y = top() + HEAD + ROW * (row % ROWS);
        if (over == row) {
            g.setColor(new Color(255, 220, 150, 34));
            g.fillRoundRect(x + 6, y + 2, COLUMN - 12, ROW - 4, 12, 12);
        }
        g.setFont(Theme.display(900, 19f));
        g.setColor(Theme.GOLD);
        Words.drawAsIs(g, key, x + 24, y + 30);
        fit(g, title, Theme.ui(600, 17f), Theme.CHALK, x + 60, y + 30, COLUMN - 78);
    }
}
