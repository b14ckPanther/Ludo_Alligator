package View.ui;

import View.ui.Icons.Icon;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * "Leave Ludo?": asked before the game closes, from the Exit button, the
 * window's close button or Cmd+Q. Leave closes the game, Stay or Esc goes
 * back. It lies over the whole window (as the window's glass pane).
 *
 * <p>Started with {@code -Dconfirm.exit=false} the game closes without asking
 * (for scripts and tests).
 */
public final class LeaveDialog extends JComponent {
    private static final int CARD_WIDTH = 440;
    static final String TITLE = "Leave Ludo?";

    private GameButton leave;
    private GameButton stay;
    private javax.swing.JTextArea text;
    /** The language and the text size the card was made with. */
    private Settings.Language writtenIn;
    private Settings.TextSize builtWith;
    private Runnable onLeave;
    private Component focusBefore;

    /** True if the player should be asked before the game closes. */
    public static boolean asks() {
        return asks(System.getProperty("confirm.exit"));
    }

    static boolean asks(String property) {
        return property == null || !property.trim().equalsIgnoreCase("false");
    }

    /**
     * The text under the title. {@code warning} is what the current screen
     * would lose (a running game), or null.
     */
    public static String message(String warning) {
        String base = "The game will close.";
        return warning == null || warning.isBlank() ? base : base + " " + warning.trim();
    }

    public LeaveDialog() {
        setOpaque(false);
        setVisible(false);
        setLayout(new GridBagLayout());
        setFocusCycleRoot(true);
        // clicks don't reach the screen behind; a click outside the card is Stay
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getComponent() == LeaveDialog.this) {
                    close();
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() { });
        registerKeyboardAction(e -> close(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        build();
    }

    /** Makes the card. The window is kept while the game runs, so it is made again after a change in Options. */
    private void build() {
        removeAll();
        writtenIn = Settings.language();
        builtWith = Settings.textSize();
        leave = new GameButton("Leave", Icon.LOGOUT, GameButton.Variant.DANGER).size(46, 15f);
        stay = new GameButton("Stay", Icon.BACK, GameButton.Variant.SECONDARY).size(46, 15f);
        getAccessibleContext().setAccessibleName(Words.say(TITLE));

        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Theme.quality(g0);
                Glass.paint(g, getWidth(), getHeight(), 28);
                g.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(CARD_WIDTH, super.getPreferredSize().height);
            }

            @Override
            public Dimension getMinimumSize() {
                return getPreferredSize();
            }
        };
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(26, 30, 24, 30));
        add(card, Text.label(TITLE, Theme.display(900, 26f), Theme.CHALK), 8);
        text = Text.wrapping(message(null), Theme.ui(500, 15f), Theme.CHALK_DIM, CARD_WIDTH - 60);
        add(card, text, 22);

        // Stay and Leave side by side, the same size
        JPanel buttons = new JPanel(new java.awt.GridLayout(1, 2, 12, 0));
        buttons.setOpaque(false);
        Dimension row = new Dimension(CARD_WIDTH - 60, 46);
        buttons.setPreferredSize(row);
        buttons.setMaximumSize(row);
        stay.onClick(this::close);
        leave.onClick(this::confirm);
        buttons.add(stay);
        buttons.add(leave);
        add(card, buttons, 0);
        add(card);
        Turned.round(card);
    }

    private static void add(JPanel card, JComponent part, int gapAfter) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(part);
        if (gapAfter > 0) {
            card.add(Box.createVerticalStrut(gapAfter));
        }
    }

    /** Asks the question. {@code leave} runs if the player picks Leave. */
    public void open(String warning, Runnable leave) {
        if (writtenIn != Settings.language() || builtWith != Settings.textSize()) {
            build();
        }
        onLeave = leave;
        text.setText(message(warning));
        getAccessibleContext().setAccessibleDescription(Words.say(message(warning)));
        focusBefore = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        setVisible(true);
        revalidate();
        repaint();
        // Enter on Leave closes the game; Tab goes to Stay, Esc anywhere stays
        this.leave.requestFocusInWindow();
    }

    public boolean isOpen() {
        return isVisible();
    }

    /** Stay: back to where the player was. */
    public void close() {
        setVisible(false);
        onLeave = null;
        if (focusBefore != null && focusBefore.isShowing()) {
            focusBefore.requestFocusInWindow();
        }
        focusBefore = null;
    }

    private void confirm() {
        Runnable action = onLeave;
        setVisible(false);
        onLeave = null;
        if (action != null) {
            action.run();
        }
    }

    GameButton leaveButton() {
        return leave;
    }

    GameButton stayButton() {
        return stay;
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override public AccessibleRole getAccessibleRole() { return AccessibleRole.ALERT; }
            };
        }
        return accessibleContext;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(new Color(12, 6, 2, 170)); // dim the window behind the card
        g.fillRect(0, 0, getWidth(), getHeight());
        g.dispose();
    }
}
