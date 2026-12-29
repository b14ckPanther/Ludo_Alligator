package View.game;

import Model.Player;
import Model.StartRoll;
import View.ui.DamascusCard;
import View.ui.Anim;
import View.ui.GlowAtlas;
import View.ui.Kept;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.SoftShapes;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * "Who starts first?" over the board: a card with a die for every player.
 * It only shows the {@link StartRoll}; the controller rolls and decides
 * what comes next.
 */
final class StartRollCard extends JComponent {
    private static final int ROLL_MS = 950;
    private static final double GAP = 22;
    /** Room round the picture of a card for its shadow. */
    private static final int EDGE = 26;
    /** The part of the gate picture behind every man: left, top and width, from 0 to 1. */
    private static final double[][] WALLS = {{0.30, 0.18, 0.20}, {0.52, 0.36, 0.20}, {0.66, 0.34, 0.20}, {0.80, 0.24, 0.20}};
    private static final Color TITLE = new Color(0xF3D08A);
    private static final Color NIGHT = new Color(0x120906);
    private static final Color LAMP = new Color(0xFFB45A);
    /** The light behind a card, by its color. */
    private static final Map<Integer, BufferedImage> LIGHTS = new HashMap<>();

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
        // the game doesn't show the gate and the seats of the setup any more
        Kept.letGo("start/");
        Kept.letGo("seat/");
        GlowAtlas.letGo();
    }

    /** "Aya and Nour", "Aya, Nour and Lama". */
    static String names(List<Player> tied) {
        List<String> names = tied.stream().map(Player::name).toList();
        int last = names.size() - 1;
        return last < 1 ? String.join("", names)
                : String.join(", ", names.subList(0, last)) + (Words.rightToLeft() ? ", " : " and ") + names.get(last);
    }

    // ------------------------------------------------------------------ drawing

    /** Height of a card for one unit of width. */
    private static final double TALL = 1.62;

    private double cardWidth() {
        return cardWidth(getWidth(), getHeight(), players.size());
    }

    private static double cardWidth(int width, int height, int players) {
        double room = width * 0.9 - GAP * (players - 1);
        return Math.min(Math.min(250, (height - 250) / TALL), room / Math.max(1, players));
    }

    /** The part of the screen with the title, the cards and the text. Only this moves. */
    private Rectangle area() {
        double w = Math.max(620, players.size() * (cardWidth() + GAP)) + 120;
        double h = cardWidth() * TALL + 320;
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
        g.setColor(new Color(14, 7, 3, (int) (205 * Math.min(1, shown))));
        g.fillRect(0, 0, getWidth(), getHeight());
        if (shown > 0.02f) {
            g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1, shown)));
            double w = cardWidth();
            double h = w * TALL;
            double x = (getWidth() - players.size() * w - (players.size() - 1) * GAP) / 2;
            double y = (getHeight() - h) / 2 + (1 - shown) * 26;
            paintTitle(g, y - 52);
            for (Player p : players) {
                paintPlayer(g, p, x, y, w, h);
                x += w + GAP;
            }
            centered(g, line, Theme.display(900, won > 0 ? 34f : 22f), y + h + 66, lineColor);
        }
        g.dispose();
    }

    /** The question, between two lines of brass that end in a star. */
    private void paintTitle(Graphics2D g, double y) {
        String title = "Who starts first?";
        Font font = Theme.display(900, 44f);
        centered(g, title, font, y, TITLE);
        double half = Words.width(g.getFontMetrics(font), title) / 2.0 + 26;
        double mid = getWidth() / 2.0;
        for (int side = -1; side <= 1; side += 2) {
            double from = mid + side * half;
            g.setColor(DamascusCard.BRASS);
            g.fill(DamascusCard.star(from, y - 14, 8));
            g.setStroke(new BasicStroke(1.4f));
            g.setPaint(new GradientPaint((float) from, 0, DamascusCard.BRASS,
                    (float) (from + side * 150), 0, Theme.alpha(DamascusCard.BRASS, 0f)));
            g.draw(new Line2D.Double(from + side * 14, y - 14, from + side * 150, y - 14));
        }
    }

    /** Makes the card of every player before the screen is seen. */
    static void ahead(Graphics2D g, List<Player> players, int width, int height) {
        double w = cardWidth(width, height, players.size());
        for (Player p : players) {
            g.drawImage(card(p, w, GlowAtlas.scale(g)), 0, 0, null);
        }
    }

    /** The plate with the man on it: it never changes, so it is painted once. */
    private static BufferedImage card(Player p, double w, double scale) {
        double sharp = Math.ceil(scale - 0.01);
        String name = "start/" + p.color() + "/" + p.name() + "/" + p.isComputer() + "/" + Math.round(w * sharp);
        return Kept.get(name, () -> makeCard(p, w, sharp));
    }

    private static BufferedImage makeCard(Player p, double w, double scale) {
        double h = w * TALL;
        BufferedImage picture = new BufferedImage((int) Math.ceil((w + 2 * EDGE) * scale), (int) Math.ceil((h + 2 * EDGE) * scale),
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(picture.createGraphics());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.scale(scale, scale);
        g.translate(EDGE, EDGE);
        Color c = Theme.player(p.color());
        DamascusCard.paint(g, 0, 0, w, h, c);

        // the window with the man, in the light of his color
        double side = 14;
        double top = 14 + DamascusCard.BAND;
        double floor = h * 0.70;
        Shape window = DamascusCard.plate(side, top, w - side * 2, floor - top, 10);
        Graphics2D gw = (Graphics2D) g.create();
        gw.clip(window);
        // the wall by the gate, another part of it behind every man
        BufferedImage gate = DamascusArt.gate();
        double[] v = WALLS[p.color().ordinal() % WALLS.length];
        double z = Math.max((w - side * 2) / (v[2] * gate.getWidth()), (floor - top) / (0.5 * gate.getHeight()));
        gw.drawImage(gate, new AffineTransform(z, 0, 0, z, side - v[0] * gate.getWidth() * z,
                top - v[1] * gate.getHeight() * z), null);
        gw.setColor(new Color(12, 6, 3, 130));
        gw.fill(window);
        gw.setPaint(new RadialGradientPaint((float) (w / 2), (float) (top + (floor - top) * 0.42f), (float) (w * 0.62),
                new float[]{0f, 1f}, new Color[]{Theme.alpha(Theme.mix(c, LAMP, 0.2f), 0.55f), Theme.alpha(c, 0f)}));
        gw.fill(window);
        BufferedImage man = DamascusArt.small("gate/" + p.color().name().toLowerCase(Locale.ROOT));
        double k = (floor - top) * 1.62 / man.getHeight();
        gw.drawImage(man, new AffineTransform(k, 0, 0, k, w / 2 - man.getWidth() * k / 2, top + 12), null);
        gw.setPaint(new GradientPaint(0, (float) (floor - h * 0.20), Theme.alpha(NIGHT, 0f), 0, (float) floor, Theme.alpha(NIGHT, 0.92f)));
        gw.fill(window);
        gw.dispose();
        g.setStroke(new BasicStroke(2f));
        g.setColor(Theme.mix(c, DamascusCard.BRASS, 0.35f));
        g.draw(window);

        Font font = Theme.display(900, 23f);
        Graphics2D gt = (Graphics2D) g.create();
        gt.translate(w / 2, 0);
        centered0(gt, fit(gt, Words.name(p.name()), font, w - 40), font, h * 0.835, Theme.CHALK);
        gt.dispose();
        g.dispose();
        return picture;
    }

    private void paintPlayer(Graphics2D g0, Player p, double x, double y, double w, double h) {
        Look look = lookOf(p);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.translate(x + w / 2, y + h / 2 - (look == Look.TURN ? 10 : 0));
        double grow = switch (look) {
            case WINNER -> 1 + 0.08 * won;
            case OUT -> 0.94;
            default -> 1;
        };
        g.scale(grow, grow);
        if (look.lit()) {
            paintLantern(g, p, look, w, h);
        }
        BufferedImage card = card(p, w, GlowAtlas.scale(g0));
        double k = (w + 2 * EDGE) / card.getWidth();
        g.drawImage(card, new AffineTransform(k, 0, 0, k, -w / 2 - EDGE, -h / 2 - EDGE), null);
        if (look.lit()) {
            g.setStroke(new BasicStroke(look.gold() ? 3f : 2f));
            g.setColor(look.gold() ? Theme.GOLD : Theme.mix(Theme.player(p.color()), Color.WHITE, 0.25f));
            g.draw(DamascusCard.plate(-w / 2 - 3, -h / 2 - 3, w + 6, h + 6, 24));
        }
        paintDie(g, p, w, h);
        centered0(g, under(p), Theme.ui(700, 14f), h * 0.395, look.gold() ? Theme.GOLD : Theme.CHALK_DIM);
        if (look == Look.OUT) {
            // out of the light, but still there
            g.setColor(Theme.alpha(NIGHT, 0.68f));
            g.fill(DamascusCard.plate(-w / 2, -h / 2, w, h, 22));
        }
        g.dispose();
    }

    /** How a player's plate looks at this moment. */
    private enum Look {
        WINNER, TIED, TURN, WAITING, OUT;

        boolean gold() {
            return this == WINNER || this == TIED;
        }

        boolean lit() {
            return gold() || this == TURN;
        }
    }

    private Look lookOf(Player p) {
        if (won > 0) {
            return p == start.winner() ? Look.WINNER : Look.OUT;
        }
        if (tie) {
            return start.leaders().contains(p) ? Look.TIED : Look.OUT;
        }
        if (p == rolling || (rolling == null && p == start.current())) {
            return Look.TURN;
        }
        return start.isIn(p) ? Look.WAITING : Look.OUT;
    }

    /** The light of a lantern behind the plate. */
    private void paintLantern(Graphics2D g, Player p, Look look, double w, double h) {
        double pulse = 0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 4);
        Color light = look.gold() ? Theme.GOLD : Theme.mix(Theme.player(p.color()), Color.WHITE, 0.2f);
        double reach = 1.02 + 0.06 * pulse;
        GlowAtlas.of(LIGHTS.computeIfAbsent(light.getRGB() & 0xFFFFFF, GlowAtlas::soft))
                .draw(g, -w * reach, -h * 0.86 * reach, 2 * w * reach, 2 * h * 0.86 * reach,
                        Math.min(1, shown) * (0.62 + 0.25 * pulse));
    }

    /** The die of a player with its shadow: in the air while it is thrown, else with its number up. */
    private void paintDie(Graphics2D g, Player p, double w, double h) {
        boolean flying = p == rolling;
        Integer number = start.rollOf(p);
        double size = w * 0.40;
        double air = flying ? Math.abs(Math.sin(left * Math.PI * 2.5)) * left * h * 0.30 : 0;
        double cy = h * 0.115;
        double shadow = size * (1.02 - 0.5 * air / h);
        SoftShapes.disc(g, Color.BLACK, (int) (120 - Math.min(70, air)) / 255.0, 0, cy + size * 0.47, shadow / 2, size * 0.11);
        BufferedImage die = DamascusArt.small(flying ? dieName(left, landing) : dieName(0, number == null ? 0 : number));
        double d = size * 1.5 / die.getWidth();
        g.drawImage(die, new AffineTransform(d, 0, 0, d, -size * 0.75, cy - air - size * 0.75), null);
    }

    /** The words under the die: the number, or who this is before the roll. */
    private String under(Player p) {
        Integer number = start.rollOf(p);
        if (number != null && p != rolling) {
            return "Rolled " + number;
        }
        return p.isComputer() ? "Computer" : p.color().displayName();
    }

    /** The picture of the die: it turns while it is in the air, then lies with its number up (0: not rolled yet). */
    static String dieName(double left, int number) {
        return left > 0.06 ? String.format("die-roll-%02d", (int) (left * DamascusArt.ROLL_FRAMES * 1.5) % DamascusArt.ROLL_FRAMES)
                : "die-" + number;
    }

    private static String fit(Graphics2D g, String text, Font font, double width) {
        FontMetrics fm = g.getFontMetrics(font);
        if (Words.width(fm, text) <= width) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && Words.width(fm, cut + "…") > width) {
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
        Words.draw(g, text, -Words.width(g.getFontMetrics(), text) / 2f, (float) y);
    }
}
