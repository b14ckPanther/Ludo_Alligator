package View.game;

import Model.DiceRoll;
import Model.Game;
import Model.Player;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Segmented;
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
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Supplier;

/** The side panel of a game: the time, the speed of the computers, whose turn it is, the dice, the players and the log. */
final class GameSide {
    /** How fast computer turns are shown: Normal, Fast and Turbo. */
    private static final double[] COMPUTER_PACE = {0.6, 0.3, 0.1};
    private static final String[] SPEED_NAMES = {"Normal", "Fast", "Turbo"};
    /** The room between "Computer" and the choice of its speed. */
    private static final int SPEED_GAP = 12;
    /** The chosen computer speed; it is kept for the next game. -1 = not chosen yet. */
    private static int chosenSpeed = -1;

    private final Game game;
    private final Runnable speedChanged;
    private int computerSpeed;
    private final DiceView dice = new DiceView();
    private final GameButton rollButton = new GameButton("Roll the dice", Icon.DICE, GameButton.Variant.ACCENT);
    private final JLabel rollResult = Text.label(" ", Theme.ui(600, 14f), Theme.CHALK);
    private final JLabel clockLabel = Text.label("00:00", Theme.mono(600, 20f), Theme.CHALK);
    private final Timer clockTimer;
    private final Supplier<Player> shown;
    private final TurnCard turnCard;
    private final PlayerList players;
    private final GameLog feed = new GameLog();
    /** It takes the width of the scroll area, so nothing is cut off on the right. */
    private final JPanel side = new SidePanel();
    private final CardLayout infoCards = new CardLayout();
    private final JPanel info = new JPanel(infoCards);
    private boolean showingKey;

    /**
     * @param shown        the player on the turn card
     * @param speedChanged runs when another computer speed was chosen
     */
    GameSide(Game game, Supplier<Player> shown, Runnable speedChanged) {
        this.shown = shown;
        this.game = game;
        this.speedChanged = speedChanged;
        turnCard = new TurnCard(shown);
        players = new PlayerList(game, shown);
        clockTimer = new Timer(250, e -> clockLabel.setText(Theme.formatDuration(game.clock().elapsedMillis() / 1000)));
    }

    // ------------------------------------------------------------------ building it

    /** Puts the parts together, in a scroll area for small windows. */
    JComponent build(GameKeys keys, Runnable pause) {
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(0, Words.rightToLeft() ? 0 : 14, 0, Words.rightToLeft() ? 14 : 0));
        add(topRow(keys, pause));
        // how fast the computer players play; only shown when a computer plays (US-19)
        computerSpeed = chosenSpeed >= 0 ? chosenSpeed : (allComputers() ? 1 : 0);
        if (game.players().stream().anyMatch(Player::isComputer)) {
            add(speedRow(keys));
        }
        add(turnCard);
        add(diceTray());
        add(players);

        info.setOpaque(false);
        info.add(feed, "log");
        BoardKey key = new BoardKey(game.difficulty());
        int infoHeight = Math.max(200, key.getPreferredSize().height);
        info.add(key, "key");
        info.setPreferredSize(new Dimension(360, infoHeight));
        info.setMaximumSize(new Dimension(Integer.MAX_VALUE, infoHeight));
        add(info);
        side.add(Box.createVerticalGlue());

