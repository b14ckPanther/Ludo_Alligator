package View.screens;

import View.MainFrame;
import View.Screen;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Surface;
import View.ui.Text;
import View.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * A short guide for new players (US-16, USE-1): the goal, a turn, the
 * squares, the dice of each level, questions, surprises and blocks. It is
 * opened from the Home screen and can be read with the mouse only (USE-2).
 */
public final class HowToPlayScreen extends Screen {
    private static final String[][] PARTS = {
        {"The goal", "Bring all four of your pieces from your castle round the board and into the "
                + "middle. The first player to do it wins; the others play on for the next places."},
        {"Your turn", "Press Roll the dice (or Space). Pieces that can move glow: hover one to see where it "
                + "lands, then click it. A six brings a piece out of the castle and gives another roll, "
                + "but a third six in a row is cancelled."},
        {"Capture and safe squares", "End your move on a single opponent piece to send it back to its castle. "
                + "Pieces on a start (#) square, a star or in a home column are safe."},
        {"Double Blocks", "Two of your pieces on one square make a block: other players can't land on it or "
                + "pass it. If that is their only move, they stop right before it."},
        {"The levels", "Easy: the classic board and one die. Medium: an outer ring and a Boost die (1-3). "
                + "Hard: two outer rings and an UltraBoost die (1-6). With the second die you move "
                + "step x (second die - 1), so a 1 on it means no move. In the home column only the step die counts."},
        {"Question squares (?)", "On Medium and Hard, a question opens when you land on one. Green is easy, "
                + "yellow medium, red hard. A right answer moves you 1, 2 or 3 squares forward, a wrong one "
                + "the same back. You have 45 seconds."},
        {"Surprise squares (gift)", "On Medium and Hard, a card turns over: straight to the finish, push an opponent back, back to "
                + "the castle, 3 squares back, lose your next turn, or an extra UltraBoost roll."},
        {"Help while playing", "Hover any square to see what it does. The Board key button lists all squares. "
                + "Esc or the pause button stops the game and the clock."},
    };

    public HowToPlayScreen(Runnable onBack) {
        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 22, 48, 28, 48));

        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        backWrap.setOpaque(false);
        backWrap.add(new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack));
        header.add(backWrap, BorderLayout.WEST);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(Text.label("How to play", Theme.display(900, 38f), Theme.CHALK));
        titles.add(Text.label("Everything a new player needs for the first game.", Theme.ui(500, 16f), Theme.CHALK_DIM));
        header.add(titles, BorderLayout.CENTER);
        root.add(header, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, 2, 16, 16));
        grid.setOpaque(false);
        for (String[] part : PARTS) {
            grid.add(card(part[0], part[1]));
        }
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(grid, BorderLayout.NORTH);
        root.add(Text.scroll(wrap), BorderLayout.CENTER);
        add(root, BorderLayout.CENTER);
    }

    private static Surface card(String title, String text) {
        Surface card = new Surface(new BorderLayout(), 22);
        card.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        var head = Text.label(title, Theme.ui(700, 16f), Theme.CHALK);
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(head);
        body.add(Box.createVerticalStrut(8));
        JTextArea area = Text.wrapping(text, Theme.ui(500, 14f), Theme.CHALK_DIM, 520);
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(area);
        card.add(body, BorderLayout.NORTH);
        card.setPreferredSize(new Dimension(560, 150));
        return card;
    }
}
