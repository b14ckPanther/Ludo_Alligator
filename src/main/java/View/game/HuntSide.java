package View.game;

import Model.Hunt;
import Model.Piece;
import Model.Player;
import View.MainFrame;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Surface;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Turned;
import View.ui.Words;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The side panel of the hunt: the life of the alligator, whose turn it is, the dice, the team and the log. */
final class HuntSide {
    private final DiceView dice = new DiceView();
    private final GameButton rollButton = new GameButton("Roll the dice", Icon.DICE, GameButton.Variant.ACCENT);
    private final JLabel rollResult = Text.label(" ", Theme.ui(600, 14f), Theme.CHALK);
    private final HuntBar bar;
    private final TurnCard turnCard;
    private final HuntTeam team;
    private final GameLog feed = new GameLog();

    /**
     * @param shown the player on the turn card
     * @param eaten the pieces that the player has seen being eaten
     */
    HuntSide(Hunt hunt, Supplier<Player> shown, Predicate<Piece> eaten) {
        bar = new HuntBar(hunt);
        turnCard = new TurnCard(shown);
        team = new HuntTeam(hunt, shown, eaten);
    }

    JComponent build(Runnable pause) {
        JPanel side = new SidePanel();
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(0, Words.rightToLeft() ? 0 : 14, 0, Words.rightToLeft() ? 14 : 0));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(Text.label("The Hunt", Theme.display(900, 24f), Theme.GOLD), BorderLayout.WEST);
        GameButton pauseButton = new GameButton("", Icon.PAUSE, GameButton.Variant.SECONDARY).size(34, 13f);
        pauseButton.setFocusable(false);
        pauseButton.getAccessibleContext().setAccessibleName(Words.say("Pause"));
        pauseButton.setToolTipText(Words.say("Pause (Esc)"));
        pauseButton.onClick(pause);
        top.add(pauseButton, BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        for (JComponent part : List.of(top, bar, turnCard, diceTray(), team, feed)) {
            part.setAlignmentX(Component.LEFT_ALIGNMENT);
            side.add(part);
            side.add(Box.createVerticalStrut(12));
        }
        feed.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        side.add(Box.createVerticalGlue());
        Turned.round(side);
        JScrollPane scroll = Text.scroll(side);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(398, 10));
        scroll.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 10, 0, 18, 18));
        return scroll;
    }

    private JComponent diceTray() {
        Surface tray = new Surface(new BorderLayout(), 24);
        tray.setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        tray.add(Hint.of("<html><font color='#FF5A4A'>Red side</font>: hard question, 3 hits, it can bite<br>"
                + "<font color='#F0B84C'>Yellow</font>: medium, 2 hits. "
                + "<font color='#4FC47A'>Green</font>: easy, 1 hit</html>", Theme.ui(600, 13f), Theme.CHALK_DIM), BorderLayout.NORTH);
        dice.setPreferredSize(new Dimension(300, 100));
        tray.add(dice, BorderLayout.CENTER);
        JPanel under = new JPanel();
        under.setOpaque(false);
        under.setLayout(new BoxLayout(under, BoxLayout.Y_AXIS));
        under.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        rollResult.setAlignmentX(Component.CENTER_ALIGNMENT);
        rollResult.setHorizontalAlignment(JLabel.CENTER);
        rollResult.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        under.add(rollResult);
        under.add(Box.createVerticalStrut(10));
        rollButton.size(50, 16f);
        rollButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        under.add(rollButton);
        tray.add(under, BorderLayout.SOUTH);
        tray.setMaximumSize(new Dimension(Integer.MAX_VALUE, tray.getPreferredSize().height));
        return tray;
    }
    DiceView dice() {
        return dice;
    }

    HuntBar bar() {
        return bar;
    }

    TurnCard turnCard() {
        return turnCard;
    }

    HuntTeam team() {
        return team;
    }

    void onRoll(Runnable action) {
        dice.onRoll(action);
        rollButton.onClick(action);
    }

    /** The button and the die can be pressed, in the color of this player. */
    void setRollEnabled(boolean on, Player player) {
        rollButton.setEnabled(on);
        rollButton.accent(Theme.player(player.color()));
        dice.arm(on, Theme.player(player.color()));
    }

    /** The text under the dice. */
    void showResult(String text) {
        rollResult.setText(text);
    }

    void clearResult() {
        rollResult.setText(" ");
    }

    void setHint(String text) {
        turnCard.setHint(text);
    }

    void log(String message) {
        feed.add(message);
    }
}