        Turned.round(side);
        JScrollPane scroll = Text.scroll(side);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(398, 10));
        return scroll;
    }

    /** Game time on the left; on the right a button that swaps the log and the board key, and the pause. */
    private JComponent topRow(GameKeys keys, Runnable pause) {
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel clockBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        clockBox.setOpaque(false);
        clockBox.add(new IconLabel(Icon.CLOCK));
        clockBox.add(clockLabel);
        top.add(clockBox, BorderLayout.WEST);
        GameButton keyButton = new GameButton("Board key", Icon.QUESTION, GameButton.Variant.SECONDARY).size(34, 13f);
        keyButton.setFocusable(false); // Space must roll the dice, not press this button
        keyButton.setToolTipText(Words.say("Board key or game log (K)"));
        keys.bind("K", "boardKey", keyButton::press);
        keyButton.onClick(() -> {
            showingKey = !showingKey;
            showInfo(false);
            keyButton.setText(showingKey ? "Game log" : "Board key");
        });
        GameButton pauseButton = new GameButton("", Icon.PAUSE, GameButton.Variant.SECONDARY).size(34, 13f);
        pauseButton.setFocusable(false);
        pauseButton.getAccessibleContext().setAccessibleName(Words.say("Pause"));
        pauseButton.setToolTipText(Words.say("Pause (Esc)"));
        pauseButton.onClick(pause);
        JPanel keyBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        keyBox.setOpaque(false);
        keyBox.add(keyButton);
        keyBox.add(pauseButton);
        top.add(keyBox, BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        return top;
    }

    private JComponent diceTray() {
        Surface tray = new Surface(new BorderLayout(), 24);
        tray.setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        String rule = switch (game.difficulty()) {
            case EASY -> "Easy: move the number on the die";
            case MEDIUM -> "<html>Medium: you move the step die times (Boost die - 1).<br>"
                    + "A Boost of 1 means no move. Home column: step die only.</html>";
            case HARD -> "<html>Hard: you move the step die times (UltraBoost die - 1).<br>"
                    + "An UltraBoost of 1 means no move. Home column: step die only.</html>";
        };
        tray.add(Hint.of(rule, Theme.ui(600, 12.5f), Theme.CHALK_FAINT), BorderLayout.NORTH);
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

    /** A row with a Normal / Fast / Turbo choice for the computer players. */
    private JComponent speedRow(GameKeys keys) {
        JPanel name = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        Segmented<Integer> speed = new Segmented<>(List.of(0, 1, 2), i -> SPEED_NAMES[i], computerSpeed) {
            /** Big letters make it wide: it takes only the room that "Computer" leaves. */
            @Override
            public Dimension getPreferredSize() {
                Dimension whole = super.getPreferredSize();
                int row = getParent() == null ? 0 : getParent().getWidth();
                int room = row - name.getPreferredSize().width - SPEED_GAP;
                return new Dimension(row > 0 ? Math.min(whole.width, room) : whole.width, whole.height);
            }
        };
        speed.setFocusable(false); // Space must roll the dice
        speed.getAccessibleContext().setAccessibleName(Words.say("Computer speed"));
        speed.setToolTipText(Words.say("Computer speed (S)"));
        keys.bind("S", "computerSpeed", () -> speed.choose((speed.value() + 1) % SPEED_NAMES.length));
        speed.onChange(i -> {
            computerSpeed = i;
            chosenSpeed = i;
            speedChanged.run();
        });
        JPanel row = new JPanel(new BorderLayout(SPEED_GAP, 0));
        row.setOpaque(false);
        name.setOpaque(false);
        name.add(new IconLabel(Icon.BOT));
        name.add(Text.label("Computer", Theme.ui(600, 13f), Theme.CHALK_DIM));
        row.add(name, BorderLayout.WEST);
        row.add(speed, BorderLayout.EAST);
        row.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        return row;
    }

    /** True when every player is played by the computer: then the game starts on Fast. */
    private boolean allComputers() {
        return game.players().stream().allMatch(Player::isComputer);
    }

    /** Adds a part to the side panel, left aligned, with a gap after it. */
    void add(JComponent part) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        int at = side.getComponentCount();
        // keep the glue at the bottom if it is already there
        if (at > 0 && side.getComponent(at - 1) instanceof Box.Filler) {
            at--;
        }
        side.add(part, at);
        side.add(Box.createVerticalStrut(12), at + 1);
        side.revalidate();
    }

    // ------------------------------------------------------------------ what it shows

    DiceView dice() {
        return dice;
    }

    GameButton rollButton() {
        return rollButton;
    }

    /** The button and the dice can be pressed or not, in the color of the player on the turn card. */
    void arm(boolean on) {
        Color color = Theme.player(shown.get().color());
        rollButton.setEnabled(on);
        rollButton.accent(color);
        dice.arm(on, color);
    }

    TurnCard turnCard() {
        return turnCard;
    }

    PlayerList players() {
        return players;
    }

    /** Short help text under the current player's name. */
    void setHint(String text) {
        turnCard.setHint(text);
    }

    void log(String message) {
        feed.add(message);
    }

    /** The text under the dice. */
    void showResult(String text, Color color) {
        rollResult.setText(text);
        rollResult.setForeground(color);
    }

    void showResult(DiceRoll roll) {
        showResult(describe(roll), roll.isSix() ? Theme.GOLD : Theme.CHALK);
    }

    void clearResult() {
        rollResult.setText(" ");
    }

    /** The text under the dice, for example "4 x (Boost 3 - 1) = 8 squares". */
    private static String describe(DiceRoll roll) {
        String squares = roll.moveSteps() == 1 ? " square" : " squares";
        String text = roll.hasMultiplier()
                ? roll.step() + " x (" + roll.kind().label() + " " + roll.multiplier() + " - 1) = " + roll.moveSteps() + squares
                : "Move " + roll.step() + squares;
        return roll.isSix() ? "Six! " + text + ", or bring a piece out" : text;
    }

    /** Adds the list of the X-ray, which takes the place of the log while it is on. */
    void addXray(JComponent list) {
        info.add(list, "xray");
    }

    /** Shows the list of the X-ray, or what was there before: the log or the board key. */
    void showInfo(boolean xray) {
        infoCards.show(info, xray ? "xray" : showingKey ? "key" : "log");
    }

    void runClock(boolean on) {
        if (on) {
            clockTimer.start();
        } else {
            clockTimer.stop();
        }
    }

    /** How fast the turns of this player are shown: 1 for a person, faster for a computer (US-19). */
    double paceOf(Player player) {
        return player.isComputer() ? COMPUTER_PACE[computerSpeed] : 1;
    }

    /** Computers at Turbo speed say nothing. */
    boolean isSilent(Player player) {
        return player.isComputer() && computerSpeed == COMPUTER_PACE.length - 1;
    }
}
