package View.screens;

import View.ui.Turned;
import View.ui.Quality;
import Model.Alligator;
import Model.BotStyle;
import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import Model.PlayerName;
import Model.SetupException;
import Model.Teams;
import View.MainFrame;
import View.Screen;
import View.ui.Anim;
import View.ui.Field;
import View.ui.FrameClock;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Reveal;
import View.ui.Segmented;
import View.ui.Sfx;
import View.ui.Settings;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * New game setup (P-SET-1 to P-SET-4), made like the lobby of a game.
 * The players sit in a row of four seats: each seat has a big pawn on a lit
 * stand, a name, the four colors and Person / Computer. A free seat can be
 * clicked to add a player. Under the seats are the three boards to choose from.
 * The values are checked by GameConfig in the model; this screen only shows
 * the error and marks the seat.
 *
 * <p>This class puts the screen together and keeps the setup. A seat is a
 * {@link SetupSeat}, a board to choose is a {@link SetupLevelTile} and the
 * line left of Start is a {@link SetupStatus}.
 */
public final class SetupScreen extends Screen {

    private static final String GROWL = "hunt/growl";
    private static final int COUNT_WIDTH = 318;
    private static final int SHORT_COUNT_WIDTH = 150;

    private final Segmented<Integer> count;
    /** True when the seats are for The Hunt: one team, no levels to choose. */
    private final boolean hunt;
    private final SetupBoardPick boardPick;
    private final List<SetupLevelTile> tiles = new ArrayList<>();
    private final List<SetupSeat> seats = new ArrayList<>();
    private final SetupStatus status = new SetupStatus(this);
    private final BiConsumer<GameConfig, Alligator> onStart;
    /** The Hunt with a player as the alligator: another picture in the place of the seats. */
    private final SetupDuel duel;
    private final GameButton alligator = new GameButton("The alligator", Icon.ALLIGATOR, GameButton.Variant.SECONDARY).size(42, 14f);
    private final JPanel seatRow;
    private final JPanel tileRow;
    private Difficulty difficulty = Difficulty.EASY;
    private final GameButton start;
    private final Reveal startReveal;
    private final SetupSwitch powers;
    private final SetupSwitch blitz;
    private final SetupSwitch teams;
    private final Reveal headerReveal;
    private final GameButton allComputers = new GameButton("All computers", Icon.BOT, GameButton.Variant.SECONDARY).size(42, 14f);
    private JPanel tools;
    /** What the tools at the top must leave free: Back and the title. */
    private int titleWidth;
    private int computersWidth;
    /** In a small window the choice of players shows only the numbers. */
    private boolean shortCount;
    private boolean shortComputers;
    private final SetupRoom room = new SetupRoom(this::repaint);
    /** Keeps the room, the men and the dice alive and shines the Start button. Runs only while the screen is shown. */
    private final FrameClock life = new FrameClock(this::tick);
    private final long born = System.nanoTime();
    private double lastShine;

    /**
     * @param previous last game's setup to fill in again, or null
     * @param onStart  called with a valid config when the player presses Start
     * @param onBack   called when the player goes back to Home
     */
    public SetupScreen(GameConfig previous, Consumer<GameConfig> onStart, Runnable onBack) {
        this(previous, null, (config, nobody) -> onStart.accept(config), onBack, false);
    }

    /**
     * The seats for The Hunt: a team of one to four.
     *
     * @param before  who was the alligator in the last hunt, or null
     * @param onStart gets the team and the player who is the alligator, or null
     */
    public static SetupScreen forHunt(GameConfig previous, Alligator before, BiConsumer<GameConfig, Alligator> onStart,
                                      Runnable onBack) {
        SetupScreen screen = new SetupScreen(previous, before, onStart, onBack, true);
        if (before != null) {
            screen.showDuel(true);
        }
        return screen;
    }

