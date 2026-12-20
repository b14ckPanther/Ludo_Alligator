package View.screens;

import View.ui.Quality;
import Model.Difficulty;
import Model.GameConfig;
import Model.PlayerColor;
import Model.SetupException;
import View.MainFrame;
import View.Screen;
import View.game.Piece3D;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Reveal;
import View.ui.Segmented;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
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
 */
public final class SetupScreen extends Screen {
    /** The biggest pawn foot (half its width) a seat draws. The pawn pictures are made for this size. */
    private static final double PAWN_FOOT = 54;

    private final Segmented<Integer> count;
    private final List<LevelTile> tiles = new ArrayList<>();
    private final List<Seat> seats = new ArrayList<>();
    private final Status status = new Status();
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
            seats.add(new Seat(i, name, color, computer));
        }
        freeColors();
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).place(i < initialCount);
        }

        JPanel seatRow = new JPanel(new GridLayout(1, GameConfig.MAX_PLAYERS, 16, 0));
        seatRow.setOpaque(false);
        for (Seat seat : seats) {
            seatRow.add(seat);
        }

        JPanel tileRow = new JPanel(new GridLayout(1, Difficulty.values().length, 16, 0));
        tileRow.setOpaque(false);
        for (Difficulty d : Difficulty.values()) {
            LevelTile tile = new LevelTile(d);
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

    private double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    /** The big pawns take a moment to make, so they are made in the background, the colors on screen first. */
    private void makePawns() {
        double pixels = GraphicsEnvironment.isHeadless() ? 1 : GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration().getDefaultTransform().getScaleX();
        int unit = (int) Math.round(PAWN_FOOT * Math.max(1, pixels));
        List<PlayerColor> order = new ArrayList<>();
        for (Seat seat : seats) {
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
            for (Seat seat : seats) {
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
    private void tryStart() {
        clearErrors();
        GameConfig.Builder builder = GameConfig.builder().difficulty(difficulty);
        for (int i = 0; i < count.value(); i++) {
            Seat seat = seats.get(i);
            builder.seat(seat.name.getText(), seat.color, seat.who.value());
        }
        try {
            onStart.accept(builder.build());
        } catch (SetupException e) {
            status.fail(e.getMessage());
            Sfx.get().play(Sfx.Sound.BLOCKED);
            if (e.seat() >= 0) {
                Seat seat = seats.get(e.seat());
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
        for (Seat seat : seats) {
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
            Seat seat = seats.get(i);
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
            Seat seat = seats.get(i);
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
    private boolean takenByOther(Seat seat, PlayerColor color) {
        for (int i = 0; i < count.value(); i++) {
            Seat other = seats.get(i);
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
    private static Font spaced(Font font, double tracking) {
        return font.deriveFont(Map.of(TextAttribute.TRACKING, (float) tracking));
    }

    // ------------------------------------------------------------------ status line

    /** The line left of Start: who plays on which board, or what is wrong with the setup. */
    private final class Status extends A11yComponent {
        private String problem;
        private double shake = 1;

        Status() {
            super(AccessibleRole.LABEL);
            setPreferredSize(new Dimension(300, 60));
        }

        void fail(String message) {
            problem = message;
            getAccessibleContext().setAccessibleName(message);
            Anim.run(420, Anim.Ease.LINEAR, t -> {
                shake = t;
                repaint();
            });
        }

        void clear() {
            problem = null;
            repaint();
        }

        private String summary() {
            int players = count.value();
            int computers = 0;
            for (int i = 0; i < players; i++) {
                if (seats.get(i).who.value()) {
                    computers++;
                }
            }
            int people = players - computers;
            String who = computers == 0 ? players + " players"
                    : people == 0 ? players + " computers, you watch"
                    : people + (people == 1 ? " person" : " people") + " and " + computers
                        + (computers == 1 ? " computer" : " computers");
            return who + "   \u00B7   " + difficulty.displayName() + " board";
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int h = getHeight();
            if (problem == null) {
                String text = summary();
                getAccessibleContext().setAccessibleName(text);
                g.setFont(Theme.ui(600, 15f));
                FontMetrics fm = g.getFontMetrics();
                Icons.draw(g, Icon.FLAG, 2, (h - 18) / 2.0, 18, Theme.CHALK_DIM);
                g.setColor(Theme.CHALK_DIM);
                g.drawString(text, 30, (h - fm.getHeight()) / 2f + fm.getAscent());
            } else {
                // the problem, on a red plate that shakes once
                g.setFont(Theme.ui(700, 15f));
                FontMetrics fm = g.getFontMetrics();
                double dx = shake < 1 ? Math.sin(shake * Math.PI * 6) * (1 - shake) * 8 : 0;
                double w = Math.min(getWidth() - 10, fm.stringWidth(problem) + 60);
                RoundRectangle2D plate = new RoundRectangle2D.Double(1 + dx, (h - 42) / 2.0, w, 42, 42, 42);
                g.setColor(new Color(60, 12, 16, 215));
                g.fill(plate);
                g.setColor(Theme.DANGER);
                g.setStroke(new BasicStroke(1.5f));
                g.draw(plate);
                g.fill(new Ellipse2D.Double(11 + dx, (h - 22) / 2.0, 22, 22));
                g.setColor(new Color(60, 12, 16));
                g.setFont(Theme.display(900, 13f));
                FontMetrics bang = g.getFontMetrics();
                g.drawString("!", (float) (22 + dx - bang.stringWidth("!") / 2.0), (h - bang.getHeight()) / 2f + bang.getAscent());
                g.setFont(Theme.ui(700, 15f));
                g.setColor(new Color(0xFFD9D9));
                g.drawString(problem, (float) (42 + dx), (h - fm.getHeight()) / 2f + fm.getAscent());
            }
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ difficulty tile

    /**
     * One difficulty to choose: its board lying on the table, its dice and what
     * is on the board. The chosen board turns slowly and its dice hop.
     */
    private final class LevelTile extends A11yComponent {
        private final Difficulty level;
        private final String[] facts;
        private final Icon[] factIcons;
        private float hover;
        private float on;
        private double bump = 1;
        /** How far the board is turned. It only moves on while this level is the chosen one. */
        private double turn = 0.5;
        private double lastTime = -1;
        /** 0 = hidden, 1 = in place. Used when the screen opens. */
        private double appear = 1;
        private final Skin skin = new Skin();

        LevelTile(Difficulty level) {
            super(AccessibleRole.RADIO_BUTTON);
            this.level = level;
            int rings = level.ringCount();
            String dice = switch (level) {
                case EASY -> "Step die";
                case MEDIUM -> "Step die + Boost die";
                case HARD -> "Step die + UltraBoost die";
            };
            String squares = MiniBoard.trackSquares(level) + " squares \u00B7 " + rings + (rings == 1 ? " ring" : " rings");
            String safe = level.safeSquares() + " safe squares";
            String extras = level.questionsPerLevel() == 0 ? "No questions, no surprises"
                    : level.questionsPerLevel() * 3 + " questions \u00B7 " + level.surpriseSquares() + " surprises";
            this.facts = new String[]{dice, squares, safe, extras};
            this.factIcons = new Icon[]{Icon.DICE, Icon.FLAG, Icon.STAR, level.questionsPerLevel() == 0 ? Icon.CLOSE : Icon.QUESTION};
            this.on = level == difficulty ? 1 : 0;
            setFocusable(level.isAvailable());
            setEnabled(level.isAvailable());
            setCursor(Cursor.getPredefinedCursor(level.isAvailable() ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            getAccessibleContext().setAccessibleName(level.displayName() + " difficulty"
                    + (level.isAvailable() ? "" : ", not available yet"));
            getAccessibleContext().setAccessibleDescription(String.join(", ", facts));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    if (isEnabled()) {
                        Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) t; repaint(); });
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (isEnabled()) {
                        Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) (1 - t); repaint(); });
                    }
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    choose();
                }
            });
            getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "choose");
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "choose");
            getInputMap().put(KeyStroke.getKeyStroke("LEFT"), "before");
            getInputMap().put(KeyStroke.getKeyStroke("RIGHT"), "after");
            getActionMap().put("choose", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    choose();
                }
            });
            getActionMap().put("before", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    step(-1);
                }
            });
            getActionMap().put("after", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    step(1);
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) { repaint(); }

                @Override
                public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        /** The tile fades in and grows the last bit into its place. */
        void enter(int delay) {
            if (Anim.reducedMotion()) {
                return;
            }
            appear = 0;
            repaint();
            Anim.delay(delay, () -> Anim.run(460, Anim.Ease.OUT_EXPO, t -> {
                appear = t;
                repaint();
            }));
        }

        /** The arrow keys go to the level before or after this one and choose it. */
        private void step(int by) {
            int next = tiles.indexOf(this) + by;
            if (next >= 0 && next < tiles.size() && tiles.get(next).isEnabled()) {
                tiles.get(next).requestFocusInWindow();
                tiles.get(next).choose();
            }
        }

        void choose() {
            if (!isEnabled() || difficulty == level) {
                return;
            }
            difficulty = level;
            status.clear();
            Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1f + level.ordinal() * 0.12f);
            for (LevelTile tile : tiles) {
                float from = tile.on;
                float target = tile.level == level ? 1 : 0;
                Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
                    tile.on = (float) Anim.lerp(from, target, t);
                    tile.repaint();
                });
            }
            // the chosen tile is pressed in a little and springs back
            Anim.run(420, Anim.Ease.OUT_BACK, t -> {
                bump = 0.955 + 0.045 * t;
                repaint();
            });
        }

        private Color accent() {
            return switch (level) {
                case EASY -> Theme.LEVEL_EASY;
                case MEDIUM -> Theme.LEVEL_MEDIUM;
                case HARD -> Theme.LEVEL_HARD;
            };
        }

        /** The dice of this level. On the chosen tile they hop and show a new number now and then. */
        private void paintDice(Graphics2D g, double x, double cy, double size) {
            boolean alive = level == difficulty && life.isRunning();
            double t = alive ? time() : 0;
            float alpha = 0.6f + 0.4f * on;
            double beat = t * 1.6 + level.ordinal();
            double hop = alive ? Math.abs(Math.sin(beat * Math.PI)) * size * 0.3 : 0;
            double tilt = alive ? Math.sin(beat * Math.PI * 2) * 0.16 : -0.1;
            int value = alive ? 1 + (int) ((Math.floor(beat) * 7 + level.ordinal()) % 6) : 5;
            paintDie(g, x, cy - hop, size, tilt, Theme.CHALK, Theme.INK, value, "", alpha);
            if (level != Difficulty.EASY) {
                // the second die: Boost on Medium, UltraBoost on Hard
                double beat2 = beat + 0.5;
                double hop2 = alive ? Math.abs(Math.sin(beat2 * Math.PI)) * size * 0.3 : 0;
                double tilt2 = alive ? Math.sin(beat2 * Math.PI * 2) * -0.16 : 0.12;
                int number = alive ? 1 + (int) ((Math.floor(beat2) * 5 + 2) % (level == Difficulty.HARD ? 6 : 3)) : 3;
                Color face = level == Difficulty.HARD ? new Color(0xE5484D) : new Color(0x8B5CF6);
                paintDie(g, x + size * 1.3, cy - hop2, size, tilt2, face, Color.WHITE, 0, String.valueOf(number), alpha);
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int ch = getHeight() - 5;
            // the board turns only while its level is chosen
            boolean live = level == difficulty && life.isRunning();
            double now = time();
            if (lastTime >= 0 && live) {
                turn += (now - lastTime) * 0.22;
            }
            lastTime = now;

            // the tile comes up a little under the mouse and when it is chosen
            g.translate(0, 4 - hover * 2 - on * 2);
            double k = bump * (0.93 + 0.07 * appear);
            if (k != 1) {
                g.translate(w / 2.0, ch / 2.0);
                g.scale(k, k);
                g.translate(-w / 2.0, -ch / 2.0);
            }
            if (appear < 1) {
                fade(g, appear);
            }
            boolean still = (on == 0 || on == 1) && (hover == 0 || hover == 1);
            if (still) {
                skin.paint(g, w, ch, on + "/" + hover + "/" + hasFocus() + "/" + live, gs -> paintTile(gs, w, ch, !live));
            } else {
                paintTile(g, w, ch, !live);
            }
            if (live) {
                paintBoard(g, w, ch, Math.sin(now * 1.7) * 2 * on);
            }
            g.dispose();
        }

        /** Width of the left part of the tile, where the board lies. */
        private double boardArea(int w, int ch) {
            return Math.min(ch * 1.22, w * 0.42);
        }

        /** The board on its patch of the table, with the dice next to it. */
        private void paintBoard(Graphics2D g, int w, int ch, double bob) {
            double area = boardArea(w, ch);
            double half = Math.min(area / 2.75, (ch - 34) / 1.7);
            double thick = Math.max(4, half * 0.1);
            MiniBoard.paint(g, level, area / 2 + 4, ch * 0.47 - on * 3 + bob, half, turn, 0.56, thick,
                    Theme.mix(accent(), Color.WHITE, 0.2f), 0.84f + 0.16f * Math.max(on, hover));
            // the dice lie in front of the board and end where the text begins
            double die = Math.max(17, half * 0.4);
            double first = area - die * 0.5 - (level == Difficulty.EASY ? die * 0.5 : die * 1.3);
            paintDice(g, first, ch - 14 - die / 2, die);
        }

        /** The tile itself: the plate, the name, the level bars and the facts. The board only if it stands still. */
        private void paintTile(Graphics2D g, int w, int ch, boolean withBoard) {
            Color accent = accent();
            RoundRectangle2D shape = new RoundRectangle2D.Double(1, 1, w - 2, ch - 2, 24, 24);
            g.setColor(new Color(7, 22, 27, 200));
            g.fill(shape);
            g.setColor(Theme.alpha(Color.WHITE, 0.02f + hover * 0.04f));
            g.fill(shape);
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(accent, 0.30f * on), w * 0.8f, ch, Theme.alpha(accent, 0.05f * on)));
            g.fill(shape);
            if (withBoard) {
                paintBoard(g, w, ch, 0);
            }

            double x = boardArea(w, ch) + 12;
            double room = w - x - 16;
            g.setFont(Theme.display(900, ch > 150 ? 21f : 18f));
            FontMetrics fm = g.getFontMetrics();
            double nameY = ch > 150 ? 40 : 31;
            g.setColor(Theme.CHALK);
            g.drawString(level.displayName(), (float) x, (float) nameY);
            int bars = level.ordinal() + 1;
            double bx = x + fm.stringWidth(level.displayName()) + 12;
            for (int i = 0; i < 3; i++) {
                g.setColor(i < bars ? accent : Theme.LINE_STRONG);
                g.fill(new RoundRectangle2D.Double(bx + i * 9, nameY - 15, 6, 16, 3, 3));
            }
            double line = Math.max(17, Math.min(23, (ch - nameY - 18) / facts.length));
            double fy = nameY + line + 2;
            for (int i = 0; i < facts.length; i++) {
                float size = 13f;
                g.setFont(Theme.ui(600, size));
                while (size > 10.5f && g.getFontMetrics().stringWidth(facts[i]) > room - 22) {
                    size -= 0.5f;
                    g.setFont(Theme.ui(600, size));
                }
                boolean none = factIcons[i] == Icon.CLOSE;
                Icons.draw(g, factIcons[i], x, fy - 11.5, 14, none ? Theme.CHALK_FAINT : Theme.mix(accent, Color.WHITE, 0.25f));
                g.setColor(none ? Theme.CHALK_FAINT : Theme.mix(Theme.CHALK_DIM, Theme.CHALK, 0.35f + 0.4f * on));
                g.drawString(facts[i], (float) (x + 22), (float) fy);
                fy += line;
            }

            g.setColor(on > 0.5 ? accent : hasFocus() ? Theme.alpha(Theme.CHALK, 0.8f) : Theme.alpha(Color.WHITE, 0.16f + hover * 0.14f));
            g.setStroke(new BasicStroke(on > 0.5 ? 2.2f : 1.3f));
            g.draw(shape);
            if (hasFocus() && on > 0.5) {
                g.setColor(Theme.alpha(Theme.CHALK, 0.85f));
                g.setStroke(new BasicStroke(1.4f));
                g.draw(new RoundRectangle2D.Double(5, 5, w - 10, ch - 10, 17, 17));
            }
            if (on > 0.02) {
                // the tick of the chosen level grows in
                double size = 26 * Math.min(1, on * 1.15);
                double cx = w - 27;
                double cy = 27;
                g.setColor(accent);
                g.fill(new Ellipse2D.Double(cx - size / 2, cy - size / 2, size, size));
                Icons.draw(g, Icon.CHECK, cx - size * 0.33, cy - size * 0.33, size * 0.66,
                        level == Difficulty.MEDIUM ? Theme.INK : Color.WHITE);
            } else if (!level.isAvailable()) {
                Icons.draw(g, Icon.LOCK, w - 38, 18, 18, Theme.CHALK_FAINT);
            }
        }
    }

    /** A small die for the difficulty tiles. turn tilts it, value is the number of dots (0 = show the text). */
    private static void paintDie(Graphics2D g0, double cx, double cy, double size, double turn, Color face, Color ink,
                                 int value, String text, float alpha) {
        Graphics2D g = (Graphics2D) g0.create();
        fade(g, alpha);
        g.translate(cx, cy);
        g.rotate(turn);
        double r = size / 2;
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new RoundRectangle2D.Double(-r + 1, -r + 4, size, size, size * 0.34, size * 0.34));
        g.setColor(Theme.mix(face, Color.BLACK, 0.35f));
        g.fill(new RoundRectangle2D.Double(-r, -r + 2.5, size, size, size * 0.34, size * 0.34));
        g.setPaint(new GradientPaint(0, (float) -r, Theme.mix(face, Color.WHITE, 0.35f), 0, (float) r, face));
        g.fill(new RoundRectangle2D.Double(-r, -r, size, size, size * 0.34, size * 0.34));
        g.setColor(ink);
        if (value == 0) {
            g.setFont(Theme.display(900, (float) (size * 0.5)));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, -fm.stringWidth(text) / 2f, fm.getAscent() / 2f - 2);
        } else {
            double d = size * 0.17;
            double o = size * 0.24;
            int[][] dots = switch (value) {
                case 1 -> new int[][]{{0, 0}};
                case 2 -> new int[][]{{-1, -1}, {1, 1}};
                case 3 -> new int[][]{{-1, -1}, {0, 0}, {1, 1}};
                case 4 -> new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
                case 5 -> new int[][]{{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}};
                default -> new int[][]{{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}};
            };
            for (int[] dot : dots) {
                g.fill(new Ellipse2D.Double(dot[0] * o - d / 2, dot[1] * o - d / 2, d, d));
            }
        }
        g.dispose();
    }

    // ------------------------------------------------------------------ seat

    /**
     * One of the four seats. A taken seat shows the player's pawn on a lit
     * stand, the name, the four colors and Person / Computer. A free seat is
     * one big button that adds a player.
     */
    private final class Seat extends JPanel {
        private static final int PAD = 14;
        final int index;
        final JTextField name;
        final Swatches swatches;
        final Segmented<Boolean> who;
        final GameButton remove;
        final Join join;
        PlayerColor color;
        /** True while a player sits here. */
        boolean taken;
        /** 0 = hidden, 1 = in place. Used when a player sits down or gets up. */
        double appear = 1;
        /** 0 = the pawn is still in the air, 1 = it stands on the stand. */
        double drop = 1;
        /** Goes from 0 to 1 after a color or Person/Computer change: the pawn hops and the dot pops. */
        double pop = 1;
        /** Goes from 0 to 1 while the seat shakes its head at a mistake. */
        double shake = 1;
        boolean flagged;
        /** Counts sit/leave calls, so an older animation can't overwrite a newer one. */
        private int motion;
        /** Where the stage with the pawn ends and the fields begin. */
        private int stageBottom;
        private final Skin skin = new Skin();

        Seat(int index, String initialName, PlayerColor color, boolean computer) {
            super(null);
            this.index = index;
            this.color = color;
            setOpaque(false);
            swatches = new Swatches();
            join = new Join();

            name = Field.text("Player name");
            name.setText(initialName);
            name.setFont(Theme.ui(700, 16f));
            name.setHorizontalAlignment(JTextField.CENTER);
            name.getAccessibleContext().setAccessibleName("Name of player " + (index + 1));
            name.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) { typed(); }

                @Override
                public void removeUpdate(DocumentEvent e) { typed(); }

                @Override
                public void changedUpdate(DocumentEvent e) { }
            });
            // Enter in a name starts the game, like on the Start button
            name.addActionListener(e -> tryStart());

            // US-19: each seat is played by a person or by the computer
            who = new Segmented<>(List.of(false, true), c -> c ? "Computer" : "Person", computer)
                    .icons(c -> c ? Icon.BOT : Icon.USER);
            who.getAccessibleContext().setAccessibleName("Player " + (index + 1) + " is played by");
            who.onChange(c -> {
                hop();
                status.repaint();
            });

            remove = new GameButton("", Icon.CLOSE, GameButton.Variant.GHOST).size(30, 12f);
            remove.getAccessibleContext().setAccessibleName("Remove player " + (index + 1));
            remove.setToolTipText("Remove this player");
            remove.onClick(() -> count.setValue(index));

            add(name);
            add(swatches);
            add(who);
            add(remove);
            add(join);
        }

        private void typed() {
            Field.flagError(name, false);
            flag(false);
        }

        @Override
        public void doLayout() {
            int w = getWidth();
            int h = getHeight();
            join.setBounds(0, 0, w, h);
            int y = h - PAD - 40;
            who.setBounds(PAD, y, w - PAD * 2, 40);
            y -= 10 + 28;
            swatches.setBounds(PAD, y, w - PAD * 2, 28);
            y -= 8 + 42;
            name.setBounds(PAD, y, w - PAD * 2, 42);
            stageBottom = y - 4;
            remove.setBounds(w - 10 - 30, 10, 30, 30);
        }

        /** Puts the seat in its first state, without any motion. */
        void place(boolean nowTaken) {
            taken = nowTaken;
            name.setVisible(nowTaken);
            swatches.setVisible(nowTaken);
            who.setVisible(nowTaken);
            join.setVisible(!nowTaken);
        }

        /** A player sits down: the card comes up and the pawn lands on its stand. */
        void sit(int delay) {
            place(true);
            enter(delay);
        }

        /** The card rises into place and the pawn drops onto the stand. Used when the screen opens too. */
        void enter(int delay) {
            if (Anim.reducedMotion()) {
                return;
            }
            int mine = ++motion;
            appear = 0;
            drop = taken ? 0 : 1;
            repaint();
            Anim.delay(delay, () -> {
                Anim.run(460, Anim.Ease.OUT_EXPO, t -> {
                    if (mine == motion) {
                        appear = t;
                        repaint();
                    }
                });
                if (taken) {
                    Anim.delay(120, () -> Anim.run(520, Anim.Ease.OUT_BACK, t -> {
                        if (mine == motion) {
                            drop = t;
                            repaint();
                        }
                    }));
                }
            });
        }

        /** The player gets up: the card fades and the free seat comes back. */
        void leave() {
            if (Anim.reducedMotion()) {
                place(false);
                return;
            }
            int mine = ++motion;
            taken = false;
            Anim.run(170, Anim.Ease.OUT_CUBIC, t -> {
                if (mine == motion) {
                    appear = 1 - t;
                    repaint();
                }
            }, () -> {
                if (mine == motion) {
                    place(false);
                    Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
                        if (mine == motion) {
                            appear = t;
                            repaint();
                        }
                    });
                }
            });
        }

        void pick(PlayerColor c) {
            // P-SET-3: a color that another player has is not offered
            if (takenByOther(this, c)) {
                Sfx.get().play(Sfx.Sound.BLOCKED, 0.5f, 1f);
                return;
            }
            boolean changed = color != c;
            color = c;
            swatches.flagError(false);
            flag(false);
            for (Seat seat : seats) {
                seat.repaint();
            }
            if (changed) {
                Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1.1f + c.ordinal() * 0.08f);
                hop();
            }
        }

        private void hop() {
            Anim.run(520, Anim.Ease.LINEAR, t -> {
                pop = t;
                repaint();
            });
        }

        /** Marks the seat that has the problem; it shakes once. */
        void flag(boolean problem) {
            if (flagged == problem) {
                return;
            }
            flagged = problem;
            if (problem) {
                Anim.run(420, Anim.Ease.LINEAR, t -> {
                    shake = t;
                    repaint();
                });
            }
            repaint();
        }

        /** The whole seat, with its fields, fades and moves while a player sits down or gets up. */
        @Override
        public void paint(Graphics g0) {
            double dx = shake < 1 ? Math.sin(shake * Math.PI * 6) * (1 - shake) * 7 : 0;
            if (appear >= 1 && dx == 0) {
                super.paint(g0);
                return;
            }
            // the card grows the last bit into its place, so it never leaves the seat
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(appear)));
            double k = 0.93 + 0.07 * appear;
            g.translate(getWidth() / 2.0 + dx, getHeight() / 2.0);
            g.scale(k, k);
            g.translate(-getWidth() / 2.0, -getHeight() / 2.0);
            super.paint(g);
            g.dispose();
        }

        /** Where the stand is on the card and how big the pawn is. */
        private record Stand(double cx, double gy, double foot, double rx, double ry, double thick) { }

        private Stand stand() {
            int w = getWidth();
            double room = stageBottom - 36;
            double foot = Math.max(16, Math.min(Math.min(PAWN_FOOT, w * 0.17), room / 3.95));
            double rx = foot * 1.8;
            double ry = rx * 0.46;
            double thick = foot * 0.36;
            // the stand sits low on the stage; on a tall card the pawn and the stand move to the middle
            double spare = Math.max(0, room - foot * 3.95);
            return new Stand(w / 2.0, stageBottom - 8 - thick - ry - spare * 0.42, foot, rx, ry, thick);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (!name.isVisible()) {
                return; // a free seat: the Join button paints it
            }
            Graphics2D g = Theme.quality(g0);
            Color c = Theme.player(color);
            Stand s = stand();
            // the card and the lit stand stay the same from frame to frame, so they are kept as a picture
            skin.paint(g, getWidth(), getHeight(), color + "/" + flagged + "/" + who.value(), gs -> paintCard(gs, c, s));
            paintLive(g, c, s);
            g.dispose();
        }

        /** The card: dark glass in the color of the player, the lamp, the stand and the label. */
        private void paintCard(Graphics2D g, Color c, Stand s) {
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D card = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 26, 26);
            g.setColor(new Color(7, 22, 27, 214));
            g.fill(card);
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(c, 0.36f), 0, h * 0.7f, Theme.alpha(c, 0.04f)));
            g.fill(card);

            Graphics2D gs = (Graphics2D) g.create();
            gs.clip(card);
            paintStand(gs, c, s);
            gs.dispose();

            // "PLAYER 1" in the corner
            g.setFont(spaced(Theme.ui(800, 12f), 0.12));
            g.setColor(Theme.mix(c, Color.WHITE, 0.55f));
            String label = "PLAYER " + (index + 1);
            g.drawString(label, 18, 29);
            if (who.value()) {
                // a computer seat says so next to its number
                float x = 18 + g.getFontMetrics().stringWidth(label) + 10;
                g.setColor(Theme.alpha(Theme.CHALK, 0.6f));
                g.drawString("\u00B7  COMPUTER", x, 29);
            }

            g.setColor(flagged ? Theme.DANGER : Theme.alpha(Theme.mix(c, Color.WHITE, 0.15f), 0.75f));
            g.setStroke(new BasicStroke(flagged ? 2.2f : 1.5f));
            g.draw(card);
        }

        /** The lamp over the seat and the stand under it, in the color of the player. */
        private void paintStand(Graphics2D g, Color c, Stand s) {
            double cx = s.cx;
            double gy = s.gy;
            double foot = s.foot;
            double rx = s.rx;
            double ry = s.ry;
            double thick = s.thick;
            Color light = Theme.mix(c, Color.WHITE, 0.45f);

            // the lamp: a cone of light from above and a glow behind the pawn
            Path2D.Double cone = new Path2D.Double();
            cone.moveTo(cx - foot * 0.5, -2);
            cone.lineTo(cx + foot * 0.5, -2);
            cone.lineTo(cx + rx * 1.05, gy + ry * 0.4);
            cone.lineTo(cx - rx * 1.05, gy + ry * 0.4);
            cone.closePath();
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(light, 0.26f), 0, (float) gy, Theme.alpha(light, 0.03f)));
            g.fill(cone);
            double halo = foot * 3.3;
            g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(cx, gy - foot * 1.25), (float) halo,
                    new float[]{0f, 1f}, new Color[]{Theme.alpha(c, 0.44f), Theme.alpha(c, 0f)}));
            g.fill(new Ellipse2D.Double(cx - halo, gy - foot * 1.25 - halo, halo * 2, halo * 2));

            // light on the floor round the stand
            double fx = rx * 1.55;
            double fyr = ry * 1.9;
            g.setPaint(new RadialGradientPaint(new Rectangle2D.Double(cx - fx, gy + thick - fyr, fx * 2, fyr * 2),
                    new float[]{0.3f, 1f}, new Color[]{Theme.alpha(c, 0.56f), Theme.alpha(c, 0f)},
                    RadialGradientPaint.CycleMethod.NO_CYCLE));
            g.fill(new Ellipse2D.Double(cx - fx, gy + thick - fyr, fx * 2, fyr * 2));

            // the stand: a low round block with a strip of light round it
            Path2D.Double side = new Path2D.Double();
            side.moveTo(cx - rx, gy);
            side.lineTo(cx - rx, gy + thick);
            side.append(new Arc2D.Double(cx - rx, gy + thick - ry, rx * 2, ry * 2, 180, 180, Arc2D.OPEN), true);
            side.lineTo(cx + rx, gy);
            side.closePath();
            Color deep = Theme.mix(c, Theme.INK, 0.72f);
            g.setPaint(new LinearGradientPaint((float) (cx - rx), 0, (float) (cx + rx), 0, new float[]{0f, 0.3f, 1f},
                    new Color[]{Theme.mix(c, Theme.INK, 0.6f), Theme.mix(c, Theme.INK, 0.42f), Theme.mix(deep, Color.BLACK, 0.35f)}));
            g.fill(side);
            Arc2D.Double strip = strip(s);
            g.setStroke(new BasicStroke((float) Math.max(3, thick * 0.5), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.alpha(c, 0.4f));
            g.draw(strip);
            g.setStroke(new BasicStroke((float) Math.max(1.4, thick * 0.16), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.6f), 0.85f));
            g.draw(strip);

            // its top, lit from above, with a ring where the pawn stands
            Ellipse2D.Double top = new Ellipse2D.Double(cx - rx, gy - ry, rx * 2, ry * 2);
            g.setPaint(new RadialGradientPaint(new Rectangle2D.Double(cx - rx, gy - ry, rx * 2, ry * 2),
                    new float[]{0f, 1f}, new Color[]{Theme.mix(c, Theme.INK, 0.25f), Theme.mix(c, Theme.INK, 0.74f)},
                    RadialGradientPaint.CycleMethod.NO_CYCLE));
            g.fill(top);
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.55f), 0.9f));
            g.draw(top);
            g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.5f), 0.35f));
            g.draw(new Ellipse2D.Double(cx - rx * 0.74, gy - ry * 0.74, rx * 1.48, ry * 1.48));
        }

        /** The strip of light round the front of the stand. */
        private Arc2D.Double strip(Stand s) {
            return new Arc2D.Double(s.cx - s.rx, s.gy + s.thick * 0.5 - s.ry, s.rx * 2, s.ry * 2, 180, 180, Arc2D.OPEN);
        }

        /** What moves on the card: the strip of light, the small lights in the lamp, the pawn and the badge. */
        private void paintLive(Graphics2D g, Color c, Stand s) {
            double cx = s.cx;
            double gy = s.gy;
            double foot = s.foot;
            if (life.isRunning()) {
                double t = time() + index * 1.3;
                // the strip of light breathes
                float breath = (float) (0.5 + 0.5 * Math.sin(t * 1.5));
                g.setStroke(new BasicStroke((float) Math.max(1.4, s.thick * 0.16), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                g.setColor(Theme.alpha(Color.WHITE, 0.55f * breath));
                g.draw(strip(s));
                // small lights rise in the lamp
                for (int i = 0; i < 4; i++) {
                    double life01 = (t * 0.22 + i * 0.25 + index * 0.13) % 1.0;
                    double sx = cx + Math.sin(i * 2.4 + index + t * 0.6) * s.rx * 0.62;
                    double sy = gy - life01 * foot * 3.2;
                    float a = (float) (Math.sin(life01 * Math.PI) * 0.75);
                    double d = 2 + (i % 2);
                    g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.7f), a));
                    g.fill(new Ellipse2D.Double(sx - d / 2, sy - d / 2, d, d));
                }
            }

            // the pawn: it drops in when the player sits down and hops once after a change
            Piece3D.Sprite sprite = pawns[color.ordinal()];
            double fall = (1 - drop) * foot * 2.6;
            double lift = pop < 1 ? Math.abs(Math.sin(pop * Math.PI)) * foot * 0.6 * (1 - pop * 0.4) : 0;
            double up = fall + lift;
            double near = 1 / (1 + up / (foot * 0.9));
            g.setColor(new Color(0, 0, 0, (int) (120 * near)));
            g.fill(new Ellipse2D.Double(cx - foot * 1.12 * near, gy - foot * 0.36 * near, foot * 2.24 * near, foot * 0.72 * near));
            if (sprite != null) {
                Graphics2D gp = (Graphics2D) g.create();
                fade(gp, drop * 2.2);
                Piece3D.draw(gp, sprite, cx, gy - up, foot);
                gp.dispose();
            }

            // person or computer, on a round badge at the foot of the stand
            double b = Math.max(26, foot * 0.72);
            double grow = pop < 1 ? 0.6 + 0.4 * Anim.Ease.OUT_BACK.apply(pop) : 1;
            Graphics2D gb = (Graphics2D) g.create();
            gb.translate(cx + s.rx * 0.80, gy + s.thick * 0.4);
            gb.scale(grow, grow);
            gb.setColor(new Color(0, 0, 0, 90));
            gb.fill(new Ellipse2D.Double(-b / 2, -b / 2 + 2, b, b));
            gb.setColor(Theme.INK);
            gb.fill(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
            gb.setColor(Theme.mix(c, Color.WHITE, 0.3f));
            gb.setStroke(new BasicStroke(1.8f));
            gb.draw(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
            Icons.draw(gb, who.value() ? Icon.BOT : Icon.USER, -b * 0.3, -b * 0.3, b * 0.6, Theme.CHALK);
            gb.dispose();
        }

        /** A free seat: one big button that adds a player. */
        private final class Join extends A11yComponent {
            private float hover;
            private final Skin free = new Skin();

            Join() {
                super(AccessibleRole.PUSH_BUTTON);
                setFocusable(true);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                getAccessibleContext().setAccessibleName("Add player " + (index + 1));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) t; repaint(); });
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        Anim.run(160, Anim.Ease.OUT_CUBIC, t -> { hover = (float) (1 - t); repaint(); });
                    }

                    @Override
                    public void mousePressed(MouseEvent e) {
                        join();
                    }
                });
                getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "join");
                getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "join");
                getActionMap().put("join", new AbstractAction() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        join();
                    }
                });
                addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent e) { repaint(); }

                    @Override
                    public void focusLost(FocusEvent e) { repaint(); }
                });
            }

            /** Every seat up to this one gets a player; the new player can type a name at once. */
            private void join() {
                hover = 0;
                Sfx.get().play(Sfx.Sound.ENTER, 0.7f, 1f);
                count.setValue(index + 1);
                name.requestFocusInWindow();
                name.selectAll();
            }

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Theme.quality(g0);
                float glow = Math.max(hover, hasFocus() ? 0.7f : 0);
                if (hover == 0 || hover == 1) {
                    free.paint(g, getWidth(), getHeight(), String.valueOf(glow), gs -> paintFree(gs, glow));
                } else {
                    paintFree(g, glow);
                }
                g.dispose();
            }

            private void paintFree(Graphics2D g, float glow) {
                int w = getWidth();
                int h = getHeight();
                RoundRectangle2D card = new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, 26, 26);
                g.setColor(new Color(7, 22, 27, (int) (120 + 50 * glow)));
                g.fill(card);
                g.setColor(Theme.alpha(Theme.CHALK, 0.26f + 0.5f * glow));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{7f, 7f}, 0f));
                g.draw(card);

                // an empty stand waits for a pawn
                double cx = w / 2.0;
                double cy = h * 0.44;
                double rx = Math.min(w * 0.3, 78);
                g.setStroke(new BasicStroke(1.4f));
                g.setColor(Theme.alpha(Theme.CHALK, 0.14f + 0.2f * glow));
                g.draw(new Ellipse2D.Double(cx - rx, cy + 34, rx * 2, rx * 0.68));
                g.draw(new Ellipse2D.Double(cx - rx * 0.7, cy + 34 + rx * 0.1, rx * 1.4, rx * 0.48));

                double r = 27 + glow * 3;
                g.setColor(Theme.alpha(Theme.CHALK, 0.10f + 0.16f * glow));
                g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
                g.setColor(Theme.alpha(Theme.CHALK, 0.5f + 0.5f * glow));
                g.setStroke(new BasicStroke(1.6f));
                g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
                Icons.draw(g, Icon.PLUS, cx - 12, cy - 12, 24, Theme.mix(Theme.CHALK_DIM, Theme.CHALK, 0.4f + 0.6f * glow));

                g.setFont(Theme.ui(700, 16f));
                FontMetrics fm = g.getFontMetrics();
                String title = "Add player";
                g.setColor(Theme.mix(Theme.CHALK_DIM, Theme.CHALK, 0.5f + 0.5f * glow));
                g.drawString(title, (float) (cx - fm.stringWidth(title) / 2.0), (float) (cy + 34 + rx * 0.68 + 30));
                g.setFont(spaced(Theme.ui(700, 11.5f), 0.12));
                fm = g.getFontMetrics();
                String seatLabel = "SEAT " + (index + 1) + " IS FREE";
                g.setColor(Theme.CHALK_FAINT);
                g.drawString(seatLabel, (float) (cx - fm.stringWidth(seatLabel) / 2.0), 29);
            }
        }

        /** The four colors to pick from. Colors of other players are faded and crossed out. */
        private final class Swatches extends A11yComponent {
            private static final int DOT = 20;
            private static final int GAP = 14;
            private boolean error;

            Swatches() {
                super(AccessibleRole.COMBO_BOX);
                setFocusable(true);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                getAccessibleContext().setAccessibleName("Color of player " + (index + 1));
                setToolTipText("");
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        requestFocusInWindow();
                        PlayerColor c = at(e.getX());
                        if (c != null) {
                            pick(c);
                        }
                    }
                });
                getInputMap().put(KeyStroke.getKeyStroke("LEFT"), "before");
                getInputMap().put(KeyStroke.getKeyStroke("RIGHT"), "after");
                getActionMap().put("before", new AbstractAction() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        step(-1);
                    }
                });
                getActionMap().put("after", new AbstractAction() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        step(1);
                    }
                });
                addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent e) { repaint(); }

                    @Override
                    public void focusLost(FocusEvent e) { repaint(); }
                });
            }

            private double first() {
                PlayerColor[] all = PlayerColor.values();
                return (getWidth() - (all.length * DOT + (all.length - 1) * GAP)) / 2.0;
            }

            /** The color under this x, or null between and beside the dots. */
            private PlayerColor at(int x) {
                int i = (int) Math.floor((x - first() + GAP / 2.0) / (DOT + GAP));
                return i >= 0 && i < PlayerColor.values().length ? PlayerColor.values()[i] : null;
            }

            /** The arrow keys go to the next color that no other player has. */
            private void step(int by) {
                PlayerColor[] all = PlayerColor.values();
                for (int k = 1; k < all.length; k++) {
                    PlayerColor c = all[Math.floorMod(color.ordinal() + by * k, all.length)];
                    if (!takenByOther(Seat.this, c)) {
                        pick(c);
                        return;
                    }
                }
            }

            @Override
            public String getToolTipText(MouseEvent e) {
                PlayerColor c = at(e.getX());
                if (c == null) {
                    return null;
                }
                return takenByOther(Seat.this, c) ? c.displayName() + " is taken" : c.displayName();
            }

            void flagError(boolean value) {
                error = value;
                repaint();
            }

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Theme.quality(g0);
                getAccessibleContext().setAccessibleDescription(color.displayName());
                double x0 = first();
                double cy = getHeight() / 2.0;
                PlayerColor[] all = PlayerColor.values();
                if (hasFocus()) {
                    g.setColor(Theme.alpha(Theme.CHALK, 0.6f));
                    g.setStroke(new BasicStroke(1.4f));
                    double fw = all.length * DOT + (all.length - 1) * GAP + 18;
                    g.draw(new RoundRectangle2D.Double(x0 - 9, 0.7, fw, getHeight() - 1.4, getHeight(), getHeight()));
                }
                for (int i = 0; i < all.length; i++) {
                    PlayerColor c = all[i];
                    double x = x0 + i * (DOT + GAP);
                    boolean busy = takenByOther(Seat.this, c);
                    // the picked dot pops: bigger for a moment, then back
                    double big = c == color && pop < 1 ? Math.sin(pop * Math.PI) * 3 : 0;
                    double d = (c == color ? DOT - 6 : DOT - 4) + big * 2;
                    g.setColor(Theme.alpha(Theme.player(c), busy ? 0.28f : 1f));
                    g.fill(new Ellipse2D.Double(x + (DOT - d) / 2, cy - d / 2, d, d));
                    if (busy) {
                        g.setColor(Theme.alpha(Theme.CHALK, 0.55f));
                        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(new Line2D.Double(x + 5, cy - 5, x + DOT - 5, cy + 5));
                    }
                    if (c == color) {
                        g.setColor(error ? Theme.DANGER : Theme.CHALK);
                        g.setStroke(new BasicStroke(2f));
                        g.draw(new Ellipse2D.Double(x - 1, cy - DOT / 2.0 - 1, DOT + 2, DOT + 2));
                    }
                }
                g.dispose();
            }
        }
    }
}
