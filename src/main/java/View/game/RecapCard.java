package View.game;

import Model.Game;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.stream.Collectors;

/**
 * "Previously...": the last things that happened in a game that is continued, how many pieces everyone has home and
 * whose turn it is. It closes by itself after a few seconds, or with a click or Space.
 */
final class RecapCard extends JComponent {
    static final int LINES = 3;
    private static final int SHOWN_MS = 5200;
    private static final double W = 560;
    private static final double H = 340;

    private List<String> lines = List.of();
    private String home = "";
    private String next = "";
    private float shown;
    private Runnable after;

    RecapCard() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                close();
            }
        });
    }

    boolean isOpen() {
        return isVisible();
    }

    void open(Game game, Runnable whenClosed) {
        lines = lastLines(game.recentLog());
        home = home(game);
        next = "Now it's " + game.currentPlayer().name() + "'s turn";
        after = whenClosed;
        shown = 0;
        setVisible(true);
        Anim.run(320, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) t;
            repaint();
        });
        Anim.delay(SHOWN_MS, () -> {
            if (after == whenClosed) {
                close();
            }
        });
    }

    static List<String> lastLines(List<String> log) {
        return log.subList(Math.max(0, log.size() - LINES), log.size());
    }

    /** For example: Pieces home: Aya 2, Nour 0. */
    static String home(Game game) {
        return game.players().stream().map(p -> p.name() + " " + game.finishedCount(p))
                .collect(Collectors.joining(", ", "Pieces home: ", ""));
    }

    void close() {
        Runnable then = after;
        drop();
        if (then != null) {
            then.run();
        }
    }

    /** The screen is left: closes without going on. */
    void drop() {
        after = null;
        setVisible(false);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setColor(new Color(14, 7, 3, (int) (170 * shown)));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive(shown));
        g.translate(getWidth() / 2.0, getHeight() / 2.0 + (1 - shown) * 24);
        DamascusCard.paint(g, -W / 2, -H / 2, W, H, Theme.GOLD);
        g.setFont(Theme.display(900, 34f));
        centered(g, "Previously...", -92, Theme.GOLD);
        g.setFont(Theme.ui(500, 16f));
        for (int i = 0; i < lines.size(); i++) {
            centered(g, lines.get(i), -46 + i * 28, Theme.CHALK);
        }
        g.setFont(Theme.ui(600, 14f));
        centered(g, home, 54, Theme.CHALK_DIM);
        g.setFont(Theme.display(900, 21f));
        centered(g, next, 92, Theme.CHALK);
        g.setFont(Theme.ui(600, 12.5f));
        centered(g, "Click or press Space to continue", 126, Theme.CHALK_DIM);
        g.dispose();
    }

    private static void centered(Graphics2D g, String text, int y, Color color) {
        FontMetrics fm = g.getFontMetrics();
        String fits = Text.fit(Words.say(text), (int) W - 84, fm::stringWidth);
        g.setColor(color);
        Words.draw(g, fits, -Words.width(fm, fits) / 2f, y);
    }
}
