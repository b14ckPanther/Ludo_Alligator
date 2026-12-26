package View.ui;

import View.ui.Icons.Icon;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.util.List;

/**
 * The Options panel, opened from the Home screen. Five parts, picked with
 * the tabs at the top:
 * <ul>
 *   <li>Sound: the volume of the effects and the music.</li>
 *   <li>Graphics: Auto, High or Low quality, full or reduced animations.</li>
 *   <li>Board: the courtyard, Bab al-Hara at sunset or the coffeehouse.</li>
 *   <li>Game: the turn timer.</li>
 *   <li>Display: fullscreen or a window.</li>
 * </ul>
 * Every option works at once and is kept for the next run. Esc, Done or a
 * click outside closes the panel.
 */
public final class OptionsCard extends JComponent {
    private static final int CARD_WIDTH = 480;

    /** The parts of the panel, in the order of the tabs. */
    public enum Section {
        SOUND("Sound"), GRAPHICS("Graphics"), BOARD("Board"), GAME("Game"), DISPLAY("Display");

        private final String title;

        Section(String title) { this.title = title; }

        public String title() { return title; }
    }

    private final VolumeSlider effects = new VolumeSlider(Icon.SOUND, "Effects", Sfx.get().effectsVolume(), v -> {
        Sfx.get().setEffectsVolume(v);
        Sfx.get().play(Sfx.Sound.CLICK); // so you hear how loud it is
    });
    private final VolumeSlider music = new VolumeSlider(Icon.MUSIC, "Music", Sfx.get().musicVolume(),
            v -> Sfx.get().setMusicVolume(v));
    private final Segmented<Section> tabs = new Segmented<>(List.of(Section.values()), Section::title, Section.SOUND);
    private final Segmented<Settings.Graphics> quality = new Segmented<>(List.of(Settings.Graphics.values()),
            OptionsCard::title, Settings.graphics());
    /** What Auto does on this computer. */
    private final JLabel auto = Text.label(" ", Theme.ui(700, 13.5f), Theme.GOLD);
    private final Segmented<Settings.Motion> motion = new Segmented<>(List.of(Settings.Motion.values()),
            m -> m == Settings.Motion.FULL ? "Full" : "Reduced", Settings.motion());
    private final Segmented<Settings.Window> window = new Segmented<>(List.of(Settings.Window.values()),
            w -> w == Settings.Window.FULLSCREEN ? "Fullscreen" : "Windowed", Settings.window());
    private final Segmented<Settings.Board> board = new Segmented<>(List.of(Settings.Board.values()),
            Settings.Board::title, Settings.board());
    private final Segmented<Settings.TurnTime> turnTime = new Segmented<>(List.of(Settings.TurnTime.values()),
            Settings.TurnTime::title, Settings.turnTime());
    private final CardLayout pages = new CardLayout();
    private final JPanel body = new JPanel(pages);
    private final Runnable follow = this::follow;
    private Section section = Section.SOUND;

