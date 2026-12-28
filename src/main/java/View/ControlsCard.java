package View;

import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.util.List;

/** Everything the mouse and the keyboard can do, on one card. H opens it on every screen and closes it again. */
final class ControlsCard extends KeyCard {
    /** One line: the key or what the mouse does, and what happens then. */
    record Line(String key, String text) { }

    static final List<Line> MOUSE = List.of(
            new Line("Click", "A glowing piece moves"),
            new Line("Click", "The dice roll"),
            new Line("Drag", "Throw the dice by hand"),
            new Line("Point", "On a piece: where it will land"),
            new Line("Point", "On a square: what it does"));
    static final List<Line> GAME = List.of(
            new Line("Space", "Roll the dice, go on, skip a film"),
            new Line("1 - 4", "Pick a piece or an answer"),
            new Line("A - D", "Answer a question"),
            new Line("7 - 0", "The right player in the last duel"),
            new Line("P", "Use the power of the guardian"),
            new Line("T", "Turn back time in the Hunt"),
            new Line("K", "Board key or game log"),
            new Line("S", "Speed of the computer"),
            new Line("X", "X-ray of the code"),
            new Line("L", "The look of iteration 3"),
            new Line("Esc", "Pause and go on"));

    static List<Line> anywhere() {
        return List.of(
                new Line("H", "This card"),
                new Line(MainFrame.commandKey() + "+J", "Show a moment"),
                new Line(MainFrame.commandKey() + "+O", "Main menu: open a saved picture"),
                new Line("F11", "Fullscreen or window"));
    }

    private static final int W = 1000;
    private static final int ROW = 38;
    private static final int HEAD = 96;
    /** A heading takes this much of the height of its part. */
    private static final int TITLE = 40;
    private static final int H = HEAD + TITLE + ROW * GAME.size() + 76;
    private static final int SIDE = 40;
    private static final int COLUMN = (W - 2 * SIDE) / 2;
    private static final int KEY = 92;
    private static final Color CAP = new Color(255, 220, 150, 30);
    private static final Color EDGE = new Color(217, 164, 65, 150);

    ControlsCard() {
        super(AccessibleRole.PANEL, "Controls", W, H);
        StringBuilder all = new StringBuilder();
        for (List<Line> part : List.of(MOUSE, GAME, anywhere())) {
            part.forEach(line -> all.append(Words.say(line.key())).append(": ").append(Words.say(line.text())).append(". "));
        }
        getAccessibleContext().setAccessibleDescription(all.toString().trim());
    }

    @Override
    void pressed(int code) {
        if (code == KeyEvent.VK_H) {
            close();
        }
    }

    @Override
    void paintRows(Graphics2D g) {
        int y = part(g, "Mouse", MOUSE, left() + SIDE, top() + HEAD);
        part(g, "Anywhere", anywhere(), left() + SIDE, y + ROW / 2);
        part(g, "Keys in a game", GAME, left() + SIDE + COLUMN, top() + HEAD);
        g.setColor(new Color(255, 220, 150, 40));
        g.fillRect(left() + W / 2 - 8, top() + HEAD + 8, 1, H - HEAD - 80);
        middle(g, "H or Esc closes", Theme.ui(600, 13f), Theme.CHALK_DIM, top() + H - 42);
    }

    /** One of the three parts; returns where the next one can begin. */
    private int part(Graphics2D g, String title, List<Line> lines, int x, int y) {
        fit(g, title, Theme.display(900, 20f), Theme.GOLD, x + 8, y + 22, COLUMN - 24);
        int at = y + TITLE;
        for (Line line : lines) {
            g.setColor(CAP);
            g.fillRoundRect(x + 8, at + 3, KEY, ROW - 8, 10, 10);
            g.setColor(EDGE);
            g.drawRoundRect(x + 8, at + 3, KEY, ROW - 8, 10, 10);
            key(g, line.key(), x + 8, at + 24);
            fit(g, line.text(), Theme.ui(600, 16f), Theme.CHALK, x + KEY + 24, at + 24, COLUMN - KEY - 40);
            at += ROW;
        }
        return at;
    }

    /** The name of a key stands in the middle of its cap. */
    private static void key(Graphics2D g, String key, int x, int y) {
        Font font = Theme.ui(700, 15f);
        while (Words.width(g.getFontMetrics(font), key) > KEY - 10 && font.getSize2D() > 9) {
            font = font.deriveFont(font.getSize2D() - 0.5f);
        }
        g.setFont(font);
        g.setColor(Theme.GOLD);
        Words.draw(g, key, x + (KEY - Words.width(g.getFontMetrics(), key)) / 2.0, y);
    }
}