    private SetupScreen(GameConfig previous, Alligator before, BiConsumer<GameConfig, Alligator> onStart, Runnable onBack,
                        boolean hunt) {
        this.onStart = onStart;
        this.hunt = hunt;
        if (previous != null) {
            difficulty = previous.difficulty();
        }
        int initialCount = previous == null ? 4 : previous.seats().size();
        count = new Segmented<>(hunt ? List.of(1, 2, 3, 4) : List.of(2, 3, 4),
                n -> hunt || shortCount ? String.valueOf(n) : n + " players", initialCount);
        count.getAccessibleContext().setAccessibleName(Words.say("Number of players"));
        count.onChange(n -> changeCount());
        // the switches stay as they were in the last game; The Hunt has none
        GameConfig last = hunt ? null : previous;
        powers = new SetupSwitch("Powers", "On: every player gets one power, once in the game. Off: the normal game",
                last != null && last.powers(), () -> seats().forEach(SetupSeat::repaint));
        blitz = new SetupSwitch("Blitz", "On: a short game, two pieces each and 10 seconds for a turn. Off: the normal game",
                last != null && last.blitz(), () -> { });
        teams = new SetupSwitch("Teams", "On: two against two, Red with Yellow and Green with Blue. Off: the normal game",
                last != null && last.teams(), this::teamsChanged);

        makeSeats(previous, initialCount);

        seatRow = rowOfSeats();
        tileRow = rowOfTiles();

        start = new GameButton(hunt ? "Start the hunt" : "Start game", Icon.PLAY, GameButton.Variant.PRIMARY).size(60, 18f);
        start.setPreferredSize(new Dimension(250, 60));
        start.onClick(this::tryStart);
        boardPick = new SetupBoardPick(() -> tiles.forEach(SetupLevelTile::repaint));
        startReveal = new Reveal(start, 0, 0);

        duel = new SetupDuel(this, before);
        headerReveal = new Reveal(header(onBack), 0, -8);

        JPanel root = root(headerReveal, footer());
        add(root, BorderLayout.CENTER);

        updateSeats();
    }

