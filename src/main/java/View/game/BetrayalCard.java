package View.game;

import Model.Hunt;
import Model.Piece;
import Model.PlayerColor;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.GameButton;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * "Betray a friend?" The alligator is about to bite, and the owner of the piece has eight seconds to push a friend's
 * piece into the bite. The card covers only the side panel: the board stays free, and the pieces can be clicked there too.
 */
final class BetrayalCard extends JComponent {
    static final int SECONDS = 8;
    /** Three friends with two pieces each. */
    static final int MOST = 6;
    private static final int W = 376;
    private static final int TOP = 190;
    private static final int LINE = 48;
    private static final int UNDER = 76;

    private final Consumer<Piece> onPush;
    private final GameButton take = new GameButton("Take the bite (0)", GameButton.Variant.SECONDARY).size(44, 15f);
    private final TurnTimer timer;
    private final List<GameButton> buttons = new ArrayList<>();
    private List<Piece> friends = List.of();
    private String name = "";
    private PlayerColor who = PlayerColor.RED;
    private BoardView board;
    private double shown;

    BetrayalCard(Consumer<Piece> onPush, Runnable onTake) {
        this.onPush = onPush;
        timer = new TurnTimer(SECONDS, () -> System.nanoTime() / 1_000_000, this::repaint, onTake);
        setOpaque(false);
        setVisible(false);
        addMouseListener(new MouseAdapter() { });
        take.setFocusable(false);
        take.onClick(onTake);
        add(take);
    }

    void open(Hunt hunt, BoardView view) {
        board = view;
        buttons.forEach(this::remove);
        buttons.clear();
        friends = hunt.betrayable();
        who = hunt.threatened().color();
        name = hunt.ownerOf(hunt.threatened()).name();
        for (Piece friend : friends) {
            String side = switch (hunt.levelAt(friend.position())) {
                case HARD -> "red side";
                case MEDIUM -> "yellow side";
                case EASY -> "green side";
            };
            GameButton button = new GameButton((buttons.size() + 1) + "   " + hunt.ownerOf(friend).name() + ", " + side,
                    GameButton.Variant.SECONDARY).size(LINE - 8, 14f);
            button.setFocusable(false);
            button.onClick(() -> onPush.accept(friend));
            button.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    board.pointAt(friend);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    board.pointAt(null);
                }
            });
            buttons.add(button);
            add(button);
        }
        BetrayalCutIn.prepare(who);
        setVisible(true);
        revalidate();
        Sfx.get().play(Sfx.Sound.BLOCKED);
        timer.renew();
        timer.go();
        Anim.run(220, Anim.Ease.OUT_CUBIC, t -> {
            shown = t;
            repaint();
        });
    }

    boolean isOpen() {
        return isVisible();
    }

    /** The clock stands still while the game is paused. */
    void hold() {
        timer.hold();
    }

    void goOn() {
        timer.go();
    }

    void close() {
        timer.renew();
        setVisible(false);
    }

    private int high() {
        return TOP + friends.size() * LINE + UNDER;
    }

    private int left() {
        return getWidth() - W - 14;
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
        for (GameButton button : buttons) {
            button.setBounds(left() + 66, y, W - 92, LINE - 8);
            y += LINE;
        }
        take.setBounds(left() + 26, y + 6, W - 52, 44);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setComposite(AlphaComposite.SrcOver.derive((float) Anim.clamp01(shown)));
        int x = left();
        int y = top();
        DamascusCard.paint(g, x, y, W, high(), Theme.DANGER);
        timer.paint(g, x + W / 2.0, y + 66, 25);
        middle(g, "Betray a friend?", Theme.display(900, 27f), Theme.DANGER, y + 124);
        middle(g, name + ", it is going to bite you.", Theme.ui(700, 14.5f), Theme.CHALK, y + 149);
        middle(g, "Push one of them, only once in a hunt:", Theme.ui(600, 13f), Theme.CHALK_DIM, y + 171);
        for (int i = 0; i < friends.size(); i++) {
            if (friends.get(i) == board.hovered) {
                g.setColor(Theme.alpha(Theme.DANGER, 0.45f));
                g.fill(DamascusCard.plate(x + 22, y + TOP + i * LINE - 4, W - 44, LINE, 9));
            }
            DamascusArt.medallion(g, friends.get(i).color(), x + 45, y + TOP + i * LINE + (LINE - 8) / 2.0, 16);
        }
        g.dispose();
    }

    private void middle(Graphics2D g, String text, Font font, Color color, int y) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        Words.draw(g, text, left() + (W - Words.width(fm, text)) / 2f, y);
    }
}
