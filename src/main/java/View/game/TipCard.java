package View.game;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Settings;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A short tip over the board the first time a person has to do something. It never stops the game: it lies over the
 * windows of the room where nobody clicks, only its cross takes the mouse, and it goes away with the next action.
 */
public final class TipCard extends A11yComponent {
    /** What is explained, once each. */
    enum Tip {
        ROLL("Click the dice or press Space to roll. A six brings a piece out of the castle."),
        MOVE("Click a glowing piece, or press its number (1-4). Point at it to see where it lands."),
        QUESTION("You have 45 seconds. A right answer moves the piece forward, a wrong one moves it back."),
        PUSH("Click a glowing piece of another player to push it back."),
        POWER("Your guardian gave you a power. Click its sign or press P to use it, once in this game."),
        SURPRISE("A gift square opens a surprise. It can help you or hurt you. Space goes on."),
        HUNT("On red you hit hardest, but it can bite you there. A star protects you.");

        private final String text;

        Tip(String text) {
            this.text = text;
        }

        String text() {
            return text;
        }
    }

    private static final int SHOWN_MS = 14_000;
    private static final int TOP = 58;
    /** Higher up while a card is open, so the tip never lies on the card. */
    private static final int TOP_OVER_CARD = 14;
    private static final int WIDTH = 560;
    private static final int PAD = 18;
    /** Room of the side panel, so the tip stands over the middle of the board. */
    private static final int SIDE = 398;

    private final StillFrame still = new StillFrame();
    private Tip tip;
    private List<String> lines = List.of();
    private double in;
    private int turn;
    private boolean silent;
    private boolean resting;

    /** Never shows a tip, and the player still gets it in the first real game. */
    void silence() {
        silent = true;
    }

    /** No tips for a while; the ones that come up now are shown another time. */
    void rest(boolean on) {
        resting = on;
        close();
    }

    TipCard() {
        super(AccessibleRole.LABEL);
        setOpaque(false);
        setVisible(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                close();
            }
        });
    }

    /** The names under which the options keep what was already shown. */
    public static List<String> names() {
        return Arrays.stream(Tip.values()).map(Tip::name).toList();
    }

    /** Shows this tip if it was never shown before and tips are on. */
    void first(Tip next) {
        if (next == null || silent || resting || !Settings.on(Settings.Flag.TIPS) || !Settings.firstTime(next.name())) {
            return;
        }
        tip = next;
        lines = wrap(Words.say(next.text()), getFontMetrics(Theme.ui(600, 15f)), WIDTH - PAD * 2 - (Words.rightToLeft() ? 58 : 40));
        still.clear();
        getAccessibleContext().setAccessibleName(Words.say("Tip: " + next.text()));
        int mine = ++turn;
        in = 0;
        setVisible(true);
        Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
            in = t;
            repaint(left(), top() - 14, WIDTH, height() + 28);
        });
        Anim.delay(SHOWN_MS, () -> {
            if (turn == mine) {
                close();
            }
        });
    }

    Tip shown() {
        return isVisible() ? tip : null;
    }

    void close() {
        turn++;
        setVisible(false);
    }

    static List<String> wrap(String text, FontMetrics fm, int width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && Words.width(fm, longer) > width) {
                lines.add(line);
                line = word;
            } else {
                line = longer;
            }
        }
        lines.add(line);
        return lines;
    }

    private int top() {
        return tip == Tip.QUESTION || tip == Tip.SURPRISE ? TOP_OVER_CARD : TOP;
    }

    private int left() {
        return Math.max(12, (getWidth() - SIDE - WIDTH) / 2);
    }

    private int lineHeight() {
        return getFontMetrics(Theme.ui(600, 15f)).getHeight();
    }

    private int height() {
        return PAD * 2 + lineHeight() * lines.size();
    }

    /** Only the cross takes the mouse, so a tip is never in the way of a click on the board. */
    @Override
    public boolean contains(int x, int y) {
        int right = Words.rightToLeft() ? left() + 44 : left() + WIDTH;
        return x >= right - 44 && x < right && y >= top() && y < top() + 44;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(in)));
        g.translate(left(), top() - (1 - in) * 14);
        still.paint(g, WIDTH, height(), this::paintCard);
        g.dispose();
    }

    private void paintCard(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, WIDTH);
        Shape plate = DamascusCard.plate(1, 1, WIDTH - 2, height() - 2, 14);
        g.setColor(new Color(24, 12, 6, 236));
        g.fill(plate);
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(1.8f));
        g.draw(plate);
        g.fill(DamascusCard.star(PAD + 6, height() / 2.0, 9));
        g.setFont(Theme.ui(600, 15f));
        g.setColor(Theme.CHALK);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < lines.size(); i++) {
            Words.draw(g, lines.get(i), PAD + 28, PAD + fm.getAscent() + i * lineHeight());
        }
        g.setColor(Theme.CHALK_DIM);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int x = WIDTH - 26;
        g.drawLine(x - 5, 17, x + 5, 27);
        g.drawLine(x + 5, 17, x - 5, 27);
        g.dispose();
    }
}
