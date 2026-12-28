package View.game;

import Model.AlligatorMove;
import Model.Hunt;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.GameButton;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The turn of the player who is the alligator: bite, walk, dive or stay. After a dive it first picks the side where it
 * comes up. The card covers only the side panel, so the board stays free for clicks.
 */
final class AlligatorCard extends JComponent {
    /** The moves in the order of their keys: 1 to 4, and 0 for the last one. */
    static final List<AlligatorMove> MOVES = List.of(AlligatorMove.BITE, AlligatorMove.WALK_ON, AlligatorMove.WALK_BACK,
            AlligatorMove.DIVE, AlligatorMove.STAY);
    static final List<String> SIDES = List.of("Top", "Right", "Bottom", "Left");
    private static final int W = 376;
    private static final int TOP = 196;
    private static final int LINE = 60;
    private static final Color RED = new Color(0xEB403A);

    private final Map<AlligatorMove, GameButton> moves = new EnumMap<>(AlligatorMove.class);
    private final List<GameButton> sides = new ArrayList<>();
    private String name = "";
    private int choices;
    private boolean under;
    private double shown;

    AlligatorCard(Consumer<AlligatorMove> onMove, IntConsumer onSide) {
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() { });
        for (AlligatorMove move : MOVES) {
            GameButton button = button(label(move), move == AlligatorMove.BITE ? GameButton.Variant.ACCENT
                    : GameButton.Variant.SECONDARY);
            button.accent(RED);
            button.onClick(() -> onMove.accept(move));
            moves.put(move, button);
        }
        for (int i = 0; i < SIDES.size(); i++) {
            int side = i;
            GameButton button = button(SIDES.get(i) + " (" + (i + 1) + ")", GameButton.Variant.SECONDARY);
            button.onClick(() -> onSide.accept(side));
            sides.add(button);
        }
    }

    private GameButton button(String text, GameButton.Variant variant) {
        GameButton button = new GameButton(text, variant).size(LINE - 10, 16f);
        button.setFocusable(false);
        add(button);
        return button;
    }

    static String label(AlligatorMove move) {
        return switch (move) {
            case BITE -> "Bite (1)";
            case WALK_ON -> "Walk on (2)";
            case WALK_BACK -> "Walk back (3)";
            case DIVE -> "Dive (4)";
            case STAY -> "Stay here (0)";
        };
    }

    void open(Hunt hunt) {
        boolean wasOpen = isVisible();
        name = hunt.alligator().name();
        choices = hunt.choices();
        under = hunt.isUnder();
        Set<AlligatorMove> can = hunt.alligatorMoves();
        moves.forEach((move, button) -> {
            button.setVisible(!under);
            button.setEnabled(can.contains(move));
        });
        sides.forEach(button -> button.setVisible(under));
        setVisible(true);
        revalidate();
        repaint();
        if (!wasOpen) {
            Anim.run(220, Anim.Ease.OUT_CUBIC, t -> {
                shown = t;
                repaint();
            });
        }
    }

    boolean isOpen() {
        return isVisible();
    }

    void close() {
        setVisible(false);
    }

    private int high() {
        return TOP + (under ? sides.size() : MOVES.size()) * LINE + 20;
    }

    private int left() {
        return getWidth() - W - 14; // the side panel is on the right in every language
    }

    private int top() {
        return Math.max(10, (getHeight() - high()) / 2);
    }

    /** Clicks next to the card go to the board. */
    @Override
    public boolean contains(int x, int y) {
        return x >= left() && x < left() + W && y >= top() && y < top() + high();
    }

    @Override
    public void doLayout() {
        int y = top() + TOP;
        for (GameButton button : under ? sides : MOVES.stream().map(moves::get).toList()) {
            button.setBounds(left() + 26, y, W - 52, LINE - 10);
            y += LINE;
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(shown)));
        int y = top();
        DamascusCard.paint(g, left(), y, W, high(), RED);
        HuntArt.medallion(g, left() + W / 2.0, y + 68, 32);
        middle(g, "The alligator's turn", Theme.ui(700, 14f), new Color(0xF0A090), y + 122);
        middle(g, name, Theme.display(900, 25f), Theme.CHALK, y + 150);
        middle(g, under ? "Where do you come up?" : choices == 1 ? "1 choice left" : choices + " choices left",
                Theme.ui(600, 14f), Theme.CHALK_DIM, y + 175);
        g.dispose();
    }

    private void middle(Graphics2D g, String text, Font font, Color color, int y) {
        g.setFont(font);
        g.setColor(color);
        Words.draw(g, text, left() + (W - Words.width(g.getFontMetrics(), text)) / 2f, y);
    }
}
