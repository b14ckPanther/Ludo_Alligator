package View.screens;

import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.GridBagLayout;
import java.awt.RadialGradientPaint;
import java.awt.event.ActionEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The guide for new players (US-16, USE-1), as a small tutorial: eight
 * chapters, each with a moving picture of the rule and three short steps.
 * The player goes through it with Next and Previous, with the arrow keys or
 * by clicking a square of the way at the bottom. It is opened from the Home
 * screen and can be read with the mouse only (USE-2).
 */
public final class HowToPlayScreen extends Screen {
    private static final GuideChapter[] CHAPTERS = GuideChapter.values();

    private final Runnable onBack;
    private final Runnable onPlay;
    private final HomeRoom room = new HomeRoom();
    private final GuidePage page = new GuidePage();
    private final GuideTrack track = new GuideTrack();
    private final GameButton previous = new GameButton("Previous", Icon.BACK, GameButton.Variant.SECONDARY).size(50, 15f);
    private final GameButton next = new GameButton("Next", Icon.PLAY, GameButton.Variant.PRIMARY).size(50, 15f);
    private final JLabel count = Text.label(" ", Theme.mono(600, 14f), Theme.CHALK_DIM);
    /** The color of the light behind everything; it follows the chapter. */
    private Color light = CHAPTERS[0].accent();

    public HowToPlayScreen(Runnable onBack) {
        this(onBack, null);
    }

