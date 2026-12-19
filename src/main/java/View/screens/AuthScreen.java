package View.screens;

import View.ui.Icons.Icon;
import View.ui.LockEmblem;
import View.ui.Text;
import View.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;

/**
 * The look the admin sign-in and the new password screen share: a narrow
 * glass card in the night room with the round emblem on its top edge, a
 * title, and the rows of the form under it. Esc does the same as the Back
 * button.
 */
abstract class AuthScreen extends NightScreen {
    private static final int CARD_W = 460;
    private static final int PAD_X = 36;
    /** The width the rows inside the card get. */
    protected static final int ROW_W = CARD_W - 2 * PAD_X;

    protected final LockEmblem emblem;
    private final JPanel body = new JPanel();

    /**
     * @param hintParts the help line under the card; every second part is shown stronger
     */
    protected AuthScreen(String backText, Runnable onBack, LockEmblem.Glyph glyph, String title, String subtitle,
                         Icon hintIcon, String... hintParts) {
        super(backText, Icon.BACK, onBack, true);
        emblem = new LockEmblem(glyph);
        // the emblem turns red and green here, and its light on the card with it
        setEmblem(emblem, true);
        setHint(hintIcon, hintParts);

        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel heading = Text.label(title, Theme.display(900, 25f), Theme.CHALK);
        heading.setBorder(BorderFactory.createEmptyBorder());
        heading.setHorizontalAlignment(SwingConstants.CENTER);
        addRow(heading);
        addGap(8);
        Note sub = new Note(Theme.ui(500, 15f));
        sub.say(Note.Kind.PLAIN, subtitle);
        addRow(sub);
        addGap(22);
        card().setBorder(BorderFactory.createEmptyBorder(EMBLEM_ABOVE + 6, PAD_X, 30, PAD_X));
        card().add(body, BorderLayout.CENTER);
    }

    @Override
    protected int cardWidth() {
        return CARD_W;
    }

    protected final void addRow(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        body.add(c);
    }

    protected final void addGap(int height) {
        body.add(Box.createVerticalStrut(height));
    }

    /** A wrong try: the card shakes from side to side, together with the emblem. */
    protected final void shakeCard() {
        emblem.wrong();
        shake();
    }
}
