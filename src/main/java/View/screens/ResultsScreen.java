package View.screens;

import Model.PlayerColor;
import View.MainFrame;
import View.Screen;
import View.game.DamascusArt;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Kept;
import View.ui.Sfx;
import View.ui.GlowAtlas;
import View.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Shown when a game ends (P-END-3): every place with the player's name and
 * color on a podium, and how long the game took.
 */
public final class ResultsScreen extends Screen {

    /** One line of the result: place, name, color and whether the computer played it. */
    public record Place(int rank, String name, PlayerColor color, boolean computer) {
        public Place(int rank, String name, PlayerColor color) {
            this(rank, name, color, false);
        }
    }

    private final ResultsPodium podium;
    private final TypedLine message;
    private final RisingRow buttons;

    /**
     * @param places          players in finishing order
     * @param durationSeconds game time without pauses
     */
    public ResultsScreen(List<Place> places, long durationSeconds, Runnable onPlayAgain, Runnable onHome) {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 26, 48, 36, 48));
        podium = new ResultsPodium(places, this::repaint);
        root.add(podium, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        message = new TypedLine("Game time " + Theme.formatDuration(durationSeconds));
        south.add(message, BorderLayout.NORTH);

        buttons = new RisingRow(new FlowLayout(FlowLayout.CENTER, 12, 12));
        buttons.add(new GameButton("Play again", Icon.PLAY, GameButton.Variant.PRIMARY).size(52, 16f).onClick(onPlayAgain));
        buttons.add(new GameButton("Main menu", Icon.BACK, GameButton.Variant.SECONDARY).size(52, 16f).onClick(onHome));
        south.add(buttons, BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        add(root, BorderLayout.CENTER);
    }

    /** Adds the button that opens the game as a manga page, between the other two. */
    public void offerPage(Runnable onPage) {
        buttons.add(new GameButton("Manga page", Icon.STAR, GameButton.Variant.SECONDARY).size(52, 16f).onClick(onPage), 1);
    }

    /** Text under the podium, for example whether the game was saved. */
    public void setMessage(String text, boolean error) {
        message.set(text, error ? Theme.DANGER : Theme.CHALK_DIM);
    }

    @Override
    public void onShow() {
        podium.play();
        Sfx.get().score(Sfx.PODIUM);
        Sfx.get().play(Sfx.Sound.WIN, 0.7f, 1f);
        // the line under the podium is typed, then the buttons come up
        message.type(0);
        buttons.rise(0);
        Anim.delay(1500, () -> Anim.run(Math.min(1400, message.length() * 24), Anim.Ease.LINEAR, message::type));
        Anim.delay(1100, () -> Anim.run(520, Anim.Ease.OUT_BACK, buttons::rise));
    }

    @Override
    public void onHide() {
        podium.stop();
        Sfx.get().score(null);
    }

    /** The gate fills the window, nothing behind it is seen. */
    @Override
    public boolean coversBackdrop() {
        return true;
    }

    @Override
    public void ahead(Graphics2D g) {
        paintComponent(g);
        podium.ahead(g);
    }

    /** The gate in the evening and the light behind the winner: they reach the window edges. */
    @Override
    protected void paintComponent(Graphics g0) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        double scale = Math.ceil(GlowAtlas.scale(g) - 0.01);
        BufferedImage gate = Kept.get("podium/gate/" + w + "x" + h + "@" + scale, () -> gate(w, h, scale));
        g.drawImage(gate, AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
        if (podium.getWidth() > 0) {
            java.awt.Point at = javax.swing.SwingUtilities.convertPoint(podium, 0, 0, this);
            podium.paintLights(g, at.x + podium.lightX(), at.y + podium.lightY());
        }
        g.dispose();
    }

    /** The gate a little closer than on Home, and darker, so the men stand out. */
    private static BufferedImage gate(int w, int h, double scale) {
        BufferedImage from = DamascusArt.gate();
        BufferedImage made = new BufferedImage((int) (w * scale), (int) (h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = made.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double k = Math.max(made.getWidth() / (0.72 * from.getWidth()), made.getHeight() / (0.94 * from.getHeight()));
        // the middle of the gate comes to the middle of the window
        double x = Math.min(0, Math.max(made.getWidth() - from.getWidth() * k, made.getWidth() / 2.0 - 0.63 * from.getWidth() * k));
        g.drawImage(from, new AffineTransform(k, 0, 0, k, x, made.getHeight() - from.getHeight() * k), null);
        g.setColor(new Color(14, 7, 3, 118));
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        float high = made.getHeight();
        g.setPaint(new GradientPaint(0, 0, new Color(12, 6, 3, 205), 0, high * 0.30f, new Color(12, 6, 3, 0)));
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        g.setPaint(new GradientPaint(0, high * 0.66f, new Color(12, 6, 3, 0), 0, high, new Color(12, 6, 3, 235)));
        g.fillRect(0, 0, made.getWidth(), made.getHeight());
        g.dispose();
        return made;
    }
}
