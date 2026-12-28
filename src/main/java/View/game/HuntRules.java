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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.util.ArrayList;
import java.util.List;

/** The rules of The Hunt on one card, before the first turn. */
final class HuntRules extends JComponent {
    private static final int W = 760;
    private static final int LINE = 54;
    private static final int H = 230 + 5 * LINE;
    private static final Color RED = new Color(0xFF3B2E);

    private record Rule(Color color, String name, String text) { }

    private static final Rule BETRAYAL = new Rule(new Color(0xB9A3C9), "Betrayal",
            "Once in a hunt, push a friend into the bite instead of you");
    private static final Rule CLOCK = new Rule(new Color(0xFFC85A), "The clock",
            "Once in a hunt, turn back time after a bite (T)");
    private static final List<Rule> RULES = List.of(
        new Rule(RED, "Red side", "The alligator lies here. Hard question, 3 hits"),
        new Rule(new Color(0xF0B84C), "Yellow sides", "Next to it. Medium question, 2 hits"),
        new Rule(new Color(0x4FC47A), "Green side", "Far from it. Easy question, 1 hit"),
        new Rule(Theme.GOLD, "Right answer", "You wound it, and it walks to the next side"),
        new Rule(RED, "Wrong answer", "It bites one of you on the red side. On a star you are safe"));

    private final GameButton start = new GameButton("Start (Space)", Icon.PLAY, GameButton.Variant.PRIMARY).size(50, 16f);
    private final List<Rule> rules = new ArrayList<>(RULES);
    private Runnable after;
    private double shown;

    HuntRules() {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() { });
        start.onClick(this::go);
        add(start);
    }

    void open(Runnable done) {
        after = done;
        setVisible(true);
        revalidate();
        Anim.run(300, Anim.Ease.OUT_CUBIC, t -> {
            shown = t;
            repaint();
        });
    }

    boolean isOpen() {
        return isVisible();
    }

    /** The player has read it. */
    void go() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    void close() {
        after = null;
        setVisible(false);
    }

    /** One line more: in this hunt friends can be betrayed. */
    void withBetrayal() {
        rules.add(BETRAYAL);
    }

    /** One line more: in this hunt a turn can be undone. */
    void withClock() {
        rules.add(CLOCK);
    }

    /** A player is the alligator: a wrong answer gives it a choice, and it does nothing by itself. */
    void withAlligator() {
        rules.set(3, new Rule(Theme.GOLD, "Right answer", "You wound it"));
        rules.set(4, new Rule(RED, "Wrong answer", "The alligator gets one more choice"));
        rules.add(5, new Rule(RED, "The alligator", "After every round: bite, walk one side, or dive"));
    }

    private int high() {
        return H + (rules.size() - RULES.size()) * LINE;
    }

    private int top() {
        return (getHeight() - high()) / 2;
    }

    @Override
    public void doLayout() {
        start.setBounds((getWidth() - 240) / 2, top() + high() - 92, 240, 50);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(shown)));
        g.setColor(new Color(8, 4, 2, 170));
        g.fillRect(0, 0, getWidth(), getHeight());
        int x = (getWidth() - W) / 2;
        int y = top();
        DamascusCard.paint(g, x, y, W, high(), Theme.GOLD);
        middle(g, "Empty its life before it eats all your pieces", 26f, y + 72);
        for (int i = 0; i < rules.size(); i++) {
            Rule rule = rules.get(i);
            double line = y + 104 + i * LINE;
            g.setColor(Theme.alpha(rule.color(), 0.13f));
            g.fill(DamascusCard.plate(x + 44, line, W - 88, LINE - 8, 9));
            g.setColor(rule.color());
            g.fill(DamascusCard.star(x + 72, line + (LINE - 8) / 2.0, 9));
            g.setFont(Theme.display(800, 18f));
            Words.draw(g, rule.name(), x + 96, (int) line + 29);
            g.setFont(Theme.ui(600, 15.5f));
            g.setColor(Theme.CHALK);
            Words.draw(g, rule.text(), x + 262, (int) line + 29);
        }
        g.dispose();
    }

    private void middle(Graphics2D g, String text, float size, int y) {
        g.setFont(Theme.display(900, size));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.GOLD);
        Words.draw(g, text, (getWidth() - Words.width(fm, text)) / 2, y);
    }
}
