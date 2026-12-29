package View.screens;

import View.game.TipCard;
import View.ui.Quality;
import View.ui.Settings;
import Model.PlayerColor;
import Model.SavedGame;
import Model.Scar;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Text;
import View.ui.OptionsCard;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;

/**
 * First screen of the game. From here the player starts a new game (P-SET-1),
 * reads how to play (US-16), opens the game history (P-HIS-1), the admin sign-in (A-AUT-1) or closes the game.
 */
public final class HomeScreen extends Screen {
    private final Wordmark wordmark = new Wordmark();
    private final JPanel right = new JPanel(new BorderLayout());
    /** Made on the first click of Options, so Home opens faster (PER-1). */
    private OptionsCard optionsCard;
    private JPanel stack;
    private final DamascusGate gate = new DamascusGate();

    /** Reads the pictures of the gate now, so Home has it ready the first time it opens. Slow: not on the Swing thread. */
    public static void preloadPicture() {
        DamascusGate.preload();
        HomeRoom.picture();
        SetupRoom.preload();
        NightRoom.preload();
    }
    /** How far each menu button has come in: 0 is hidden to the left, 1 is in its place. */
    private final double[] entered = {1, 1, 1, 1, 1, 1, 1, 1};
    private final JPanel buttons = new JPanel() {
        @Override
        protected void paintChildren(Graphics g) {
            int button = 0;
            for (Component c : getComponents()) {
                double in = c instanceof GameButton ? entered[Math.min(button++, entered.length - 1)] : 1;
                if (in <= 0.001) {
                    continue;
                }
                Graphics2D gc = (Graphics2D) g.create();
                gc.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(in)));
                gc.translate(c.getX() - (1 - in) * 30, c.getY());
                c.paint(gc);
                gc.dispose();
            }
        }
    };
    private final GameButton play;
    private final JTextArea blurb;
    private final Settings.TextSize builtWith = Settings.textSize();
    private final Settings.Language writtenIn = Settings.language();
    private Runnable onNewLook = () -> { };
    /** Goes on with the game that was left in the middle; it can't be pressed when there is none. */
    private final GameButton goOn;
    private Runnable onContinue = () -> { };
    private Runnable onHunt = () -> { };
    private Runnable onTour = () -> { };

    public HomeScreen(Runnable onPlay, Runnable onGuide, Runnable onHistory, Runnable onAdmin, Runnable onExit) {
        // the menu keeps its width, the board gets the rest of the window
        JPanel grid = new JPanel(new BorderLayout(24, 0));
        grid.setOpaque(false);
        grid.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 30, 72, 48, 40));

        JPanel left = leftSide();
        blurb = story();
        left.add(blurb);
        left.add(Box.createVerticalStrut(34));

        play = new GameButton("Play", Icon.PLAY, GameButton.Variant.PRIMARY).size(58, 18f)
                .onClick(() -> gate.enter(onPlay));
        GameButton guide = menuButton("How to play", Icon.QUESTION, onGuide);
        GameButton history = menuButton("Game history", Icon.HISTORY, onHistory);
        GameButton adminButton = menuButton("Admin", Icon.KEY, onAdmin);
        GameButton exit = new GameButton("Exit", Icon.CLOSE, GameButton.Variant.GHOST).size(50, 15f).onClick(onExit);
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.Y_AXIS));
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
        goOn = menuButton("Continue", Icon.PLAY, () -> gate.enter(onContinue));
        goOn.setEnabled(false);
        goOn.setToolTipText(Words.say("There is no game to go on with"));
        addButton(play);
        addButton(goOn);
        GameButton hunt = menuButton("The Hunt", Icon.FLAG, () -> gate.enter(onHunt));
        addButton(hunt);
        addButton(guide);
        addButton(history);
        addButton(adminButton);
        addButton(menuButton("Options", Icon.GEAR, this::openOptions));
        addButton(exit);
        left.add(buttons);
        left.add(Box.createVerticalGlue());

        right.setOpaque(false);
        right.add(tourCorner(), BorderLayout.SOUTH);
        left.setPreferredSize(new Dimension(500, 10));
        grid.add(left, BorderLayout.WEST);
        grid.add(right, BorderLayout.CENTER);

        stack = layers(grid);
        // pointing at a button, or choosing it with the keys, calls one of the men a step forward
        calls(play, PlayerColor.RED);
        calls(hunt, PlayerColor.RED);
        calls(guide, PlayerColor.GREEN);
        calls(history, PlayerColor.YELLOW);
        calls(adminButton, PlayerColor.BLUE);
        add(stack, BorderLayout.CENTER);
    }

    /** The left side of the window, so far only with the name of the game. */
    private JPanel leftSide() {
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.add(Box.createVerticalGlue());

        wordmark.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(wordmark);
        left.add(Box.createVerticalStrut(4));
        left.add(Box.createVerticalStrut(12));
        return left;
    }

    /** The text under the name of the game. */
    private static JTextArea story() {
        JTextArea story = Text.wrapping("Four men, one board, one night in the old city. "
                + "Roll a six to leave your castle, break the pieces in your way and be the first "
                + "to bring all four home.", Theme.ui(400, 17f), Theme.CHALK, 430);
        story.setAlignmentX(Component.LEFT_ALIGNMENT);
        // three lines: in a small window the buttons shrink, not the text
        story.setMinimumSize(new Dimension(430, 3 * story.getFontMetrics(story.getFont()).getHeight()));
        return story;
    }

    private static GameButton menuButton(String text, Icon icon, Runnable action) {
        return new GameButton(text, icon, GameButton.Variant.SECONDARY).size(50, 15f).onClick(action);
    }

    private JPanel tourCorner() {
        JPanel corner = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        corner.setOpaque(false);
        corner.add(new GameButton("Three-minute tour", Icon.CLOCK, GameButton.Variant.SECONDARY).size(44, 15f)
                .onClick(() -> onTour.run()));
        return corner;
    }

    /** The menu on top and the gate behind it. */
    private JPanel layers(JPanel menu) {
        JPanel layers = new JPanel(null) {
            @Override
            public void doLayout() {
                for (Component c : getComponents()) {
                    c.setBounds(0, 0, getWidth(), getHeight());
                }
            }

            @Override
            public boolean isOptimizedDrawingEnabled() {
                return false; // the two layers lie on top of each other
            }
        };
        layers.setOpaque(false);
        layers.add(menu);
        layers.add(gate);
        return layers;
    }

    /** There is a game that was left in the middle: Continue can be pressed, and the text says which game it is. */
    public void offerSaved(SavedGame saved, Runnable whenContinued) {
        onContinue = whenContinued;
        goOn.setEnabled(true);
        goOn.setToolTipText(null);
        calls(goOn, PlayerColor.RED);
        blurb.setText(about(saved));
    }

    /** For example: Your Hard game is waiting. It's Aya's turn, after 12:31 of play. */
    static String about(SavedGame saved) {
        return "Your " + saved.difficulty().displayName() + " game is waiting. It's "
                + saved.seats().get(saved.current()).name() + "'s turn, after "
                + Theme.formatDuration(saved.playedMillis() / 1000)
                + " of play. A new game takes the place of this one.";
    }

    /** The alligator over the gate shows the scars of the last hunt and who made them. */
    public void remember(List<Scar> scars) {
        gate.remember(scars);
    }

    /** The button in the corner: the best moments of the game in three minutes. */
    public void whenTour(Runnable action) {
        onTour = action;
    }

    /** The mode where everybody plays together against the alligator. */
    public void whenHunt(Runnable action) {
        onHunt = action;
    }

    private void calls(JComponent button, PlayerColor man) {
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                gate.call(man);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                gate.call(null);
            }
        });
        button.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                gate.call(man);
            }

            @Override
            public void focusLost(FocusEvent e) {
                gate.call(null);
            }
        });
    }

    private void addButton(JComponent button) {
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        Dimension size = new Dimension(300, button.getPreferredSize().height);
        button.setMaximumSize(size);
        button.setPreferredSize(size);
        buttons.add(button);
        buttons.add(Box.createVerticalStrut(10));
    }

    @Override
    public boolean coversBackdrop() {
        return true; // the room picture fills the window
    }

    /** How long Home may stay untouched before it stops moving. */
    private static final long IDLE_MS = 20_000;
    /** When the mouse moved or a key was pressed last. */
    private long lastUse;
    private java.awt.Point lastPointer;
    private boolean resting;
    /** Looks four times a second whether the mouse has moved (also outside the window). */
    private final Timer idleCheck = new Timer(250, e -> checkIdle());
    /** Any key or mouse button in the game's window counts as use. */
    private final java.awt.event.AWTEventListener used = e -> wake();

    /**
     * When nobody has used Home for 20 seconds, the gate and the title stop
     * moving, and the picture stays as it is: a screen nobody watches
     * then costs almost nothing. The first move of the mouse or a key brings it all back,
     * on from where it stopped.
     */
    private void checkIdle() {
        java.awt.PointerInfo info = java.awt.MouseInfo.getPointerInfo();
        java.awt.Point now = info == null ? null : info.getLocation();
        if (now != null && !now.equals(lastPointer)) {
            lastPointer = now;
            wake();
            return;
        }
        if (!resting && System.currentTimeMillis() - lastUse > IDLE_MS) {
            gate.pause();
            wordmark.rest();
            resting = true;
        }
    }

    private void wake() {
        lastUse = System.currentTimeMillis();
        if (resting) {
            resting = false;
            gate.resume();
            if (!Quality.still()) {
                wordmark.idleAgain();
            }
        }
    }

    @Override
    public void ahead(Graphics2D g) {
        gate.paintComponent(g);
    }

    @Override
    public void onShow() {
        wordmark.reveal();
        play.requestFocusInWindow();
        gate.call(null);
        gate.start();
        resting = false;
        lastUse = System.currentTimeMillis();
        lastPointer = null;
        idleCheck.start();
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(used,
                java.awt.AWTEvent.KEY_EVENT_MASK | java.awt.AWTEvent.MOUSE_EVENT_MASK
                        | java.awt.AWTEvent.MOUSE_WHEEL_EVENT_MASK);
        // the buttons come in from the left, one after the other
        for (int i = 0; i < entered.length; i++) {
            int k = i;
            entered[k] = 0;
            Anim.delay(380 + i * 75, () -> Anim.run(460, Anim.Ease.OUT_CUBIC, t -> {
                entered[k] = t;
                buttons.repaint();
            }));
        }
    }

    @Override
    public void onHide() {
        idleCheck.stop();
        java.awt.Toolkit.getDefaultToolkit().removeAWTEventListener(used);
        resting = false;
        gate.stop();
        if (optionsCard != null) {
            optionsCard.close();
        }
        wordmark.rest();
        java.util.Arrays.fill(entered, 1);
    }

    /**
     * The big "LUDO" title in brass, with the name of our group over it,
     * and the letters drop in one after the other when the screen opens.
     */
    private static final class Wordmark extends JComponent {
        private static final String GROUP = "GROUP ALLIGATOR";
        /** The line the big letters stand on, and the extra room between them. */
        private static final double BASE = 146;
        private static final double SPACE = 4;
        private final StillFrame group = new StillFrame();
        private final double[] drop = {0, 0, 0, 0};
        /** Where the light that sweeps over the letters is: 0 left, 1 right, -1 when there is none. */
        private double sweep = -1;
        /** Every few seconds a light sweeps over the title and the letters hop one after the other. */
        private final Timer idle = new Timer(6500, e -> Anim.run(1300, Anim.Ease.IN_OUT_CUBIC, t -> {
            sweep = t;
            repaint();
        }, () -> {
            sweep = -1;
            repaint();
        }));

        Wordmark() {
            setPreferredSize(new Dimension(560, 178));
            setMinimumSize(new Dimension(430, 178));
            setMaximumSize(new Dimension(620, 178));
        }

        void reveal() {
            for (int i = 0; i < 4; i++) {
                int k = i;
                drop[k] = 0;
                Anim.delay(120 + i * 110, () -> Anim.run(620, Anim.Ease.OUT_BACK, t -> {
                    drop[k] = t;
                    repaint();
                }));
            }
            if (!Quality.still()) {
                idle.setInitialDelay(3200);
                idle.restart();
            }
        }

        void idleAgain() {
            idle.setInitialDelay(3200);
            idle.restart();
        }

        /** Stops the title's own animation (when another screen is shown). */
        void rest() {
            idle.stop();
        }

        /** Room around a letter in its picture, for the shadow. */
        private static final int PAD = 14;
        private final BufferedImage[] letters = new BufferedImage[4];

        /** One letter and its shadow, at the screen's pixel scale, made the first time it is needed. */
        private BufferedImage letter(int i, String ch, PlayerColor color, Font f, FontMetrics fm, Graphics2D like) {
            double scale = like.getTransform().getScaleX();
            int w = (int) Math.ceil((Words.width(fm, ch) + PAD * 2) * scale);
            int h = (int) Math.ceil((fm.getAscent() + fm.getDescent() + PAD * 2) * scale);
            BufferedImage img = letters[i];
            if (img == null || img.getWidth() != w || img.getHeight() != h) {
                img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = Theme.quality(img.createGraphics());
                g.scale(scale, scale);
                g.setFont(f);
                float x = PAD;
                float y = PAD + fm.getAscent();
                // shadow: the same letter drawn a few times, a bit lower and darker each time
                for (int k = 9; k >= 1; k--) {
                    g.setColor(Theme.mix(new Color(0x7A4A16), Theme.INK, 0.25f + k * 0.07f));
                    Words.draw(g, ch, (float) (x + k * 0.9), (float) (y + k * 1.1));
                }
                g.setPaint(new LinearGradientPaint(0, y - fm.getAscent() * 0.75f, 0, y, new float[]{0f, 0.45f, 0.55f, 1f},
                        new Color[]{new Color(0xFFF0C2), new Color(0xF0B84C), new Color(0xB9771F), new Color(0xF3C566)}));
                Words.draw(g, ch, x, y);
                g.dispose();
                letters[i] = img;
            }
            return img;
        }

        private void paintGroup(Graphics2D g, double wide) {
            g.setFont(Theme.logo(20f));
            FontMetrics small = g.getFontMetrics();
            double gap = (wide - Words.width(small, GROUP)) / (GROUP.length() - 1);
            double x = 7;
            for (int i = 0; i < GROUP.length(); i++) {
                String ch = String.valueOf(GROUP.charAt(i));
                g.setColor(new Color(0, 0, 0, 170));
                Words.draw(g, ch, (float) x + 1.5f, 27.5f);
                g.setPaint(new LinearGradientPaint(0, 8, 0, 26, new float[]{0f, 1f},
                        new Color[]{new Color(0xFFE9B0), new Color(0xD9962F)}));
                Words.draw(g, ch, (float) x, 26f);
                x += Words.width(small, ch) + gap;
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Font f = Theme.logo(124f);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            String word = "LUDO";
            PlayerColor[] colors = PlayerColor.values();
            double x = 0;
            // the name of our group over the title, as wide as the title
            Graphics2D ga = (Graphics2D) g.create();
            ga.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(drop[0])));
            double wide = Words.width(fm, word) + SPACE * 3 - 14;
            group.paint(ga, 560, 40, gp -> paintGroup(Theme.quality(gp), wide));
            ga.dispose();
            double base = BASE;
            for (int i = 0; i < word.length(); i++) {
                String ch = String.valueOf(word.charAt(i));
                double hop = sweep < 0 ? 0 : Math.sin(Math.PI * Anim.clamp01(sweep * 1.9 - i * 0.26)) * 9;
                double y = base - (1 - drop[i]) * 60 - hop;
                Graphics2D gl = (Graphics2D) g.create();
                gl.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(drop[i])));
                // the letter with its 3D shadow is drawn once into a picture; each frame only moves it
                BufferedImage letter = letter(i, ch, colors[i], f, fm, gl);
                double scale = gl.getTransform().getScaleX();
                AffineTransform at0 = AffineTransform.getTranslateInstance(x - PAD, y - fm.getAscent() - PAD);
                at0.scale(1 / scale, 1 / scale);
                gl.drawImage(letter, at0, null);
                if (sweep >= 0) {
                    // a slanted band of light, only inside the letter
                    gl.clip(f.createGlyphVector(gl.getFontRenderContext(), ch).getOutline((float) x, (float) y));
                    float at = (float) (-120 + sweep * 660);
                    gl.setPaint(new LinearGradientPaint(at, 0, at + 110, 40, new float[]{0f, 0.5f, 1f},
                            new Color[]{new Color(255, 255, 255, 0), new Color(255, 255, 255, 150),
                                new Color(255, 255, 255, 0)}));
                    // the sides of this box lie on whole pixels, so it needs no smooth edges
                    gl.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                    gl.fillRect((int) at - 40, 0, 240, getHeight());
                }
                gl.dispose();
                x += Words.width(fm, ch) + SPACE;
            }
            g.dispose();
        }
    }

    /** Opens the Options panel; the first time, it is made and put on top of the screen. */
    /** Set by the controller: opens Home once more, because fonts are chosen when a screen is built. */
    public void whenLookChanges(Runnable action) {
        onNewLook = action;
    }

    private void followLook() {
        if ((builtWith != Settings.textSize() || writtenIn != Settings.language()) && isShowing()) {
            onNewLook.run();
        }
    }

    void openOptions() {
        if (optionsCard == null) {
            optionsCard = new OptionsCard();
            optionsCard.onForgetTips(() -> Settings.forgetTips(TipCard.names()));
            optionsCard.onClose(this::followLook);
            stack.add(optionsCard, 0);
            optionsCard.setBounds(0, 0, stack.getWidth(), stack.getHeight());
        }
        optionsCard.open();
    }

    /** The Options panel, once it was opened (for tests and screenshots). */
    OptionsCard optionsCard() {
        return optionsCard;
    }

    /** Graphics changed in Options: the gate starts or stops moving at once. */
    @Override
    public void settingsChanged() {
        resting = false;
        lastUse = System.currentTimeMillis();
        gate.stop();
        gate.start();
        wordmark.rest();
        if (!Quality.still()) {
            wordmark.idleAgain();
        }
        repaint();
    }
}