    private void makeSeats(GameConfig previous, int taken) {
        for (int i = 0; i < GameConfig.MAX_PLAYERS; i++) {
            String name = Words.name("Player " + (i + 1));
            PlayerColor color = PlayerColor.values()[i];
            boolean computer = false;
            BotStyle style = BotStyle.NORMAL;
            if (previous != null && i < previous.seats().size()) {
                name = previous.seats().get(i).name();
                color = previous.seats().get(i).color();
                computer = previous.seats().get(i).computer();
                style = previous.seats().get(i).style();
            }
            seats.add(new SetupSeat(this, i, name, color, computer, style));
        }
        freeColors();
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).place(i < taken);
        }
    }

    private JPanel rowOfSeats() {
        JPanel row = new JPanel(new GridLayout(1, GameConfig.MAX_PLAYERS, 16, 0));
        row.setOpaque(false);
        for (SetupSeat seat : seats) {
            row.add(seat);
        }
        return row;
    }

    /** The boards to choose from, or one picture for The Hunt. */
    private JPanel rowOfTiles() {
        JPanel row = new JPanel(new GridLayout(1, hunt ? 1 : Difficulty.values().length, 16, 0));
        row.setOpaque(false);
        if (hunt) {
            row.add(new HuntBanner());
        }
        for (Difficulty d : hunt ? new Difficulty[0] : Difficulty.values()) {
            SetupLevelTile tile = new SetupLevelTile(this, tiles, d);
            tiles.add(tile);
            row.add(tile);
        }
        return row;
    }

    /** The line about the game, the table to pick and Start. */
    private JPanel footer() {
        JPanel footer = new JPanel(new BorderLayout(18, 0));
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        JPanel choices = new JPanel(new BorderLayout(18, 0));
        choices.setOpaque(false);
        choices.add(boardPick, BorderLayout.CENTER);
        choices.add(startReveal, BorderLayout.EAST);
        footer.add(choices, BorderLayout.EAST);
        return footer;
    }

    /** The rows share the height of the window: the seats get what the others leave. */
    private JPanel root(JComponent header, JPanel footer) {
        JPanel root = new JPanel(null) {
            @Override
            public void doLayout() {
                int w = getWidth();
                int h = getHeight();
                boolean low = h < 760;
                int side = Math.max(36, Math.min(64, w / 26));
                int wide = Math.min(w - side * 2, 1480);
                int x = (w - wide) / 2;
                int top = MainFrame.titleBarInset() + (low ? 10 : 20);
                int bottom = low ? 18 : 28;
                int gap = low ? 12 : 18;
                int headerH = 60;
                int footerH = 60;
                int free = h - top - bottom - headerH - footerH - gap * 3;
                int tilesH = Math.max(132, Math.min(190, (int) Math.round(free * 0.3)));
                int seatsH = Math.max(120, Math.min(560, free - tilesH));
                // a very tall window: what is left goes above and below
                top += Math.max(0, free - tilesH - seatsH) / 2;
                fitTools(wide);
                header.setBounds(x, top, wide, headerH);
                seatRow.setBounds(x, top + headerH + gap, wide, seatsH);
                tileRow.setBounds(x, top + headerH + gap + seatsH + gap, wide, tilesH);
                duel.setBounds(x, top + headerH + gap, wide, seatsH + gap + tilesH);
                footer.setBounds(x, top + headerH + gap + seatsH + gap + tilesH + gap, wide, footerH);
            }
        };
        root.setOpaque(false);
        root.add(header);
        root.add(seatRow);
        root.add(duel);
        root.add(tileRow);
        root.add(footer);
        Turned.round(root);
        return root;
    }

    /** Seconds since the screen was made. The stands and the dice move with it. */
    double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    /** True while the screen is shown and things on it may move. */
    boolean live() {
        return life.isRunning();
    }

    /** All four seats, taken or free. */
    List<SetupSeat> seats() {
        return seats;
    }

    boolean isHunt() {
        return hunt;
    }

    SetupSwitch blitz() {
        return blitz;
    }

    SetupSwitch teams() {
        return teams;
    }

    /** Teams need four players, so the free seats are taken. */
    private void teamsChanged() {
        if (teams.isOn() && count.value() < Teams.PLAYERS) {
            setPlayerCount(Teams.PLAYERS);
        }
        seats.forEach(SetupSeat::repaint);
    }

    /** The seat of the partner, or null when everybody plays alone. */
    SetupSeat partnerOf(SetupSeat seat) {
        return !teams.isOn() ? null : seats.stream().filter(s -> s.taken && s.color == Teams.opposite(seat.color))
                .findFirst().orElse(null);
    }

    boolean withPowers() {
        return powers.isOn();
    }

    /** How many players there are now. */
    int playerCount() {
        return count.value();
    }

    /** Changes the number of players, like the buttons at the top do. */
    void setPlayerCount(int n) {
        count.setValue(n);
    }

    /** The board level chosen now. */
    Difficulty difficulty() {
        return difficulty;
    }

    /** A board tile was chosen: its level is the one played, and an old problem goes away. */
    void chooseDifficulty(Difficulty level) {
        difficulty = level;
        status.clear();
    }

    /** What is played, for the line left of Start. */
    String modeName() {
        return hunt ? duel.isVisible() ? duel.line() : "The Hunt" : difficulty.displayName() + " board";
    }

    /** The line left of Start shows who plays, so it is drawn again after a change. */
    void refreshStatus() {
        status.repaint();
        if (duel.isVisible()) {
            repaint();
        }
    }

    /** The team in front of the alligator, or the seats again. The picture stands still, so the clocks can rest. */
    private void showDuel(boolean on) {
        seatRow.setVisible(!on);
        tileRow.setVisible(!on);
        alligator.setVariant(on ? GameButton.Variant.DANGER : GameButton.Variant.SECONDARY);
        if (on) {
            life.stop();
            room.stop();
            duel.open();
        } else {
            duel.close();
            startMoving();
        }
        clearErrors();
        repaint();
    }

    private void startMoving() {
        room.start();
        if (!Quality.roomsStill()) {
            lastShine = time() - 2.2;
            life.start();
        }
    }

    private void tick() {
        repaint();
        // the Start button catches the light every few seconds
        if (time() - lastShine > 4.2) {
            lastShine = time();
            startReveal.shine();
        }
    }

    @Override
    public void ahead(Graphics2D g) {
        room.paint(g, getWidth(), getHeight(), 0);
        seats.forEach(seat -> seat.paintComponent(g));
        tiles.forEach(tile -> tile.paintComponent(g));
        boardPick.ahead(g);
    }

    @Override
    public void onShow() {
        if (hunt) {
            Sfx.get().loadClips(List.of(GROWL));
        }
        if (!duel.isVisible()) {
            startMoving();
        }
        // the title first, then the seats one after the other, then the boards and Start
        headerReveal.play(0);
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).enter(120 + i * 85);
        }
        for (int i = 0; i < tiles.size(); i++) {
            tiles.get(i).enter(400 + i * 70);
        }
        startReveal.play(620);
        // Start has the focus, so Enter starts a game with the players as they are
        SwingUtilities.invokeLater(start::requestFocusInWindow);
    }

    @Override
    public void onHide() {
        life.stop();
        room.stop();
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (duel.isVisible()) {
            duel.paintRoom((Graphics2D) g, getWidth(), getHeight());
        } else {
            room.paint((Graphics2D) g, getWidth(), getHeight(), life.isRunning() ? time() : -1);
        }
    }

    private JPanel header(Runnable onBack) {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        GameButton back = new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack);
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 10));
        backWrap.setOpaque(false);
        backWrap.add(back);
        header.add(backWrap, BorderLayout.WEST);

        header.add(titleBox(backWrap.getPreferredSize().width), BorderLayout.CENTER);

        // "All computers": one click to watch a whole game played by the computer (US-19)
        computersWidth = allComputers.getPreferredSize().width;
        allComputers.setToolTipText(Words.say(hunt ? "Every player is the computer: watch a whole hunt"
                : "Every player is the computer: watch a whole game"));
        allComputers.onClick(() -> {
            // the free seats too, so a player added later is a computer as well
            for (SetupSeat seat : seats) {
                if (!seat.who.value()) {
                    seat.who.setValue(true);
                }
            }
        });
        count.setPreferredSize(new Dimension(hunt ? 190 : COUNT_WIDTH, 42));
        tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 9));
        tools.setOpaque(false);
        if (!hunt) {
            tools.add(teams);
            tools.add(blitz);
            tools.add(powers);
        }
        tools.add(count);
        tools.add(allComputers);
        if (hunt) {
            addAlligator();
        }
        header.add(tools, BorderLayout.EAST);
        return header;
    }

    private JPanel titleBox(int backWidth) {
        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.add(Box.createVerticalGlue());
        JComponent title = Text.label(hunt ? "The Hunt" : "New game", Theme.display(900, 31f), Theme.CHALK);
        titleWidth = backWidth + title.getPreferredSize().width + 32;
        titleBox.add(title);
        if (Settings.language() != Settings.Language.ARABIC) { // its tall letters leave no room for a second line
            titleBox.add(Text.label(hunt ? "One team, one to four players, against the alligator."
                    : "Take your seats, then pick a level and a table.", Theme.ui(500, 15f), Theme.CHALK_DIM));
        }
        titleBox.add(Box.createVerticalGlue());
        return titleBox;
    }

    /** The button of The Hunt that makes one of the players the alligator. */
    private void addAlligator() {
        alligator.setToolTipText(Words.say("One of you is the alligator, against the whole team"));
        alligator.onClick(() -> {
            if (!duel.isVisible()) {
                Sfx.get().playClip(GROWL, 1f);
            }
            showDuel(!duel.isVisible());
        });
        tools.add(alligator);
    }

    /** The tools never run into the title: first the numbers of players lose their word, then "All computers". */
    private void fitTools(int wide) {
        if (hunt) {
            return;
        }
        int all = tools.getPreferredSize().width - count.getPreferredSize().width - allComputers.getPreferredSize().width
                + COUNT_WIDTH + computersWidth;
        int free = wide - titleWidth;
        boolean numbers = all > free;
        boolean icon = numbers && all - COUNT_WIDTH + SHORT_COUNT_WIDTH > free;
        // only a change makes a new layout
        if (shortCount != numbers) {
            shortCount = numbers;
            count.setPreferredSize(new Dimension(numbers ? SHORT_COUNT_WIDTH : COUNT_WIDTH, 42));
            count.icons(null); // draws its labels again
        }
        if (shortComputers != icon) {
            shortComputers = icon;
            allComputers.setText(icon ? "" : "All computers");
            allComputers.getAccessibleContext().setAccessibleName(Words.say("All computers"));
        }
    }

    /** Sends the values to the model. If something is wrong, shows the message and marks the seat. */
    void tryStart() {
        clearErrors();
        GameConfig.Builder builder = GameConfig.builder().difficulty(difficulty).powers(powers.isOn())
                .blitz(blitz.isOn()).teams(teams.isOn());
        if (hunt) {
            builder.team();
        }
        for (int i = 0; i < count.value(); i++) {
            SetupSeat seat = seats.get(i);
            builder.seat(seat.name.getText(), seat.color, seat.who.value(), hunt ? BotStyle.NORMAL : seat.style.value());
        }
        try {
            GameConfig config = builder.build();
            if (duel.isVisible()) {
                Alligator.check(duel.name.getText(), config.seats());
            }
            onStart.accept(config, duel.isVisible() ? duel.alligator() : null);
        } catch (SetupException e) {
            status.fail(e.getMessage());
            Sfx.get().play(Sfx.Sound.BLOCKED);
            if (e.seat() >= 0) {
                SetupSeat seat = seats.get(e.seat());
                seat.flag(true);
                if (e.field() == SetupException.Field.NAME) {
                    Field.flagError(seat.name, true);
                    seat.name.requestFocusInWindow();
                    seat.name.selectAll();
                } else if (e.field() == SetupException.Field.COLOR) {
                    seat.swatches.flagError(true);
                }
            } else if (e.field() == SetupException.Field.NAME) {
                Field.flagError(duel.name, true);
                duel.name.requestFocusInWindow();
                duel.name.selectAll();
            }
        }
    }

    /** A name didn't take what was typed: the line at the bottom says why, and the field turns red until it is typed in again. */
    void refuse(SetupSeat seat, JTextField name, boolean full) {
        Field.flagError(name, true);
        if (seat != null) {
            seat.flag(true);
        }
        status.fail(full ? PlayerName.TOO_LONG : PlayerName.LETTERS_ONLY);
    }

    /** The name with the problem is being typed again. */
    void forgetProblem() {
        status.clear();
    }

    private void clearErrors() {
        status.clear();
        Field.flagError(duel.name, false);
        for (SetupSeat seat : seats) {
            Field.flagError(seat.name, false);
            seat.swatches.flagError(false);
            seat.flag(false);
        }
    }

    /** The seats up to the chosen number are taken, the others are free. */
    private void changeCount() {
        if (count.value() < Teams.PLAYERS) {
            teams.off();
        }
        freeColors();
        updateSeats();
        clearErrors();
    }

    /**
     * A free seat could keep a color that a taken seat took meanwhile,
     * so every taken seat gets a color that no seat before it has.
     */
    private void freeColors() {
        Set<PlayerColor> used = EnumSet.noneOf(PlayerColor.class);
        for (int i = 0; i < count.value(); i++) {
            SetupSeat seat = seats.get(i);
            if (!used.add(seat.color)) {
                for (PlayerColor c : PlayerColor.values()) {
                    if (!used.contains(c)) {
                        seat.color = c;
                        used.add(c);
                        break;
                    }
                }
            }
        }
    }

    /** Players sit down on the new seats and get up from the ones that are no longer used. */
    private void updateSeats() {
        int now = count.value();
        int sitting = 0;
        for (int i = 0; i < seats.size(); i++) {
            SetupSeat seat = seats.get(i);
            if (i < now && !seat.taken) {
                seat.sit(sitting++ * 80);
            } else if (i >= now && seat.taken) {
                seat.leave();
            }
            // only the last player can be sent away, and two always stay (one in a hunt)
            seat.remove.setVisible(seat.taken && i == now - 1 && now > (hunt ? 1 : GameConfig.MIN_PLAYERS));
        }
        status.repaint();
        duel.repaint();
        repaint();
    }

    /** True if another taken seat already has this color. */
    boolean takenByOther(SetupSeat seat, PlayerColor color) {
        for (int i = 0; i < count.value(); i++) {
            SetupSeat other = seats.get(i);
            if (other != seat && other.color == color) {
                return true;
            }
        }
        return false;
    }

    /** Makes what is drawn next more see-through, on top of a fade that is already going on. */
    static void fade(Graphics2D g, double alpha) {
        float now = g.getComposite() instanceof AlphaComposite ac ? ac.getAlpha() : 1f;
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(now * alpha)));
    }

    /** Wider letter spacing, for the small labels in capitals. */
    static Font spaced(Font font, double tracking) {
        return Theme.spaced(font, (float) tracking);
    }
}
