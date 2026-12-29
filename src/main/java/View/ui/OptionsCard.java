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
import javax.swing.Scrollable;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.JScrollPane;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Options panel, opened from the Home screen. Six parts, picked with
 * the tabs at the top:
 * <ul>
 *   <li>Sound: the volume of the effects and the music.</li>
 *   <li>Graphics: Auto, High or Low quality, full or reduced animations.</li>
 *   <li>Board: the courtyard, Bab al-Hara at sunset or the coffeehouse.</li>
 *   <li>Scenes: anime scenes, subtitles and trailer on or off.</li>
 *   <li>Game: the turn timer and the tips.</li>
 *   <li>Display: fullscreen or a window.</li>
 * </ul>
 * Every option works at once and is kept for the next run. Esc, Done or a
 * click outside closes the panel.
 */
public final class OptionsCard extends JComponent {
    /** The height of everything on the panel but the page. */
    private static final int AROUND_PAGE = 246;
    private static final int CARD_WIDTH = 580;
    private static final int SWITCH_WIDTH = 150;
    /** The least room between what an option does and its switch. */
    private static final int SWITCH_GAP = 12;

    /** The parts of the panel, in the order of the tabs. */
    public enum Section {
        SOUND("Sound"), SCENES("Scenes"), GRAPHICS("Graphics"), BOARD("Board"), GAME("Game"), DISPLAY("Display");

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
    private final Segmented<Settings.Weather> weather = new Segmented<>(List.of(Settings.Weather.values()),
            Settings.Weather::title, Settings.weather());
    private final Segmented<Settings.TextSize> textSize = new Segmented<>(List.of(Settings.TextSize.values()),
            Settings.TextSize::title, Settings.textSize());
    private final Segmented<Settings.Language> language = new Segmented<>(List.of(Settings.Language.values()),
            Settings.Language::title, Settings.language());
    private final Map<Settings.Flag, Segmented<Boolean>> flags = new EnumMap<>(Settings.Flag.class);
    private final VolumeSlider voices = new VolumeSlider(Icon.USER, "Voices", Sfx.get().voicesVolume(),
            this::voicesMoved);
    /** Lets you hear a voice when the bar stands still, not at every step. */
    private final Timer sample = new Timer(280, e -> Sfx.get().playClip("lines/red-turn", 1.2f));
    private Runnable onClose = () -> { };
    private Runnable forgetTips = () -> { };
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

        JPanel card = panel();

        JPanel heading = row();
        heading.add(new Mark(Icon.GEAR, 26));
        heading.add(Box.createHorizontalStrut(10));
        heading.add(Text.label("Options", Theme.display(900, 24f), Theme.CHALK));
        add(card, heading, 14);

        tabs.getAccessibleContext().setAccessibleName(Words.say("Options sections"));
        tabs.onChange(this::show);
        add(card, tabs, 18);

        body.setOpaque(false);
        body.add(soundPage(), Section.SOUND.name());
        body.add(graphicsPage(), Section.GRAPHICS.name());
        body.add(fitting(scenesPage()), Section.SCENES.name());
        body.add(boardPage(), Section.BOARD.name());
        body.add(gamePage(), Section.GAME.name());
        body.add(fitting(displayPage()), Section.DISPLAY.name());
        add(card, body, 18);

        GameButton done = new GameButton("Done", Icon.CHECK, GameButton.Variant.PRIMARY).size(42, 15f)
                .onClick(this::close);
        add(card, done, 0);
        Turned.round(card);
        add(card);
    }

