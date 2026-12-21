package View.screens;

import View.ui.Quality;
import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import Model.SetupException;
import View.MainFrame;
import View.Screen;
import View.game.Piece3D;
import View.ui.Anim;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Reveal;
import View.ui.Segmented;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.font.TextAttribute;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    /** The biggest pawn foot (half its width) a seat draws. The pawn pictures are made for this size. */
    static final double PAWN_FOOT = 54;

    private final Segmented<Integer> count;
    private final List<SetupLevelTile> tiles = new ArrayList<>();
    private final List<SetupSeat> seats = new ArrayList<>();
    private final SetupStatus status = new SetupStatus(this);
    private final Consumer<GameConfig> onStart;
    private Difficulty difficulty = Difficulty.EASY;
    private final GameButton start;
    private final Reveal startReveal;
    private final Reveal headerReveal;
    private final SetupRoom room = new SetupRoom(this::repaint);
    /** The pawn pictures, one for each color. They are made in the background and are null until then. */
    private final Piece3D.Sprite[] pawns = new Piece3D.Sprite[PlayerColor.values().length];
    /** Keeps the room, the stands and the dice alive and shines the Start button. Runs only while the screen is shown. */
    private final Timer life = new Timer(1000 / 30, e -> tick());
    private final long born = System.nanoTime();
    private double lastShine;

    /**
     * @param previous last game's setup to fill in again, or null
     * @param onStart  called with a valid config when the player presses Start
     * @param onBack   called when the player goes back to Home
     */
    public SetupScreen(GameConfig previous, Consumer<GameConfig> onStart, Runnable onBack) {
        this.onStart = onStart;
        if (previous != null) {
            difficulty = previous.difficulty();
        }
        int initialCount = previous == null ? 4 : previous.seats().size();
        count = new Segmented<>(List.of(2, 3, 4), n -> n + " players", initialCount);
        count.getAccessibleContext().setAccessibleName("Number of players");
        count.onChange(n -> changeCount());

        for (int i = 0; i < GameConfig.MAX_PLAYERS; i++) {
            String name = "Player " + (i + 1);
            PlayerColor color = PlayerColor.values()[i];
            boolean computer = false;
            if (previous != null && i < previous.seats().size()) {
                name = previous.seats().get(i).name();
                color = previous.seats().get(i).color();
                computer = previous.seats().get(i).computer();
            }
            seats.add(new SetupSeat(this, i, name, color, computer));
        }
        freeColors();
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).place(i < initialCount);
        }

        JPanel seatRow = new JPanel(new GridLayout(1, GameConfig.MAX_PLAYERS, 16, 0));
        seatRow.setOpaque(false);
        for (SetupSeat seat : seats) {
            seatRow.add(seat);
        }

        JPanel tileRow = new JPanel(new GridLayout(1, Difficulty.values().length, 16, 0));
        tileRow.setOpaque(false);
        for (Difficulty d : Difficulty.values()) {
            SetupLevelTile tile = new SetupLevelTile(this, tiles, d);
            tiles.add(tile);
            tileRow.add(tile);
        }

        JPanel footer = new JPanel(new BorderLayout(18, 0));
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        start = new GameButton("Start game", Icon.PLAY, GameButton.Variant.PRIMARY).size(60, 18f);
        start.setPreferredSize(new Dimension(250, 60));
        start.onClick(this::tryStart);
        startReveal = new Reveal(start, 0, 0);
        footer.add(startReveal, BorderLayout.EAST);

        headerReveal = new Reveal(header(onBack), 0, -8);
        JComponent header = headerReveal;

        // the rows share the height of the window: the seats get what the others leave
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
                header.setBounds(x, top, wide, headerH);
                seatRow.setBounds(x, top + headerH + gap, wide, seatsH);
                tileRow.setBounds(x, top + headerH + gap + seatsH + gap, wide, tilesH);
                footer.setBounds(x, top + headerH + gap + seatsH + gap + tilesH + gap, wide, footerH);
            }
        };
        root.setOpaque(false);
        root.add(header);
        root.add(seatRow);
        root.add(tileRow);
        root.add(footer);
        add(root, BorderLayout.CENTER);

        updateSeats();
        makePawns();
    }

    /** Seconds since the screen was made. The stands and the dice move with it. */
    double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    /** True while the screen is shown and things on it may move. */
    boolean live() {
        return life.isRunning();
    }

    /** The pawn picture for this color, or null while it is still being made. */
    Piece3D.Sprite pawn(PlayerColor color) {
        return pawns[color.ordinal()];
    }

    /** All four seats, taken or free. */
    List<SetupSeat> seats() {
        return seats;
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

    /** The line left of Start shows who plays, so it is drawn again after a change. */
    void refreshStatus() {
        status.repaint();
    }

    /** The big pawns take a moment to make, so they are made in the background, the colors on screen first. */
    private void makePawns() {
        double pixels = GraphicsEnvironment.isHeadless() ? 1 : GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration().getDefaultTransform().getScaleX();
        int unit = (int) Math.round(PAWN_FOOT * Math.max(1, pixels));
        List<PlayerColor> order = new ArrayList<>();
        for (SetupSeat seat : seats) {
            if (!order.contains(seat.color)) {
                order.add(seat.color);
            }
        }
        for (PlayerColor c : PlayerColor.values()) {
            if (!order.contains(c)) {
                order.add(c);
            }
        }
        Thread maker = new Thread(() -> {
            for (PlayerColor c : order) {
                Piece3D.Sprite sprite = Piece3D.pawn(Theme.player(c), unit);
                SwingUtilities.invokeLater(() -> {
                    pawns[c.ordinal()] = sprite;
                    repaint();
                });
            }
        }, "setup-pawns");
        maker.setDaemon(true);
        maker.start();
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
    public void onShow() {
        room.start();
        // the title first, then the seats one after the other, then the boards and Start
        headerReveal.play(0);
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).enter(120 + i * 85);
        }
        for (int i = 0; i < tiles.size(); i++) {
            tiles.get(i).enter(400 + i * 70);
        }
        startReveal.play(620);
        if (!Quality.still()) {
            lastShine = time() - 2.2;
            life.start();
        }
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
        room.paint((Graphics2D) g, getWidth(), getHeight(), life.isRunning() ? time() : -1);
    }

    private JPanel header(Runnable onBack) {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        GameButton back = new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack);
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 10));
        backWrap.setOpaque(false);
        backWrap.add(back);
        header.add(backWrap, BorderLayout.WEST);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.add(Box.createVerticalGlue());
        titleBox.add(Text.label("New game", Theme.display(900, 31f), Theme.CHALK));
        titleBox.add(Text.label("Take your seats, then pick a board.", Theme.ui(500, 15f), Theme.CHALK_DIM));
        titleBox.add(Box.createVerticalGlue());
        header.add(titleBox, BorderLayout.CENTER);

        // "All computers": one click to watch a whole game played by the computer (US-19)
        GameButton allComputers = new GameButton("All computers", Icon.BOT, GameButton.Variant.SECONDARY).size(42, 14f);
        allComputers.setToolTipText("Every player is the computer: watch a whole game");
        allComputers.onClick(() -> {
            // the free seats too, so a player added later is a computer as well
            for (SetupSeat seat : seats) {
                if (!seat.who.value()) {
                    seat.who.setValue(true);
                }
            }
        });
        count.setPreferredSize(new Dimension(318, 42));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 9));
        tools.setOpaque(false);
        tools.add(count);
        tools.add(allComputers);
        header.add(tools, BorderLayout.EAST);
        return header;
    }

    /** Sends the values to the model. If something is wrong, shows the message and marks the seat. */
    void tryStart() {
        clearErrors();
        GameConfig.Builder builder = GameConfig.builder().difficulty(difficulty);
        for (int i = 0; i < count.value(); i++) {
            SetupSeat seat = seats.get(i);
            builder.seat(seat.name.getText(), seat.color, seat.who.value());
        }
        try {
            onStart.accept(builder.build());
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
            }
        }
    }

    private void clearErrors() {
        status.clear();
        for (SetupSeat seat : seats) {
            Field.flagError(seat.name, false);
            seat.swatches.flagError(false);
            seat.flag(false);
        }
    }

    /** The seats up to the chosen number are taken, the others are free. */
    private void changeCount() {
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
            // only the last player can be sent away, and two always stay
            seat.remove.setVisible(seat.taken && i == now - 1 && now > GameConfig.MIN_PLAYERS);
        }
        status.repaint();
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
        return font.deriveFont(Map.of(TextAttribute.TRACKING, (float) tracking));
    }
}
