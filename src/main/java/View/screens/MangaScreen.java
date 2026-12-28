package View.screens;

import Model.GameStory;
import View.Screen;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.FileDialog;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The finished game as a manga page, and a button to keep it as a picture. The page is drawn on a side thread,
 * so the window never waits for it.
 */
public final class MangaScreen extends Screen {
    private static final int W = 1440;
    private static final int H = 900;
    private static final double TILT = Math.toRadians(-2.4);
    private static final double PAGE_HIGH = 800;
    /** Where the middle of the page is, and where the text begins. */
    private static final int PAGE_X = 440;
    private static final int TEXT_X = 830;
    private static final int TEXT_W = 500;
    private static final double ON_SCREEN = 0.75;
    private static final double AS_FILE = 1.5;

    private final MangaPage page;
    private final LocalDate day;
    private final GameButton save;
    private final GameButton again;
    private final GameButton results;
    private final Supplier<File> where;
    private BufferedImage seen;
    private double shown;
    private String message;
    private boolean problem;

    /** @param team true if the first two players won together */
    public MangaScreen(GameStory story, List<ResultsScreen.Place> places, long seconds, boolean team,
                       Runnable onPlayAgain, Runnable onResults) {
        this(new MangaPage(story, places, seconds, team, LocalDate.now()), LocalDate.now(), null, onPlayAgain, onResults);
    }

    /** @param where asks for the file, or null for the window of the computer */
    MangaScreen(MangaPage page, LocalDate day, Supplier<File> where, Runnable onPlayAgain, Runnable onResults) {
        this.page = page;
        this.day = day;
        this.where = where == null ? this::ask : where;
        setLayout(null);
        save = new GameButton("Save as a picture", Icon.CHECK, GameButton.Variant.PRIMARY).size(54, 17f)
                .onClick(this::save);
        again = new GameButton("Play again", Icon.PLAY, GameButton.Variant.SECONDARY).size(50, 16f).onClick(onPlayAgain);
        results = new GameButton("Results", Icon.BACK, GameButton.Variant.SECONDARY).size(50, 16f).onClick(onResults);
        add(save);
        add(again);
        add(results);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "results");
        getActionMap().put("results", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onResults.run();
            }
        });
        getAccessibleContext().setAccessibleName(Words.say("Your game"));
    }

    @Override
    public boolean coversBackdrop() {
        return true;
    }

    @Override
    public void onShow() {
        save.requestFocusInWindow();
        Sfx.get().score(Sfx.PODIUM);
        side("manga-page", () -> {
            BufferedImage drawn = page.draw(ON_SCREEN);
            SwingUtilities.invokeLater(() -> {
                seen = drawn;
                Anim.run(420, Anim.Ease.OUT_CUBIC, t -> {
                    shown = t;
                    repaint();
                });
            });
        });
    }

    @Override
    public void onHide() {
        seen = null; // a big picture
        shown = 0;
        Sfx.get().score(null);
    }

    private static void side(String name, Runnable work) {
        Thread thread = new Thread(work, name);
        thread.setDaemon(true);
        thread.start();
    }

    // ---------------------------------------------------------------- the file

    private File ask() {
        FileDialog dialog = new FileDialog((Frame) SwingUtilities.getWindowAncestor(this),
                Words.say("Save as a picture"), FileDialog.SAVE);
        dialog.setFile("Ludo Alligator " + day + ".png");
        dialog.setVisible(true);
        return dialog.getFile() == null ? null : new File(dialog.getDirectory(), dialog.getFile());
    }

    private void save() {
        File chosen = where.get();
        if (chosen == null) {
            return;
        }
        File file = chosen.getName().toLowerCase(Locale.ROOT).endsWith(".png") ? chosen
                : new File(chosen.getParentFile(), chosen.getName() + ".png");
        save.setEnabled(false);
        side("manga-file", () -> {
            boolean done;
            try {
                done = ImageIO.write(page.draw(AS_FILE), "png", file);
            } catch (IOException e) {
                done = false; // a full disk or a folder that can't be written
            }
            boolean good = done;
            SwingUtilities.invokeLater(() -> {
                save.setEnabled(true);
                message = good ? "The picture is saved." : "The picture couldn't be saved. Try another folder.";
                problem = !good;
                getAccessibleContext().setAccessibleDescription(Words.say(message));
                repaint();
            });
        });
    }

    String message() {
        return message;
    }

    GameButton saveButton() {
        return save;
    }

    // ---------------------------------------------------------------- drawing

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
        int y = (int) (top() + 500 * k);
        save.setBounds(x, y, w, 54);
        int half = (w - 12) / 2;
        GameButton first = Words.rightToLeft() ? results : again;
        GameButton second = Words.rightToLeft() ? again : results;
        first.setBounds(x, y + 68, half, 50);
        second.setBounds(x + w - half, y + 68, half, 50);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        g.setColor(new Color(0x0D0705));
        g.fillRect(0, 0, w, h);
        double k = scale();
        g.translate(left(), top());
        g.scale(k, k);
        double middle = Words.rightToLeft() ? W - PAGE_X : PAGE_X;
        g.setPaint(new RadialGradientPaint((float) middle, 430, 760, new float[] {0, 1},
                new Color[] {new Color(150, 84, 32, 120), new Color(150, 84, 32, 0)}));
        g.fill(new java.awt.geom.Rectangle2D.Double(-left() / k, -top() / k, w / k, h / k));
        if (seen != null) {
            paintPage(g, middle);
        }
        double x = Words.rightToLeft() ? W - TEXT_X - TEXT_W : TEXT_X;
        text(g, "YOUR GAME", Theme.page(66), Theme.CHALK, x, 330);
        text(g, "The best moments of this game,", Theme.drawn(500, 23), Theme.CHALK_DIM, x, 390);
        text(g, "drawn as one page. Take it home.", Theme.drawn(500, 23), Theme.CHALK_DIM, x, 424);
        if (message != null) {
            // the buttons keep their height in a small window, so the line follows them
            double y = (results.getY() + results.getHeight() - top()) / k + 40;
            text(g, message, Theme.drawn(500, 20), problem ? Theme.DANGER : Theme.CHALK_DIM, x, y);
        }
        g.dispose();
    }

    private void paintPage(Graphics2D g0, double middle) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float) Anim.clamp01(shown)));
        g.translate(middle, H / 2.0 + (1 - shown) * 40);
        g.rotate(Words.rightToLeft() ? -TILT : TILT);
        double k = PAGE_HIGH / seen.getHeight();
        double w = seen.getWidth() * k;
        for (int i = 6; i > 0; i--) {
            g.setColor(new Color(0, 0, 0, 22));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(-w / 2 - i * 4, -PAGE_HIGH / 2 - i * 4 + 16, w + i * 8,
                    PAGE_HIGH + i * 8, i * 10, i * 10));
        }
        g.drawImage(seen, new AffineTransform(k, 0, 0, k, -w / 2, -PAGE_HIGH / 2), null);
        g.dispose();
    }

    /** A line at the side where reading starts, made smaller if it is too long. */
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