    public OptionsCard() {
        setOpaque(false);
        setVisible(false);
        setLayout(new GridBagLayout());
        // Tab stays inside the panel while it is open
        setFocusCycleRoot(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.getComponent() == OptionsCard.this) {
                    close();
                }
            }
        });
        registerKeyboardAction(e -> close(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);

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

            @Override
            public AccessibleContext getAccessibleContext() {
                AccessibleContext context = super.getAccessibleContext();
                context.setAccessibleName("Options");
                return context;
            }
        };
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        JPanel heading = row();
        heading.add(new Mark(Icon.GEAR, 26));
        heading.add(Box.createHorizontalStrut(10));
        heading.add(Text.label("Options", Theme.display(900, 24f), Theme.CHALK));
        add(card, heading, 14);

        tabs.getAccessibleContext().setAccessibleName("Options sections");
        tabs.onChange(this::show);
        add(card, tabs, 18);

        body.setOpaque(false);
        body.add(soundPage(), Section.SOUND.name());
        body.add(graphicsPage(), Section.GRAPHICS.name());
        body.add(boardPage(), Section.BOARD.name());
        body.add(gamePage(), Section.GAME.name());
        body.add(displayPage(), Section.DISPLAY.name());
        add(card, body, 18);

        GameButton done = new GameButton("Done", Icon.CHECK, GameButton.Variant.PRIMARY).size(42, 15f)
                .onClick(this::close);
        add(card, done, 0);
        add(card);
    }

    private JPanel soundPage() {
        JPanel page = page();
        add(page, hint("Drag a bar or use the arrow keys."), 16);
        add(page, effects, 8);
        add(page, music, 0);
        return page;
    }

    private JPanel graphicsPage() {
        JPanel page = page();
        quality.getAccessibleContext().setAccessibleName("Graphics quality");
        quality.getAccessibleContext().setAccessibleDescription("Auto makes the game lighter on a slow computer. "
                + "Low turns off the moving room, glass, sparks, scenes and long animations");
        quality.onChange(Settings::setGraphics);
        add(page, name("Quality"), 8);
        add(page, quality, 6);
        add(page, hint("Auto shows everything, and lets the rooms stand still if this computer is too slow. "
                + "Low also leaves out the glass, the scenes, sparks and confetti."), 6);
        add(page, auto, 16);
        motion.getAccessibleContext().setAccessibleName("Animations");
        motion.onChange(Settings::setMotion);
        add(page, name("Animations"), 8);
        add(page, motion, 6);
        add(page, hint("Reduced makes every movement very short."), 0);
        return page;
    }

    private static String title(Settings.Graphics quality) {
        return switch (quality) {
            case AUTO -> "Auto";
            case HIGH -> "High";
            case LOW -> "Low";
        };
    }

    private JPanel boardPage() {
        JPanel page = page();
        board.getAccessibleContext().setAccessibleName("Board");
        board.onChange(Settings::setBoard);
        add(page, name("Board"), 8);
        add(page, board, 6);
        add(page, hint("The table the game is played on. The rules are the same on all three, "
                + "and the choice is used from the next game on."), 0);
        return page;
    }

    private JPanel gamePage() {
        JPanel page = page();
        turnTime.getAccessibleContext().setAccessibleName("Turn timer");
        turnTime.onChange(Settings::setTurnTime);
        add(page, name("Turn timer"), 8);
        add(page, turnTime, 6);
        add(page, hint("Time for each roll and each choice. When it runs out, the computer plays that one for you. "
                + "Questions keep their own 45 seconds."), 0);
        return page;
    }

    private JPanel displayPage() {
        JPanel page = page();
        window.getAccessibleContext().setAccessibleName("Window mode");
        window.onChange(Settings::setWindow);
        add(page, name("Window"), 8);
        add(page, window, 6);
        boolean mac = System.getProperty("os.name", "").toLowerCase().contains("mac");
        add(page, hint("F11" + (mac ? " or Control-Command-F" : "") + " switches at any time."), 0);
        return page;
    }

    /** Shows one part of the panel. */
    public void show(Section next) {
        section = next;
        tabs.setValue(next);
        pages.show(body, next.name());
        body.revalidate();
        repaint();
    }

    public Section section() {
        return section;
    }

    private static JPanel page() {
        JPanel page = new JPanel();
        page.setOpaque(false);
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        return page;
    }

    private static JPanel row() {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        return row;
    }

    private static JLabel name(String text) {
        return Text.label(text, Theme.ui(700, 15f), Theme.CHALK);
    }

    private static JComponent hint(String text) {
        return Text.wrapping(text, Theme.ui(500, 13.5f), Theme.CHALK_DIM, CARD_WIDTH - 56);
    }

    private static void add(JPanel card, JComponent part, int gapAfter) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(part);
        if (gapAfter > 0) {
            card.add(Box.createVerticalStrut(gapAfter));
        }
    }

    /** The options can change elsewhere too (F11): the panel shows what is set now. */
    private void follow() {
        quality.setValue(Settings.graphics());
        auto.setText(Settings.graphics() != Settings.Graphics.AUTO ? " "
                : AutoGraphics.light() ? "Auto now: lighter, the rooms stand still" : "Auto now: everything is shown");
        motion.setValue(Settings.motion());
        window.setValue(Settings.window());
        board.setValue(Settings.board());
        turnTime.setValue(Settings.turnTime());
        repaint();
    }

    public void open() {
        effects.setValue(Sfx.get().effectsVolume(), false);
        music.setValue(Sfx.get().musicVolume(), false);
        follow();
        Settings.onChange(follow);
        setVisible(true);
        revalidate();
        repaint();
        tabs.requestFocusInWindow();
    }

    public void close() {
        Settings.removeListener(follow);
        setVisible(false);
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override public AccessibleRole getAccessibleRole() { return AccessibleRole.DIALOG; }
            };
            accessibleContext.setAccessibleName("Options");
        }
        return accessibleContext;
    }

    /** A small icon in front of the title. */
    private static final class Mark extends JComponent {
        private final Icon icon;

        Mark(Icon icon, int size) {
            this.icon = icon;
            Dimension d = new Dimension(size, size);
            setPreferredSize(d);
            setMaximumSize(d);
            setMinimumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Icons.draw(g, icon, 0, 0, getWidth(), Theme.GOLD);
            g.dispose();
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(new Color(12, 6, 2, Quality.low() ? 170 : 150)); // dim the screen behind the card
        g.fillRect(0, 0, getWidth(), getHeight());
        g.dispose();
    }
}
