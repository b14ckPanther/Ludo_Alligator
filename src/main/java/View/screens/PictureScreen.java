package View.screens;

import Model.SavedGame;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** A picture was dropped on the game: shows it, and opens the game that is inside it. */
public final class PictureScreen extends Screen {
    private static final int W = 1440;
    private static final int H = 900;
    private static final double PAGE_HIGH = 760;
    private static final double PAGE_WIDE = 760;
    private static final int PAGE_X = 450;
    private static final int TEXT_X = 880;
    private static final int TEXT_W = 480;

    private final BufferedImage picture;
    private final String title;
    private final String[] lines;
    private final GameButton play;
    private final GameButton home;
    private final Runnable onPlay;
    private double shown;
    private double opened;

    private PictureScreen(BufferedImage picture, String title, String[] lines, Runnable onPlay, Runnable onHome) {
        this.picture = picture;
        this.title = title;
        this.lines = lines;
        this.onPlay = onPlay;
        setLayout(null);
        play = new GameButton("Keep playing", Icon.PLAY, GameButton.Variant.PRIMARY).size(54, 17f).onClick(this::open);
        home = new GameButton("Home", Icon.BACK, GameButton.Variant.SECONDARY).size(50, 16f).onClick(onHome);
        if (onPlay != null) {
            add(play);
        }
        add(home);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "home");
        getActionMap().put("home", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onHome.run();
            }
        });
        getAccessibleContext().setAccessibleName(Words.say(title));
        getAccessibleContext().setAccessibleDescription(Words.say(String.join(" ", lines)));
    }

    /** @param replaces true if another game waits on this computer, and this one would take its place */
    public static PictureScreen of(BufferedImage picture, SavedGame game, boolean replaces, Runnable onPlay,
                                   Runnable onHome) {
        String turn = game.seats().get(game.current()).name() + "'s turn";
        String[] lines = replaces
                ? new String[] {turn, "The game you left in the middle", "goes away when you open this one."}
                : new String[] {turn, "Everything is where it was."};
        return new PictureScreen(picture, "There is a game in it", lines, onPlay, onHome);
    }

    /** @param picture what was dropped, or null if it isn't a picture at all */
    public static PictureScreen withoutGame(BufferedImage picture, Runnable onHome) {
        return new PictureScreen(picture, "No game in it", new String[] {"Some apps make pictures smaller,",
                "and then the game is lost.", "Ask for the picture as a file."}, null, onHome);
    }

    @Override
    public boolean coversBackdrop() {
        return true;
    }

    @Override
    public void onShow() {
        (onPlay == null ? home : play).requestFocusInWindow();
        Anim.run(420, Anim.Ease.OUT_CUBIC, t -> {
            shown = t;
            repaint();
        });
    }

    /** The picture comes closer until it fills the window, and there the game goes on. */
    private void open() {
        play.setEnabled(false);
        home.setEnabled(false);
        Sfx.get().play(Sfx.Sound.SAFE);
        Anim.run(620, Anim.Ease.IN_OUT_CUBIC, t -> {
            opened = t;
            repaint();
        }, onPlay);
    }

    GameButton playButton() {
        return play;
    }

    private double scale() {
        return Math.min(getWidth() / (double) W, getHeight() / (double) H);
    }

    private double left() {
        return (getWidth() - W * scale()) / 2;
    }

    private double top() {
        return (getHeight() - H * scale()) / 2;
    }

    @Override
    public void doLayout() {
        double k = scale();
        int x = (int) (left() + (Words.rightToLeft() ? W - TEXT_X - TEXT_W : TEXT_X) * k);
        int w = (int) (TEXT_W * k);
        int y = (int) (top() + 540 * k);
        if (onPlay != null) {
            play.setBounds(x, y, w, 54);
            y += 68;
        }
        home.setBounds(x, y, w, 50);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setColor(new Color(0x0D0705));
        g.fillRect(0, 0, getWidth(), getHeight());
        double k = scale();
        g.translate(left(), top());
        g.scale(k, k);
        double x = Words.rightToLeft() ? W - TEXT_X - TEXT_W : TEXT_X;
        text(g, title, Theme.page(56), Theme.CHALK, x, 300);
        for (int i = 0; i < lines.length; i++) {
            text(g, lines[i], Theme.drawn(500, i == 0 ? 28 : 23), i == 0 && onPlay != null ? Theme.GOLD : Theme.CHALK_DIM,
                    x, 366 + i * 40);
        }
        if (picture != null) {
            paintPicture(g, k);
        }
        g.dispose();
    }

    private void paintPicture(Graphics2D g, double k) {
        double size = Math.min(PAGE_HIGH / picture.getHeight(), PAGE_WIDE / picture.getWidth());
        double full = 1.15 * Math.max(getWidth() / k / picture.getWidth(), getHeight() / k / picture.getHeight());
        double s = size + (full - size) * opened;
        double middle = Words.rightToLeft() ? W - PAGE_X : PAGE_X;
        double cx = middle + (W / 2.0 - middle) * opened;
        double cy = H / 2.0 + (1 - shown) * 40;
        double w = picture.getWidth() * s;
        double h = picture.getHeight() * s;
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float) Anim.clamp01(shown)));
        if (onPlay != null) {
            g.setColor(Theme.alpha(Theme.GOLD, (float) (0.035 + 0.03 * opened)));
            for (int i = 9; i > 0; i--) {
                g.fill(new RoundRectangle2D.Double(cx - w / 2 - i * 4, cy - h / 2 - i * 4, w + i * 8, h + i * 8, i * 8, i * 8));
            }
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, new AffineTransform(s, 0, 0, s, cx - w / 2, cy - h / 2), null);
    }

    private static void text(Graphics2D g, String english, Font font, Color color, double x, double y) {
        Font fits = font;
        while (Words.width(g.getFontMetrics(fits), english) > TEXT_W && fits.getSize2D() > 12) {
            fits = fits.deriveFont(fits.getSize2D() - 1);
        }
        g.setFont(fits);
        g.setColor(color);
        double wide = Words.width(g.getFontMetrics(fits), english);
        Words.draw(g, english, Words.rightToLeft() ? x + TEXT_W - wide : x, y);
    }
}