    /** The panel of glass that everything lies on. */
    private static JPanel panel() {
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
                context.setAccessibleName(Words.say("Options"));
                return context;
            }
        };
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));
        return card;
    }

    private JPanel soundPage() {
        JPanel page = page();
        add(page, hint("Drag a bar or use the arrow keys."), 16);
        add(page, effects, 8);
        add(page, music, 8);
        add(page, voices, 0);
        return page;
    }

    private JPanel graphicsPage() {
        JPanel page = page();
        quality.getAccessibleContext().setAccessibleName(Words.say("Graphics quality"));
        quality.getAccessibleContext().setAccessibleDescription(Words.say("Auto makes the game lighter on a slow computer. "
                + "Low turns off the moving room, glass, sparks, scenes and long animations"));
        quality.onChange(Settings::setGraphics);
        add(page, name("Quality"), 8);
        add(page, quality, 6);
        add(page, hint("Auto shows everything, and lets the rooms stand still if this computer is too slow. "
                + "Low also leaves out the glass, the scenes, sparks and confetti."), 6);
        add(page, auto, 16);
        motion.getAccessibleContext().setAccessibleName(Words.say("Animations"));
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

    private JPanel scenesPage() {
        JPanel page = page();
        flag(page, Settings.Flag.SCENES, "Anime scenes", "Off: the game goes on without scenes and films.");
        flag(page, Settings.Flag.FLIGHT, "Opening flight", "The camera flies over a board before its first game.");
        flag(page, Settings.Flag.BULLET_TIME, "Bullet time", "The first capture of a game in slow motion.");
        flag(page, Settings.Flag.FILM_CAMERA, "Film camera", "The camera follows the pieces and big moments.");
        flag(page, Settings.Flag.GUARDIANS, "Guardians", "Each one comes once in a game, on a six.");
        flag(page, Settings.Flag.DESKTOP, "Out of the window", "The alligator and the die may leave the game.");
        flag(page, Settings.Flag.SUBTITLES, "Subtitles", "The words in the scenes.");
        flag(page, Settings.Flag.TRAILER, "Trailer", "The film when the game opens.");
        return page;
    }

    /** A long page scrolls when the window is too low for it. */
    private JComponent fitting(JPanel page) {
        JScrollPane scroll = Text.dressed(new JScrollPane(page) {
            /** The panel hears it when a text on the page needs more or fewer lines. */
            @Override
            public boolean isValidateRoot() {
                return false;
            }
        });
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                body.revalidate();
            }
        });
        JPanel box = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension whole = page.getPreferredSize();
                int free = OptionsCard.this.getHeight() - AROUND_PAGE;
                return new Dimension(whole.width, free > 0 ? Math.min(whole.height, free) : whole.height);
            }
        };
        box.setOpaque(false);
        box.add(scroll);
        return box;
    }

    /** One option that is on or off, with its name, the switch and what it does. */
    private void flag(JPanel page, Settings.Flag flag, String title, String about) {
        Segmented<Boolean> choice = new Segmented<>(List.of(true, false), on -> on ? "On" : "Off", Settings.on(flag));
        choice.getAccessibleContext().setAccessibleName(Words.say(title));
        choice.onChange(on -> Settings.set(flag, on));
        flags.put(flag, choice);
        choice.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                choice.scrollRectToVisible(new Rectangle(0, -20, choice.getWidth(), choice.getHeight() + 40));
            }
        });
        JPanel texts = page();
        add(texts, name(title), 2);
        int room = CARD_WIDTH - 56 - SWITCH_GAP - SWITCH_WIDTH;
        add(texts, hint(about, room), 0);
        JPanel line = row();
        line.add(texts);
        line.add(Box.createRigidArea(new Dimension(SWITCH_GAP, 0)));
        line.add(Box.createHorizontalGlue());
        line.add(new JPanel(new BorderLayout()) {
            {
                setOpaque(false);
                add(choice);
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(SWITCH_WIDTH, super.getPreferredSize().height);
            }

            @Override
            public Dimension getMinimumSize() {
                return getPreferredSize();
            }

            @Override
            public Dimension getMaximumSize() {
                return getPreferredSize();
            }
        });
        add(page, line, 14);
    }

    private void voicesMoved(float volume) {
        Sfx.get().setVoicesVolume(volume);
        sample.setRepeats(false);
        sample.restart();
    }

    /** Runs when the panel closes, so the screen under it can follow. */
    public void onClose(Runnable action) {
        onClose = action;
    }

    /** What "Show the tips again" does; the tips belong to the game screen. */
    public void onForgetTips(Runnable action) {
        forgetTips = action;
    }

    private JPanel boardPage() {
        JPanel page = page();
        board.getAccessibleContext().setAccessibleName(Words.say("Board"));
        board.onChange(Settings::setBoard);
        add(page, name("Board"), 8);
        add(page, board, 6);
        add(page, hint("The table the game is played on. The rules are the same on all three, "
                + "and the choice is used from the next game on."), 18);
        weather.getAccessibleContext().setAccessibleName(Words.say("Weather"));
        weather.onChange(Settings::setWeather);
        add(page, name("Weather"), 8);
        add(page, weather, 6);
        add(page, hint("Only for the eyes and ears, from the next game on. The rules stay the same."), 0);
        return page;
    }

    private JPanel gamePage() {
        JPanel page = page();
        turnTime.getAccessibleContext().setAccessibleName(Words.say("Turn timer"));
        turnTime.onChange(Settings::setTurnTime);
        add(page, name("Turn timer"), 8);
        add(page, turnTime, 6);
        add(page, hint("Time for each roll and each choice. When it runs out, the computer plays that one for you. "
                + "Questions keep their own 45 seconds."), 18);
        flag(page, Settings.Flag.TIPS, "Tips", "Each one is shown once, the first time you need it.");
        GameButton again = new GameButton("Show the tips again", Icon.QUESTION, GameButton.Variant.SECONDARY).size(38, 13.5f);
        again.onClick(() -> {
            forgetTips.run();
            Settings.set(Settings.Flag.TIPS, true);
            again.setText("They will be shown again");
        });
        add(page, again, 0);
        return page;
    }

    private JPanel displayPage() {
        JPanel page = page();
        language.getAccessibleContext().setAccessibleName(Words.say("Language"));
        language.onChange(Settings::setLanguage);
        add(page, name("Language"), 8);
        add(page, language, 6);
        add(page, hint("The whole game and the words in the scenes change when you close this panel. The voices stay Japanese."), 16);
        window.getAccessibleContext().setAccessibleName(Words.say("Window mode"));
        window.onChange(Settings::setWindow);
        add(page, name("Window"), 8);
        add(page, window, 6);
        boolean mac = System.getProperty("os.name", "").toLowerCase().contains("mac");
        add(page, hint("F11" + (mac ? " or Control-Command-F" : "") + " switches at any time."), 16);
        textSize.getAccessibleContext().setAccessibleName(Words.say("Text size"));
        textSize.onChange(Settings::setTextSize);
        add(page, name("Text size"), 8);
        add(page, textSize, 6);
        add(page, hint("You see the new size when you close this panel."), 16);
        flag(page, Settings.Flag.HIGH_CONTRAST, "High contrast", "Brighter text and stronger lines.");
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
        JPanel page = new Page();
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
        return hint(text, CARD_WIDTH - 56);
    }

    private static JComponent hint(String text, int width) {
        JComponent area = Text.wrapping(text, Theme.ui(500, 13.5f), Theme.CHALK_DIM, width);
        area.setSize(width, Short.MAX_VALUE); // so it knows from the start how many lines it needs
        return area;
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
        weather.setValue(Settings.weather());
        textSize.setValue(Settings.textSize());
        language.setValue(Settings.language());
        flags.forEach((flag, choice) -> choice.setValue(Settings.on(flag)));
        repaint();
    }

    public void open() {
        effects.setValue(Sfx.get().effectsVolume(), false);
        music.setValue(Sfx.get().musicVolume(), false);
        voices.setValue(Sfx.get().voicesVolume(), false);
        follow();
        Settings.onChange(follow);
        setVisible(true);
        revalidate();
        repaint();
        tabs.requestFocusInWindow();
    }

    public void close() {
        boolean wasOpen = isVisible();
        Settings.removeListener(follow);
        sample.stop();
        setVisible(false);
        if (wasOpen) {
            onClose.run();
        }
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override public AccessibleRole getAccessibleRole() { return AccessibleRole.DIALOG; }
            };
            accessibleContext.setAccessibleName(Words.say("Options"));
        }
        return accessibleContext;
    }

    /** A page is never wider than the room it has, also when it scrolls. */
    private static final class Page extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }

        @Override public int getScrollableUnitIncrement(Rectangle seen, int orientation, int direction) { return 18; }

        @Override public int getScrollableBlockIncrement(Rectangle seen, int orientation, int direction) { return seen.height; }

        @Override public boolean getScrollableTracksViewportWidth() { return true; }

        @Override public boolean getScrollableTracksViewportHeight() { return false; }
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
