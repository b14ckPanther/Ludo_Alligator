package View.ui;

import View.ui.Icons.Icon;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.geom.RoundRectangle2D;

/**
 * A card over the screen to set the volume of the sound effects and the music.
 * Opened from the Home screen; Esc, Done or a click outside closes it.
 */
public final class SoundCard extends JComponent {
    private static final int CARD_WIDTH = 420;

    private final VolumeSlider effects = new VolumeSlider(Icon.SOUND, "Effects", Sfx.get().effectsVolume(), v -> {
        Sfx.get().setEffectsVolume(v);
        Sfx.get().play(Sfx.Sound.CLICK); // so you hear how loud it is
    });
    private final VolumeSlider music = new VolumeSlider(Icon.MUSIC, "Music", Sfx.get().musicVolume(),
            v -> Sfx.get().setMusicVolume(v));

    public SoundCard() {
        setOpaque(false);
        setVisible(false);
        setLayout(new GridBagLayout());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getComponent() == SoundCard.this) {
                    close();
                }
            }
        });
        registerKeyboardAction(e -> close(), javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                WHEN_IN_FOCUSED_WINDOW);

        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Theme.quality(g0);
                RoundRectangle2D shape = new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 26, 26);
                g.setColor(new Color(0, 0, 0, 120));
                g.fill(new RoundRectangle2D.Double(0, 6, getWidth(), getHeight(), 26, 26));
                g.setColor(Theme.INK_2);
                g.fill(shape);
                g.setColor(Theme.LINE_STRONG);
                g.draw(shape);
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
        card.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));
        JLabel title = Text.label("Sound", Theme.display(900, 24f), Theme.CHALK);
        add(card, title, 6);
        add(card, Text.label("Drag a bar or use the arrow keys.", Theme.ui(500, 13.5f), Theme.CHALK_DIM), 16);
        add(card, effects, 8);
        add(card, music, 20);
        GameButton done = new GameButton("Done", Icon.CHECK, GameButton.Variant.PRIMARY).size(42, 15f)
                .onClick(this::close);
        add(card, done, 0);
        add(card);
    }

    private static void add(JPanel card, JComponent part, int gapAfter) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(part);
        if (gapAfter > 0) {
            card.add(Box.createVerticalStrut(gapAfter));
        }
    }

    public void open() {
        effects.setValue(Sfx.get().effectsVolume(), false);
        music.setValue(Sfx.get().musicVolume(), false);
        setVisible(true);
        revalidate();
        repaint();
        effects.requestFocusInWindow();
    }

    public void close() {
        setVisible(false);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(new Color(2, 10, 12, 150)); // dim the screen behind the card
        g.fillRect(0, 0, getWidth(), getHeight());
        g.dispose();
    }
}
