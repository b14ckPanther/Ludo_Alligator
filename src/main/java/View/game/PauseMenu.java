package View.game;

import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Text;
import View.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.geom.RoundRectangle2D;

/**
 * The pause menu over the board (P-CTL-2): Resume and Quit. Quit asks a
 * second time, because the game can't be continued after it.
 */
final class PauseMenu extends JComponent {
    private static final int CARD_WIDTH = 440;

    private final JPanel card = new JPanel() {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(CARD_WIDTH, super.getPreferredSize().height);
        }
    };
    private final JLabel title = Text.label("Game paused", Theme.display(900, 26f), Theme.CHALK);
    private final JTextArea text = Text.wrapping(" ", Theme.ui(500, 14.5f), Theme.CHALK_DIM, CARD_WIDTH - 56);
    private final GameButton resume = new GameButton("Resume", Icon.PLAY, GameButton.Variant.PRIMARY);
    private final GameButton quit = new GameButton("Quit game", Icon.CLOSE, GameButton.Variant.SECONDARY);
    private final GameButton quitYes = new GameButton("Yes, quit", Icon.CLOSE, GameButton.Variant.DANGER);
    private final GameButton quitNo = new GameButton("Keep playing", Icon.PLAY, GameButton.Variant.SECONDARY);
    private boolean confirming;

    PauseMenu(Runnable onResume, Runnable onQuit) {
        setOpaque(false);
        setVisible(false);
        setLayout(new GridBagLayout());
        // clicks outside the card must not reach the board under it
        addMouseListener(new MouseAdapter() { });

        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(26, 28, 24, 28));
        addPart(title, 8);
        addPart(text, 20);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        for (GameButton b : new GameButton[]{resume, quit, quitYes, quitNo}) {
            b.size(44, 15f);
            b.setFocusable(false); // Space and Enter stay with the game screen
            buttons.add(b);
            buttons.add(Box.createHorizontalStrut(10));
        }
        addPart(buttons, 0);
        add(card);

        resume.onClick(onResume);
        quit.onClick(() -> confirm(true));
        quitNo.onClick(() -> confirm(false));
        quitYes.onClick(onQuit);
    }

    private void addPart(JComponent part, int gapAfter) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(part);
        if (gapAfter > 0) {
            card.add(Box.createVerticalStrut(gapAfter));
        }
    }

    void open() {
        confirm(false);
        setVisible(true);
    }

    void close() {
        setVisible(false);
    }

    boolean isConfirmingQuit() {
        return confirming;
    }

    /** Switches between the menu and the "are you sure" step for Quit. */
    void confirm(boolean on) {
        confirming = on;
        title.setText(on ? "Quit this game?" : "Game paused");
        text.setText(on
                ? "The game ends now and is not saved to the history. This can't be undone."
                : "The clock is stopped. Press Esc or Resume to go on.");
        resume.setVisible(!on);
        quit.setVisible(!on);
        quitYes.setVisible(on);
        quitNo.setVisible(on);
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setColor(new Color(3, 12, 14, 170));
        g.fillRect(0, 0, getWidth(), getHeight());
        RoundRectangle2D shape = new RoundRectangle2D.Double(card.getX() + 0.5, card.getY() + 0.5,
                card.getWidth() - 1, card.getHeight() - 1, 26, 26);
        g.setColor(Theme.INK_2);
        g.fill(shape);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(confirming ? Theme.alpha(Theme.DANGER, 0.6f) : Theme.LINE_STRONG);
        g.draw(shape);
        g.dispose();
    }
}