    /**
     * @param onPlay opens the setup of a new game from the last chapter; with
     *               null the last button just goes back
     */
    public HowToPlayScreen(Runnable onBack, Runnable onPlay) {
        this.onBack = onBack;
        this.onPlay = onPlay;

        JPanel content = new JPanel(new BorderLayout(0, 14)) {
            @Override
            protected void paintComponent(Graphics g0) {
                // the room stays behind, darker, with a little light in the chapter's color
                Graphics2D g = Theme.quality(g0);
                int w = getWidth();
                int h = getHeight();
                // drawn once per size and color at a quarter size: it is soft, so nobody sees the difference
                String key = w + "x" + h + ":" + light.getRGB();
                if (shade == null || !key.equals(shadeKey)) {
                    int q = 4;
                    shade = new BufferedImage(Math.max(1, w / q), Math.max(1, h / q), BufferedImage.TYPE_INT_ARGB);
                    Graphics2D sg = Theme.quality(shade.createGraphics());
                    sg.scale(1.0 / q, 1.0 / q);
                    sg.setColor(new Color(4, 14, 18, 172));
                    sg.fill(new Rectangle2D.Double(0, 0, w, h));
                    float r = (float) (Math.max(w, h) * 0.6);
                    sg.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.3, h * 0.5), r, new float[]{0f, 1f},
                            new Color[]{Theme.alpha(light, 0.13f), Theme.alpha(light, 0f)}));
                    sg.fill(new Rectangle2D.Double(0, 0, w, h));
                    sg.dispose();
                    shadeKey = key;
                }
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(shade, 0, 0, w, h, null);
                g.dispose();
            }

            private BufferedImage shade;
            private String shadeKey = "";
        };
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 14, 44, 20, 44));
        content.add(header(), BorderLayout.NORTH);
        content.add(page, BorderLayout.CENTER);
        content.add(footer(), BorderLayout.SOUTH);

        // the room is behind the guide, over the whole window
        JPanel stack = new JPanel(null) {
            @Override
            public void doLayout() {
                for (Component c : getComponents()) {
                    c.setBounds(0, 0, getWidth(), getHeight());
                }
            }

            @Override
            public boolean isOptimizedDrawingEnabled() {
                return false;
            }
        };
        stack.setOpaque(false);
        stack.add(content);
        stack.add(room);
        add(stack, BorderLayout.CENTER);

        track.onPick(this::showChapter);
        previous.onClick(() -> showChapter(page.chapter().ordinal() - 1));
        next.onClick(this::forward);
        bindKeys();
        refresh();
    }

    private JComponent header() {
        JPanel header = new JPanel(new BorderLayout(18, 0));
        header.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.setOpaque(false);
        left.add(new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack));
        left.add(Box.createHorizontalStrut(14));
        left.add(Text.label("How to play", Theme.display(900, 24f), Theme.CHALK));
        header.add(left, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.add(Text.label("Arrow keys turn the page", Theme.ui(500, 13.5f), Theme.CHALK_FAINT));
        right.add(Box.createHorizontalStrut(18));
        right.add(count);
        JPanel rightWrap = new JPanel(new GridBagLayout());
        rightWrap.setOpaque(false);
        rightWrap.add(right);
        header.add(rightWrap, BorderLayout.EAST);
        return header;
    }

    private JComponent footer() {
        JPanel footer = new JPanel(new BorderLayout(20, 0));
        footer.setOpaque(false);
        footer.add(bottomButton(previous), BorderLayout.WEST);
        footer.add(track, BorderLayout.CENTER);
        footer.add(bottomButton(next), BorderLayout.EAST);
        return footer;
    }

    /** A button of the bottom row: both get the same width, and stand at the bottom next to the squares. */
    private static JComponent bottomButton(GameButton button) {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 22, 0));
        wrap.add(button, BorderLayout.SOUTH);
        wrap.setPreferredSize(new Dimension(176, button.getPreferredSize().height + 22));
        return wrap;
    }

    private void bindKeys() {
        bind("LEFT", () -> showChapter(page.chapter().ordinal() - 1));
        bind("RIGHT", () -> showChapter(page.chapter().ordinal() + 1));
        bind("HOME", () -> showChapter(0));
        bind("END", () -> showChapter(CHAPTERS.length - 1));
        bind("ENTER", this::forward);
        bind("ESCAPE", onBack);
        for (int i = 0; i < CHAPTERS.length; i++) {
            int index = i;
            bind(String.valueOf(i + 1), () -> showChapter(index));
        }
    }

    private void bind(String key, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    /** Next chapter; from the last one, on to a new game (or back if there is none to start). */
    private void forward() {
        int at = page.chapter().ordinal();
        if (at < CHAPTERS.length - 1) {
            showChapter(at + 1);
        } else if (onPlay != null) {
            onPlay.run();
        } else {
            onBack.run();
        }
    }

    private void showChapter(GuideChapter chapter) {
        showChapter(chapter.ordinal());
    }

    /** Opens chapter 0 to 7; other numbers are ignored. */
    void showChapter(int index) {
        int from = page.chapter().ordinal();
        if (index < 0 || index >= CHAPTERS.length || index == from) {
            return;
        }
        GuideChapter chapter = CHAPTERS[index];
        // the hop of the pawn sounds higher with every chapter
        Sfx.get().step(index);
        page.show(chapter, index > from ? 1 : -1);
        track.select(chapter);
        Color before = light;
        Anim.run(500, Anim.Ease.OUT_CUBIC, t -> {
            light = Theme.mix(before, chapter.accent(), (float) t);
            repaint();
        });
        refresh();
    }

    /** The chapter that is open. */
    GuideChapter chapter() {
        return page.chapter();
    }

    /** What the button on the right says: Next, and on the last chapter Play now or Done. */
    String nextText() {
        return next.getText();
    }

    /** Sets the buttons and the page number for the chapter that is open. */
    private void refresh() {
        int at = page.chapter().ordinal();
        boolean last = at == CHAPTERS.length - 1;
        previous.setEnabled(at > 0);
        next.setText(!last ? "Next" : onPlay != null ? "Play now" : "Done");
        next.setIcon(last && onPlay == null ? Icon.CHECK : Icon.PLAY);
        count.setText((at + 1) + " / " + CHAPTERS.length);
        if (at == 0 && previous.isFocusOwner()) {
            next.requestFocusInWindow();
        }
    }

    @Override
    public boolean requestFocusInWindow() {
        return next.requestFocusInWindow();
    }

    @Override
    public boolean coversBackdrop() {
        return true; // the room picture fills the window
    }

    @Override
    public void onShow() {
        // the room is only a still picture here: the pictures of the chapters are what moves
        room.start();
        room.stop();
        page.start();
        next.requestFocusInWindow();
    }

    @Override
    public void onHide() {
        page.stop();
    }
}
