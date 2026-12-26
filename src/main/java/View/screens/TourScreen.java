package View.screens;

import View.Screen;
import View.ui.DamascusCard;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;

/** The first card of the three-minute tour: play it, or only watch it. */
public final class TourScreen extends Screen {
    private static final int W = 680;
    private static final int H = 400;
    private static final String KEY = System.getProperty("os.name", "").startsWith("Mac") ? "Cmd+R" : "Ctrl+R";

    private final GameButton play;
    private final GameButton watch;
    private final GameButton home;

    public TourScreen(Runnable onPlay, Runnable onWatch, Runnable onHome) {
        play = new GameButton("Play it", Icon.PLAY, GameButton.Variant.PRIMARY).size(54, 17f).onClick(onPlay);
        watch = new GameButton("Watch it", Icon.BOT, GameButton.Variant.SECONDARY).size(54, 17f).onClick(onWatch);
        home = new GameButton("Home", Icon.BACK, GameButton.Variant.GHOST).size(44, 15f).onClick(onHome);
        Card card = new Card();
        card.add(play);
        card.add(watch);
        card.add(home);
        add(card, BorderLayout.CENTER);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "home");
        getActionMap().put("home", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onHome.run();
            }
        });
    }

    @Override
    public void onShow() {
        play.requestFocusInWindow();
    }

    /** The plate with the words; the buttons lie on it. */
    private final class Card extends JComponent {
        private int top() {
            return (getHeight() - H) / 2;
        }

        @Override
        public void doLayout() {
            int middle = getWidth() / 2;
            play.setBounds(middle + (Words.rightToLeft() ? 10 : -250), top() + 232, 240, 54);
            watch.setBounds(middle + (Words.rightToLeft() ? -250 : 10), top() + 232, 240, 54);
            home.setBounds(middle - 70, top() + 304, 140, 44);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            DamascusCard.paint(g, (getWidth() - W) / 2.0, top(), W, H, Theme.GOLD);
            line(g, "Ludo in three minutes", Theme.display(900, 36f), Theme.GOLD, 92);
            line(g, "First the end of a Hard game, then The Hunt.", Theme.ui(600, 17f), Theme.CHALK, 138);
            line(g, "Play it for all four players, or lean back and watch.", Theme.ui(600, 17f), Theme.CHALK, 166);
            line(g, KEY + " or F5 starts over at any time.", Theme.ui(600, 14f), Theme.CHALK_DIM, 200);
            g.dispose();
        }

        private void line(Graphics2D g, String words, Font font, Color color, int y) {
            g.setFont(font);
            g.setColor(color);
            FontMetrics fm = g.getFontMetrics();
            Words.draw(g, words, (getWidth() - Words.width(fm, words)) / 2f, top() + y);
        }
    }
}
