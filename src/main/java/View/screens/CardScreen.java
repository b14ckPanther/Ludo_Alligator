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
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;

/**
 * A screen with one card in the middle: title, short text, the form, and an
 * error line under it. Used by the admin screens.
 */
abstract class CardScreen extends Screen {
    protected final JLabel error = Text.label(" ", Theme.ui(600, 14f), Theme.DANGER);
    private final JPanel body = new JPanel();

    protected CardScreen(String backText, Runnable onBack, String title, String subtitle) {
        JPanel root = new JPanel(new BorderLayout());
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 22, 48, 28, 48));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        top.setOpaque(false);
        top.add(new GameButton(backText, Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack));
        root.add(top, BorderLayout.NORTH);

        Surface card = new Surface(new BorderLayout(), 28);
        card.setBorder(BorderFactory.createEmptyBorder(30, 34, 26, 34));
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        addRow(Text.label(title, Theme.display(900, 26f), Theme.CHALK));
        addGap(6);
        // give the text its width first, so it knows how many lines it needs
        JTextArea sub = Text.wrapping(subtitle, Theme.ui(500, 15f), Theme.CHALK_DIM, 400);
        sub.setSize(400, Short.MAX_VALUE);
        sub.setPreferredSize(new Dimension(400, sub.getPreferredSize().height));
        addRow(sub);
        addGap(22);
        card.add(body, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(470, card.getPreferredSize().height));

        JPanel middle = new JPanel(new GridBagLayout());
        middle.setOpaque(false);
        middle.add(card);
        root.add(middle, BorderLayout.CENTER);
        add(root, BorderLayout.CENTER);
    }

    protected final void addRow(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        body.add(c);
    }

    protected final void addGap(int height) {
        body.add(Box.createVerticalStrut(height));
    }

    /** A small label above a field. */
    protected final void addLabel(String text) {
        addRow(Text.label(text, Theme.ui(700, 13f), Theme.CHALK_DIM));
        addGap(6);
    }

    /** Puts the error line and the buttons at the bottom of the card. */
    protected final void addFooter(JComponent... buttons) {
        addGap(8);
        addRow(error);
        addGap(14);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        for (int i = 0; i < buttons.length; i++) {
            if (i > 0) {
                row.add(Box.createHorizontalStrut(10));
            }
            row.add(buttons[i]);
        }
        addRow(row);
    }

    /** Makes the card take its final size once all rows are in. */
    protected final void done() {
        body.revalidate();
        Component card = body.getParent();
        card.setPreferredSize(null);
        Dimension d = card.getPreferredSize();
        card.setPreferredSize(new Dimension(470, d.height));
    }
}
