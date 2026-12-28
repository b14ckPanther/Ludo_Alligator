package View.game;

import View.ui.OldLook;
import View.ui.Turned;
import View.Screen;
import View.ui.GameButton;
import View.ui.Sfx;
import View.ui.VolumeSlider;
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
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.geom.RoundRectangle2D;
import java.util.function.BooleanSupplier;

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
    private final GameButton sound = new GameButton("", Icon.SOUND, GameButton.Variant.SECONDARY);
    private final GameButton music = new GameButton("", Icon.MUSIC, GameButton.Variant.SECONDARY);
    private final JPanel sounds = new JPanel();
    private final VolumeSlider effectsVolume = new VolumeSlider(Icon.SOUND, "Effects", Sfx.get().effectsVolume(), v -> {
        Sfx.get().setEffectsVolume(v);
        Sfx.get().play(Sfx.Sound.CLICK);
    });
    private final VolumeSlider musicVolume = new VolumeSlider(Icon.MUSIC, "Music", Sfx.get().musicVolume(),
            v -> Sfx.get().setMusicVolume(v));
    private final GameButton picture = new GameButton("Save as a picture", Icon.CHECK, GameButton.Variant.SECONDARY);
    private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    /** True while the game can be put into a picture. */
    private BooleanSupplier canKeep = () -> false;
    private boolean confirming;
    private final BooleanSupplier kept;
    private String quitWords;

    /** @param kept true if the game can be continued later (not while the players still roll for the start) */
    PauseMenu(BooleanSupplier kept, Runnable onResume, Runnable onQuit) {
        this.kept = kept;
        setOpaque(false);
        setVisible(false);
        setLayout(new GridBagLayout());
        // the keys stay in the menu while it is open
        setFocusCycleRoot(true);
        // clicks outside the card must not reach the board under it
        addMouseListener(new MouseAdapter() { });

        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(26, 28, 24, 28));
        addPart(title, 8);
        addPart(text, 16);
        // sound effects and music on or off (US-20)
        sounds.setOpaque(false);
        sounds.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        sounds.add(sound);
        sounds.add(Box.createHorizontalStrut(10));
        sounds.add(music);
        for (GameButton b : new GameButton[]{sound, music}) {
            b.size(36, 13.5f);
        }
        sound.onClick(() -> {
            Sfx.get().setEffectsOn(!Sfx.get().effectsOn());
            showSoundState();
        });
        music.onClick(() -> {
            Sfx.get().setMusicOn(!Sfx.get().musicOn());
            showSoundState();
        });
        showSoundState();
        addPart(sounds, 12);
        addPart(effectsVolume, 4);
        addPart(musicVolume, 14);
        addPart(picture.size(40, 14f), 16);
        buttons.setOpaque(false);
        for (GameButton b : new GameButton[]{resume, quit, quitYes, quitNo}) {
            b.size(44, 15f);
        }
        addPart(buttons, 0);
        add(card);
        Turned.round(card);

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

    private void showSoundState() {
        boolean fx = Sfx.get().effectsOn();
        boolean tune = Sfx.get().musicOn();
        sound.setText(fx ? "Sound on" : "Sound off");
        sound.setIcon(fx ? Icon.SOUND : Icon.SOUND_OFF);
        music.setText(tune ? "Music on" : "Music off");
        music.setIcon(tune ? Icon.MUSIC : Icon.MUSIC_OFF);
    }

    void open() {
        showSoundState();
        effectsVolume.setValue(Sfx.get().effectsVolume(), false);
        musicVolume.setValue(Sfx.get().musicVolume(), false);
        confirm(false);
        setVisible(true);
        resume.requestFocusInWindow();
    }

    void close() {
        if (!isVisible()) {
            return;
        }
        setVisible(false);
        Container game = SwingUtilities.getAncestorOfClass(Screen.class, this);
        if (game != null) {
            game.requestFocusInWindow(); // Space rolls the dice again
        }
    }

    /** Y: quits, but only after Quit asked. */
    void quitIfAsked() {
        if (isVisible() && confirming) {
            quitYes.press();
        }
    }

    boolean isConfirmingQuit() {
        return confirming;
    }

    /** Offers to save the game as a picture, whenever {@code can} says so. */
    void offerPicture(BooleanSupplier can, Runnable save) {
        canKeep = can;
        picture.onClick(save);
    }

    /** What became of the picture; it stands there until the menu changes. */
    void say(String words) {
        text.setText(words);
        revalidate();
        repaint();
    }

    GameButton pictureButton() {
        return picture;
    }

    /** What the menu says about quitting, in a mode that is never saved. */
    void whenQuit(String words) {
        quitWords = words;
    }

    private String aboutQuit() {
        if (quitWords != null) {
            return quitWords;
        }
        return kept.getAsBoolean()
                ? "The game is kept, and Continue on Home goes on from here. Y quits, Esc keeps playing."
                : "The game didn't start yet, so there is nothing to keep. Y quits, Esc keeps playing.";
    }

    /** Switches between the menu and the "are you sure" step for Quit. */
    void confirm(boolean on) {
        confirming = on;
        title.setText(on ? "Quit this game?" : "Game paused");
        text.setText(on
                ? aboutQuit()
                : "The clock is stopped. Esc goes on, Q quits.");
        sounds.setVisible(!on);
        effectsVolume.setVisible(!on);
        musicVolume.setVisible(!on);
        picture.setVisible(!on && quitWords == null && canKeep.getAsBoolean());
        buttons.removeAll();
        buttons.add(on ? quitYes : resume);
        buttons.add(Box.createHorizontalStrut(10));
        buttons.add(on ? quitNo : quit);
        revalidate();
        repaint();
        (on ? quitNo : resume).requestFocusInWindow();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setColor(OldLook.or(new Color(3, 12, 14, 170), new Color(14, 7, 3, 170)));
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
