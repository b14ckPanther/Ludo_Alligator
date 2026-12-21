package View.screens;

import View.ui.Quality;
import Model.PlayerColor;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Text;
import View.ui.OptionsCard;
import View.ui.Theme;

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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.LinearGradientPaint;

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
    private final HomeRoom homeRoom = new HomeRoom();

    /** Reads the room picture now, so Home has it ready the first time it opens. Slow: not on the Swing thread. */
    public static void preloadPicture() {
        HomeRoom.picture();
    }
    private final LiveBoard liveBoard = new LiveBoard();
    /** How far each menu button has come in: 0 is hidden to the left, 1 is in its place. */
    private final double[] entered = {1, 1, 1, 1, 1, 1};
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

    public HomeScreen(Runnable onPlay, Runnable onGuide, Runnable onHistory, Runnable onAdmin, Runnable onExit) {
        // the menu keeps its width, the board gets the rest of the window
        JPanel grid = new JPanel(new BorderLayout(24, 0));
        grid.setOpaque(false);
        grid.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 30, 72, 48, 40));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.add(Box.createVerticalGlue());

        wordmark.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(wordmark);
        left.add(Box.createVerticalStrut(4));
        JLabel kicker = Text.label("Group Alligator edition", Theme.ui(600, 17f), Theme.CHALK_DIM);
        kicker.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(kicker);
        left.add(Box.createVerticalStrut(18));
        JTextArea blurb = Text.wrapping("The classic board game for 2 to 4 players on one computer. "
                + "Roll a six to leave your castle, capture the other pieces and be the first "
                + "to bring all four home.", Theme.ui(400, 17f), Theme.CHALK, 430);
        blurb.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(blurb);
        left.add(Box.createVerticalStrut(34));

        play = new GameButton("Play", Icon.PLAY, GameButton.Variant.PRIMARY).size(58, 18f).onClick(onPlay);
        GameButton guide = new GameButton("How to play", Icon.QUESTION, GameButton.Variant.SECONDARY).size(50, 15f)
                .onClick(onGuide);
        GameButton history = new GameButton("Game history", Icon.HISTORY, GameButton.Variant.SECONDARY).size(50, 15f)
                .onClick(onHistory);
        GameButton adminButton = new GameButton("Admin", Icon.KEY, GameButton.Variant.SECONDARY).size(50, 15f)
                .onClick(onAdmin);
        GameButton exit = new GameButton("Exit", Icon.CLOSE, GameButton.Variant.GHOST).size(50, 15f).onClick(onExit);
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.Y_AXIS));
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
        addButton(play);
        addButton(guide);
        addButton(history);
        addButton(adminButton);
        GameButton optionsButton = new GameButton("Options", Icon.GEAR, GameButton.Variant.SECONDARY).size(50, 15f)
                .onClick(this::openOptions);
        addButton(optionsButton);
        addButton(exit);
        left.add(buttons);
        left.add(Box.createVerticalGlue());


        right.setOpaque(false);
        left.setPreferredSize(new Dimension(500, 10));
        grid.add(left, BorderLayout.WEST);
        grid.add(right, BorderLayout.CENTER);

        // the board is drawn behind the menu over the whole window, so its light
        // and shadow are not cut off; the board itself stays right of the menu
        liveBoard.keepClear(MainFrame.titleBarInset() + 30, 72 + 500 + 24, 48, 40);
        stack = new JPanel(null) {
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
        stack.setOpaque(false);
        stack.add(grid);
        stack.add(liveBoard);
        stack.add(homeRoom);
        // one repaint a frame for the board and the lanterns behind it
        liveBoard.repaintAlso(homeRoom::lights);
        homeRoom.lightsRepaintedBy(liveBoard::repaintsEveryFrame);
        add(stack, BorderLayout.CENTER);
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
     * When nobody has used Home for 20 seconds, the demo game, the room and the title stop
     * moving, at a calm moment, and the picture stays as it is: a screen nobody watches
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
        if (!resting && System.currentTimeMillis() - lastUse > IDLE_MS && liveBoard.pause()) {
            homeRoom.pause();
            wordmark.rest();
            resting = true;
        }
    }

    private void wake() {
        lastUse = System.currentTimeMillis();
        if (resting) {
            resting = false;
            liveBoard.resume();
            homeRoom.resume();
            if (!Quality.still()) {
                wordmark.idleAgain();
            }
        }
    }

    @Override
    public void onShow() {
        wordmark.reveal();
        play.requestFocusInWindow();
        liveBoard.start();
        homeRoom.start();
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
        liveBoard.stop();
        homeRoom.stop();
        if (optionsCard != null) {
            optionsCard.close();
        }
        wordmark.rest();
        java.util.Arrays.fill(entered, 1);
    }

    /**
     * The big "LUDO" title. Each letter has one player color and a 3D shadow,
     * and the letters drop in one after the other when the screen opens.
     */
    private static final class Wordmark extends JComponent {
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
            setPreferredSize(new Dimension(560, 150));
            setMaximumSize(new Dimension(620, 150));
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
            int w = (int) Math.ceil((fm.stringWidth(ch) + PAD * 2) * scale);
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
                    g.setColor(Theme.mix(Theme.playerDeep(color), Theme.INK, 0.25f + k * 0.04f));
                    g.drawString(ch, (float) (x + k * 0.9), (float) (y + k * 1.1));
                }
                g.setColor(Theme.player(color));
                g.drawString(ch, x, y);
                g.dispose();
                letters[i] = img;
            }
            return img;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Font f = Theme.display(900, 118f);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            String word = "LUDO";
            PlayerColor[] colors = PlayerColor.values();
            double x = 0;
            double base = fm.getAscent() - 6;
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
                    gl.fillRect((int) at - 40, 0, 240, getHeight());
                }
                gl.dispose();
                x += fm.stringWidth(ch) - 4;
            }
            g.dispose();
        }
    }

    /** Opens the Options panel; the first time, it is made and put on top of the screen. */
    void openOptions() {
        if (optionsCard == null) {
            optionsCard = new OptionsCard();
            stack.add(optionsCard, 0);
            optionsCard.setBounds(0, 0, stack.getWidth(), stack.getHeight());
        }
        optionsCard.open();
    }

    /** The Options panel, once it was opened (for tests and screenshots). */
    OptionsCard optionsCard() {
        return optionsCard;
    }

    /** Graphics changed in Options: the room and the board start or stop moving at once. */
    @Override
    public void settingsChanged() {
        resting = false;
        lastUse = System.currentTimeMillis();
        liveBoard.stop();
        homeRoom.stop();
        liveBoard.start();
        homeRoom.start();
        wordmark.rest();
        if (!Quality.still()) {
            wordmark.idleAgain();
        }
        repaint();
    }
}
