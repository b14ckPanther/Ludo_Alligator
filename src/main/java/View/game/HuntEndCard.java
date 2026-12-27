package View.game;

import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.image.BufferedImage;
import java.util.List;

/** The end of a hunt: won, lost, or the ending that is only shown when nobody was eaten. */
final class HuntEndCard extends JComponent {
    private static final int W = 620;
    private static final int H = 320;
    private final GameButton again = new GameButton("Hunt again", Icon.PLAY, GameButton.Variant.PRIMARY).size(50, 16f);
    private final GameButton home = new GameButton("Home", Icon.BACK, GameButton.Variant.SECONDARY).size(50, 16f);
    private BufferedImage picture;
    private String title = "";
    private String text = "";
    private String numbers = "";
    private String traitors = "";
    private String alligator;
    private Color edge = Theme.GOLD;
    private double shown;

    HuntEndCard(Runnable onAgain, Runnable onHome) {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() { });
        again.onClick(onAgain);
        home.onClick(onHome);
        add(again);
        add(home);
    }

    /** @param names the players who pushed a friend into a bite, in the order they did it */
    void open(boolean won, boolean perfect, int asked, int right, List<String> names) {
        traitors = names.isEmpty() ? "" : (names.size() == 1 ? "Traitor: " : "Traitors: ") + String.join(", ", names);
        picture = perfect ? HuntArt.secretEnding() : null;
        edge = won ? Theme.GOLD : Theme.DANGER;
        title = perfect ? "Nobody was left behind" : won ? "The alligator is beaten"
                : alligator == null ? "It ate the whole team" : alligator + " ate the whole team";
        text = perfect ? "You found the secret ending. From tonight it guards the gate."
                : won ? "Win without losing a piece, and see what it does then."
                : alligator == null ? "It still walks round the board. Try again."
                : "The alligator wins. Change sides and play again.";
        numbers = right + " of " + asked + " questions right";
        setVisible(true);
        revalidate();
        // the buttons wait a moment: somebody who still taps Space must not skip the ending
        again.setEnabled(false);
        home.setEnabled(false);
        Anim.run(perfect ? 1800 : 900, Anim.Ease.OUT_CUBIC, t -> {
            shown = t;
            repaint();
        }, () -> {
            again.setEnabled(true);
            home.setEnabled(true);
            again.requestFocusInWindow();
        });
    }

    /** The name of the player who is the alligator. */
    void playedBy(String name) {
        alligator = name;
    }

    /** Other words on the first button. */
    void sayAgain(String words) {
        again.setText(words);
    }

    boolean isOpen() {
        return isVisible();
    }

    void close() {
        setVisible(false);
        picture = null;
    }

    /** With the big picture the card is a strip at the bottom of the window. */
    private int top() {
        return picture == null ? (getHeight() - H) / 2 : getHeight() - H + 20;
    }

    @Override
    public void doLayout() {
        int y = top() + 218;
        again.setBounds(getWidth() / 2 + (Words.rightToLeft() ? 10 : -230), y, 220, 50);
        home.setBounds(getWidth() / 2 + (Words.rightToLeft() ? -230 : 10), y, 220, 50);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(shown)));
        if (picture == null) {
            g.setColor(new Color(8, 4, 2, 190));
            g.fillRect(0, 0, w, h);
            DamascusCard.paint(g, (w - W) / 2.0, top(), W, H, edge);
        } else {
            double k = Math.max(w / (double) picture.getWidth(), h / (double) picture.getHeight()) * (1.06 - 0.06 * shown);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int pw = (int) (picture.getWidth() * k);
            int ph = (int) (picture.getHeight() * k);
            g.drawImage(picture, (w - pw) / 2, (h - ph) / 2, pw, ph, null);
            g.setPaint(new GradientPaint(0, top() - 90, new Color(8, 4, 2, 0), 0, top() + 70, new Color(8, 4, 2, 225)));
            g.fillRect(0, top() - 90, w, h - top() + 90);
        }
        centered(g, title, Theme.display(900, 34f), edge, 92);
        centered(g, text, Theme.ui(600, 16f), Theme.CHALK, 134);
        centered(g, numbers, Theme.ui(600, 15f), Theme.CHALK_DIM, traitors.isEmpty() ? 172 : 163);
        centered(g, traitors, Theme.display(800, 19f), Theme.DANGER, 197);
        g.dispose();
    }

    private void centered(Graphics2D g, String line, java.awt.Font font, Color color, int y) {
        int wide = Words.width(g.getFontMetrics(font), line);
        g.setFont(wide > W - 60 ? font.deriveFont(font.getSize2D() * (W - 60) / wide) : font); // four long names
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        Words.draw(g, line, (getWidth() - Words.width(fm, line)) / 2f, top() + y);
    }
}
