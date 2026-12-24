package View.game;

import Model.Player;
import Model.StartRoll;
import View.ui.Anim;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.StillFrame;
import View.ui.Theme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.Consumer;

/**
 * "Who starts first?" over the board: a card with a die for every player.
 * It only shows the {@link StartRoll}; the controller rolls and decides
 * what comes next.
 */
final class StartRollCard extends JComponent {
    private static final int ROLL_MS = 950;
    private static final double GAP = 18;

    private final Timer glow = new Timer(1000 / 30, e -> repaintCards());
    private Runnable onRoll = () -> { };
    /** The board behind the card, painted once: only the card moves, so a frame costs little. */
    private final StillFrame board = new StillFrame();
    private Consumer<Graphics2D> behind = g -> { };
    private StartRoll start;
    private List<Player> players = List.of();
    private String line = "";
    private Color lineColor = Theme.CHALK_DIM;
    private float shown;
    private boolean armed;
    /** The player whose die is in the air, the number it will show, and how much of the throw is left. */
    private Player rolling;
    private int landing;
    private double left;
    private boolean tie;
    /** Grows from 0 to 1 when the winner is known. */
    private double won;

    StartRollCard() {
        setOpaque(true);
        setVisible(false);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                roll();
            }
        });
    }

    void onRoll(Runnable action) {
        this.onRoll = action;
    }

    /** Paints the screen that lies under the card. */
    void behind(Consumer<Graphics2D> painter) {
        this.behind = painter;
    }

    boolean isOpen() {
        return isVisible();
    }

    void open(StartRoll start, List<Player> players) {
        this.start = start;
        this.players = players;
        won = 0;
        tie = false;
        line = "The highest number goes first";
        setVisible(true);
        Anim.run(320, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) t;
            repaint();
        });
    }

    /** Shows whose turn it is to roll. A person rolls with a click or Space; a computer rolls by itself. */
    void await(Player player) {
        tie = false;
        armed = !player.isComputer();
        line = armed ? player.name() + ", click or press Space to roll" : player.name() + " (computer) is rolling...";
        lineColor = Theme.mix(Theme.player(player.color()), Color.WHITE, 0.45f);
        if (Quality.still()) {
            repaint();
        } else {
            glow.start();
        }
    }

    /** The current person asks to roll. Ignored while a die is in the air. */
    void roll() {
        if (armed) {
            armed = false;
            onRoll.run();
        }
    }

    /** Throws the player's die, then calls done. */
    void play(Player player, int number, double pace, Runnable done) {
        armed = false;
        glow.stop();
        rolling = player;
        landing = number;
        Sfx.get().play(Sfx.Sound.DICE_RATTLE);
        Anim.run((int) (ROLL_MS * pace), Anim.Ease.OUT_CUBIC, t -> {
            left = 1 - t;
            repaintCards();
        }, () -> {
            rolling = null;
            Sfx.get().play(Sfx.Sound.DICE_LAND);
            repaintCards();
            done.run();
        });
    }

    void showTie(List<Player> tied) {
        tie = true;
        line = "Tie! " + names(tied) + " roll again";
        lineColor = Theme.GOLD;
        Sfx.get().play(Sfx.Sound.SURPRISE);
        repaintCards();
    }

    void showWinner(Player winner) {
        line = winner.name() + " starts!";
        lineColor = Theme.GOLD;
        Sfx.get().play(Sfx.Sound.CORRECT);
        Anim.run(520, Anim.Ease.OUT_BACK, t -> {
            won = t;
            repaintCards();
        });
    }

    void close(Runnable done) {
        glow.stop();
        armed = false;
        Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) (1 - t);
            repaint();
        }, () -> {
            drop();
            done.run();
        });
    }

    /** Takes the card away at once, when the screen is left. */
    void drop() {
        glow.stop();
        armed = false;
        setVisible(false);
        board.clear();
    }

    /** "Aya and Nour", "Aya, Nour and Lama". */
    static String names(List<Player> tied) {
        List<String> names = tied.stream().map(Player::name).toList();
        int last = names.size() - 1;
        return last < 1 ? String.join("", names)
                : String.join(", ", names.subList(0, last)) + " and " + names.get(last);
    }

    // ------------------------------------------------------------------ drawing

    private double cardWidth() {
        double room = getWidth() * 0.9 - GAP * (players.size() - 1);
        return Math.min(230, room / Math.max(1, players.size()));
    }

    /** The part of the screen with the title, the cards and the text. Only this moves. */
    private Rectangle area() {
        double w = Math.max(620, players.size() * (cardWidth() + GAP)) + 120;
        double h = cardWidth() * 1.3 + 300;
        return new Rectangle((int) ((getWidth() - w) / 2), (int) ((getHeight() - h) / 2), (int) w, (int) h)
                .intersection(new Rectangle(0, 0, getWidth(), getHeight()));
    }

    private void repaintCards() {
        repaint(area());
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (start == null) {
            return;
        }
        board.paint(g0, getWidth(), getHeight(), behind);
        Graphics2D g = Theme.quality(g0);
        g.setColor(new Color(3, 12, 14, (int) (205 * Math.min(1, shown))));
        g.fillRect(0, 0, getWidth(), getHeight());
        if (shown > 0.02f) {
            g.setComposite(java.awt.AlphaComposite.SrcOver.derive(Math.min(1, shown)));
            double w = cardWidth();
            double h = w * 1.3;
            double x = (getWidth() - players.size() * w - (players.size() - 1) * GAP) / 2;
            double y = (getHeight() - h) / 2 + (1 - shown) * 26;
            centered(g, "Who starts first?", Theme.display(900, 40f), y - 56, Theme.CHALK);
            for (Player p : players) {
                paintPlayer(g, p, x, y, w, h);
                x += w + GAP;
            }
            centered(g, line, Theme.display(900, won > 0 ? 32f : 21f), y + h + 62, lineColor);
        }
        g.dispose();
    }

    private void paintPlayer(Graphics2D g0, Player p, double x, double y, double w, double h) {
        boolean winner = won > 0 && p == start.winner();
        boolean tied = tie && start.leaders().contains(p);
        boolean out = !start.isIn(p) || (tie && !tied) || (won > 0 && !winner);
        boolean turn = won == 0 && !tie && (p == rolling || (rolling == null && p == start.current()));
        Color c = Theme.player(p.color());
        double pulse = 0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 4);

        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x + w / 2, y + h / 2 - (turn ? 8 : 0));
        double grow = winner ? 1 + 0.09 * won : out ? 0.94 : 1;
        g.scale(grow, grow);
        if (out) {
            g.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.38f * Math.min(1, shown)));
        }
        if (winner || tied || turn) {
            Color light = winner || tied ? Theme.GOLD : c;
            for (int i = 4; i >= 1; i--) {
                double s = i * (winner ? 7 : 4 + 2 * pulse);
                g.setColor(Theme.alpha(light, 0.07f));
                g.fill(new RoundRectangle2D.Double(-w / 2 - s, -h / 2 - s, w + s * 2, h + s * 2, 30 + s, 30 + s));
            }
        }
        RoundRectangle2D shape = new RoundRectangle2D.Double(-w / 2, -h / 2, w, h, 30, 30);
        g.setColor(Theme.INK);
        g.fill(shape);
        g.setPaint(new GradientPaint(0, (float) (-h / 2), Theme.alpha(c, 0.5f), 0, (float) (h / 2), Theme.alpha(c, 0.06f)));
        g.fill(shape);
        g.setStroke(new BasicStroke(winner || tied ? 2.6f : 1.4f));
        g.setColor(winner || tied ? Theme.GOLD : Theme.alpha(c, 0.75f));
        g.draw(shape);

        Integer number = start.rollOf(p);
        boolean flying = p == rolling;
        double size = w * 0.36;
        double air = flying ? Math.abs(Math.sin(left * Math.PI * 2.5)) * left * h * 0.32 : 0;
        double cy = -h * 0.07;
        double shadow = size * (1.25 - air / h);
        g.setColor(new Color(0, 0, 0, (int) (95 - Math.min(50, air))));
        g.fill(new Ellipse2D.Double(-shadow / 2, cy + size * 0.62, shadow, size * 0.26));
        Die3D.paint(g, 0, cy - air, size, flying ? landing : number == null ? 0 : number, c, flying ? left * 2.2 : 0);

        centered0(g, fit(g, p.name(), Theme.display(900, 19f), w - 24), Theme.display(900, 19f), h * 0.335, Theme.CHALK);
        String under = number != null && !flying ? "Rolled " + number : p.isComputer() ? "Computer" : p.color().displayName();
        centered0(g, under, Theme.ui(700, 14f), h * 0.42, winner || tied ? Theme.GOLD : Theme.CHALK_DIM);
        g.dispose();
    }

    private static String fit(Graphics2D g, String text, Font font, double width) {
        FontMetrics fm = g.getFontMetrics(font);
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && fm.stringWidth(cut + "…") > width) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    private void centered(Graphics2D g, String text, Font font, double y, Color color) {
        Graphics2D at = (Graphics2D) g.create();
        at.translate(getWidth() / 2.0, 0);
        centered0(at, text, font, y, color);
        at.dispose();
    }

    private static void centered0(Graphics2D g, String text, Font font, double y, Color color) {
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, -g.getFontMetrics().stringWidth(text) / 2f, (float) y);
    }
}
