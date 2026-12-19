package View.screens;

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
import View.ui.Reveal;
import View.ui.Sfx;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.Surface;
import View.ui.Text;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RadialGradientPaint;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * New game setup (P-SET-1 to P-SET-4).
 * Left side: number of players and difficulty. Right side: a row per player
 * with a name and a color. The values are checked by GameConfig in the model;
 * this screen only shows the error and marks the field.
 */
public final class SetupScreen extends Screen {
    private final Segmented<Integer> count;
    private final List<DifficultyCard> cards = new ArrayList<>();
    private final List<Seat> seats = new ArrayList<>();
    private final JPanel seatList = new JPanel();
    private final JLabel error = Text.label(" ", Theme.ui(600, 14f), Theme.DANGER);
    private Difficulty difficulty = Difficulty.EASY;
    private final List<Reveal> reveals = new ArrayList<>();
    private Reveal startReveal;
    private int shownSeats;
    /** Moves the small dice on the chosen difficulty card and shines the Start button. Runs only while the screen is shown. */
    private final Timer life = new Timer(1000 / 30, e -> tick());
    private final long born = System.nanoTime();
    private double lastShine;

    /**
     * @param previous last game's setup to fill in again, or null
     * @param onStart  called with a valid config when the player presses Start
     * @param onBack   called when the player goes back to Home
     */
    public SetupScreen(GameConfig previous, Consumer<GameConfig> onStart, Runnable onBack) {
        JPanel root = new JPanel(new BorderLayout(0, 22));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 22, 48, 32, 48));
        root.add(header(onBack), BorderLayout.NORTH);

        if (previous != null) {
            difficulty = previous.difficulty();
        }

        // left card: number of players and difficulty
        Surface left = new Surface(new BorderLayout(), 28);
        left.setBorder(BorderFactory.createEmptyBorder(24, 26, 24, 26));
        JPanel leftCol = new JPanel();
        leftCol.setOpaque(false);
        leftCol.setLayout(new BoxLayout(leftCol, BoxLayout.Y_AXIS));
        leftCol.add(section("How many players?"));
        leftCol.add(Box.createVerticalStrut(10));
        int initialCount = previous == null ? 4 : previous.seats().size();
        count = new Segmented<>(List.of(2, 3, 4), n -> n + " players", initialCount);
        count.setAlignmentX(Component.LEFT_ALIGNMENT);
        count.getAccessibleContext().setAccessibleName("Number of players");
        count.onChange(n -> changeCount());
        leftCol.add(count);
        leftCol.add(Box.createVerticalStrut(26));
        leftCol.add(section("Difficulty"));
        leftCol.add(Box.createVerticalStrut(10));
        for (Difficulty d : Difficulty.values()) {
            DifficultyCard card = new DifficultyCard(d);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            cards.add(card);
            leftCol.add(card);
            leftCol.add(Box.createVerticalStrut(10));
        }
        left.add(leftCol, BorderLayout.NORTH);

        // right card: one row per player
        Surface right = new Surface(new BorderLayout(), 28);
        right.setBorder(BorderFactory.createEmptyBorder(24, 26, 24, 26));
        // "All computers": one click to watch a whole game played by the computer (US-19)
        JPanel playersHead = new JPanel(new BorderLayout());
        playersHead.setOpaque(false);
        playersHead.add(section("Players"), BorderLayout.WEST);
        GameButton allComputers = new GameButton("All computers", Icon.BOT, GameButton.Variant.GHOST).size(32, 13f);
        allComputers.setToolTipText("Every player is the computer: watch a whole game");
        allComputers.onClick(() -> {
            for (Seat seat : seats) {
                if (!seat.who.value()) {
                    seat.who.setValue(true);
                    seat.hop();
                }
            }
        });
        playersHead.add(allComputers, BorderLayout.EAST);
        right.add(playersHead, BorderLayout.NORTH);
        seatList.setOpaque(false);
        seatList.setLayout(new BoxLayout(seatList, BoxLayout.Y_AXIS));
        seatList.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        right.add(seatList, BorderLayout.CENTER);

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

        JPanel cols = new JPanel(new GridLayout(1, 2, 22, 0));
        cols.setOpaque(false);
        cols.add(reveal(left, -36, 0));
        cols.add(reveal(right, 36, 0));
        root.add(cols, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(error, BorderLayout.WEST);
        GameButton start = new GameButton("Start game", Icon.PLAY, GameButton.Variant.PRIMARY).size(56, 17f);
        start.onClick(() -> tryStart(onStart));
        startReveal = reveal(start, 0, 24);
        footer.add(startReveal, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);

        add(root, BorderLayout.CENTER);
        rebuildSeats();
    }

    private Reveal reveal(Component content, int dx, int dy) {
        Reveal r = new Reveal(content, dx, dy);
        reveals.add(r);
        return r;
    }

    private double time() {
        return (System.nanoTime() - born) / 1e9;
    }

    private void tick() {
        for (DifficultyCard card : cards) {
            if (card.level == difficulty) {
                card.repaint();
            }
        }
        // the Start button catches the light every few seconds
        if (time() - lastShine > 4.2) {
            lastShine = time();
            startReveal.shine();
        }
    }

    @Override
    public void onShow() {
        // the two cards slide in from the sides, the players one after the other
        for (int i = 0; i < reveals.size(); i++) {
            reveals.get(i).play(i * 90);
        }
        for (int i = 0; i < count.value(); i++) {
            seats.get(i).enter(260 + i * 80);
        }
        if (!Anim.reducedMotion()) {
            lastShine = time() - 2.6;
            life.start();
        }
    }

    @Override
    public void onHide() {
        life.stop();
    }

    private JPanel header(Runnable onBack) {
        JPanel header = new JPanel(new BorderLayout(18, 0));
        header.setOpaque(false);
        GameButton back = new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack);
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        backWrap.setOpaque(false);
        backWrap.add(back);
        header.add(backWrap, BorderLayout.WEST);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.add(Text.label("New game", Theme.display(900, 38f), Theme.CHALK));
        titleBox.add(Text.label("Choose who plays and how hard the board is.", Theme.ui(500, 16f), Theme.CHALK_DIM));
        header.add(titleBox, BorderLayout.CENTER);
        return header;
    }

    private static JLabel section(String text) {
        JLabel label = Text.label(text, Theme.ui(700, 17f), Theme.CHALK);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    /** Sends the values to the model. If something is wrong, shows the message and marks the field. */
    private void tryStart(Consumer<GameConfig> onStart) {
        clearErrors();
        GameConfig.Builder builder = GameConfig.builder().difficulty(difficulty);
        for (int i = 0; i < count.value(); i++) {
            Seat seat = seats.get(i);
            builder.seat(seat.name.getText(), seat.color, seat.who.value());
        }
        try {
            onStart.accept(builder.build());
        } catch (SetupException e) {
            error.setText(e.getMessage());
            if (e.seat() >= 0) {
                Seat seat = seats.get(e.seat());
                if (e.field() == SetupException.Field.NAME) {
                    Field.flagError(seat.name, true);
                    seat.name.requestFocusInWindow();
                } else if (e.field() == SetupException.Field.COLOR) {
                    seat.swatches.flagError(true);
                }
            }
        }
    }

    private void clearErrors() {
        error.setText(" ");
        for (Seat seat : seats) {
            Field.flagError(seat.name, false);
            seat.swatches.flagError(false);
        }
    }

    /** New rows slide in; rows that go fade out first and are taken away after that. */
    private void changeCount() {
        int now = count.value();
        if (now < shownSeats && !Anim.reducedMotion()) {
            for (int i = now; i < shownSeats; i++) {
                seats.get(i).leave();
            }
            Anim.delay(170, () -> {
                if (count.value() == now) {
                    rebuildSeats();
                }
            });
            clearErrors();
            return;
        }
        int before = shownSeats;
        rebuildSeats();
        for (int i = before; i < now; i++) {
            seats.get(i).enter((i - before) * 70);
        }
    }

    /** Shows the rows for the chosen number of players. */
    private void rebuildSeats() {
        // a hidden row could keep a color that a visible row took meanwhile,
        // so give every visible row a free color before showing it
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
        seatList.removeAll();
        shownSeats = count.value();
        for (int i = 0; i < count.value(); i++) {
            seats.get(i).settle();
            seatList.add(seats.get(i));
            seatList.add(Box.createVerticalStrut(12));
        }
        seatList.revalidate();
        seatList.repaint();
        clearErrors();
    }

    /** True if another visible row already has this color. */
    private boolean takenByOther(Seat seat, PlayerColor color) {
        for (int i = 0; i < count.value(); i++) {
            Seat other = seats.get(i);
            if (other != seat && other.color == color) {
                return true;
            }
        }
        return false;
    }

    private void repaintSeats() {
        for (Seat seat : seats) {
            seat.repaint();
        }
    }

    // ------------------------------------------------------------------ difficulty card

    /** One difficulty option. A level that isn't available is shown locked. */
    private final class DifficultyCard extends A11yComponent {
        private final Difficulty level;
        private final String summary;
        private final String details;
        private float hover;
        private float on;
        private double bump = 1;

        DifficultyCard(Difficulty level) {
            super(AccessibleRole.RADIO_BUTTON);
            this.level = level;
            this.summary = switch (level) {
                case EASY -> "Classic board with one die.";
                case MEDIUM -> "Bigger board, two dice, questions and surprises.";
                case HARD -> "Biggest board, UltraBoost die, questions and surprises.";
            };
            this.details = switch (level) {
                case EASY -> "52-square track   4 safe squares   Step die";
                case MEDIUM -> "Outer 64-square ring   Boost die   Questions   Surprises";
                case HARD -> "Outer 72-square ring   UltraBoost die   Surprises";
            };
            this.on = level == difficulty ? 1 : 0;
            setPreferredSize(new Dimension(420, 86));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
            setFocusable(level.isAvailable());
            setEnabled(level.isAvailable());
            setCursor(Cursor.getPredefinedCursor(level.isAvailable() ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            getAccessibleContext().setAccessibleName(level.displayName() + " difficulty"
                    + (level.isAvailable() ? "" : ", not available yet"));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    if (isEnabled()) {
                        Anim.run(140, Anim.Ease.OUT_CUBIC, t -> { hover = (float) t; repaint(); });
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (isEnabled()) {
                        Anim.run(140, Anim.Ease.OUT_CUBIC, t -> { hover = (float) (1 - t); repaint(); });
                    }
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    choose();
                }
            });
            getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "choose");
            getActionMap().put("choose", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    choose();
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) { repaint(); }

                @Override
                public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        void choose() {
            if (!isEnabled() || difficulty == level) {
                return;
            }
            difficulty = level;
            error.setText(" ");
            Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1f + level.ordinal() * 0.12f);
            for (DifficultyCard card : cards) {
                float from = card.on;
                float target = card.level == level ? 1 : 0;
                Anim.run(220, Anim.Ease.OUT_CUBIC, t -> {
                    card.on = (float) Anim.lerp(from, target, t);
                    card.repaint();
                });
            }
            // the chosen card is pressed in a little and springs back
            Anim.run(420, Anim.Ease.OUT_BACK, t -> {
                bump = 0.955 + 0.045 * t;
                repaint();
            });
        }

        /** The dice of this level. On the chosen card they hop and show a new number now and then. */
        private void paintDice(Graphics2D g, double x, double cy, boolean available) {
            boolean alive = level == difficulty && life.isRunning();
            double t = alive ? time() : 0;
            float alpha = available ? 0.45f + 0.55f * on : 0.25f;
            double beat = t * 1.6 + level.ordinal();
            double hop = alive ? Math.abs(Math.sin(beat * Math.PI)) * 7 : 0;
            double turn = alive ? Math.sin(beat * Math.PI * 2) * 0.16 : -0.1;
            int value = alive ? 1 + (int) ((Math.floor(beat) * 7 + level.ordinal()) % 6) : 5;
            paintDie(g, x, cy - hop * 0.6, 25, turn, Theme.CHALK, Theme.INK, value, "", alpha);
            if (level != Difficulty.EASY) {
                // the second die: Boost on Medium, UltraBoost on Hard
                double beat2 = beat + 0.5;
                double hop2 = alive ? Math.abs(Math.sin(beat2 * Math.PI)) * 7 : 0;
                double turn2 = alive ? Math.sin(beat2 * Math.PI * 2) * -0.16 : 0.12;
                int number = alive ? 1 + (int) ((Math.floor(beat2) * 5 + 2) % (level == Difficulty.HARD ? 6 : 4)) : 3;
                Color face = level == Difficulty.HARD ? new Color(0xE5484D) : new Color(0x8B5CF6);
                paintDie(g, x + 34, cy - hop2 * 0.6, 25, turn2, face, Color.WHITE, 0, String.valueOf(number), alpha);
            }
        }

        private Color accent() {
            return switch (level) {
                case EASY -> Theme.LEVEL_EASY;
                case MEDIUM -> Theme.LEVEL_MEDIUM;
                case HARD -> Theme.LEVEL_HARD;
            };
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            boolean available = level.isAvailable();
            Color accent = available ? accent() : Theme.alpha(accent(), 0.35f);
            if (bump != 1) {
                g.translate(w / 2.0, h / 2.0);
                g.scale(bump, bump);
                g.translate(-w / 2.0, -h / 2.0);
            }
            RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 20, 20);
            g.setColor(Theme.alpha(Color.WHITE, 0.03f + hover * 0.04f));
            g.fill(shape);
            g.setColor(Theme.alpha(accent, 0.16f * on));
            g.fill(shape);
            g.setColor(on > 0.5 ? accent : hasFocus() ? Theme.alpha(Theme.CHALK, 0.7f) : Theme.LINE_STRONG);
            g.setStroke(new BasicStroke(on > 0.5 ? 2f : 1.2f));
            g.draw(shape);

            // 1, 2 or 3 bars for the level
            int bars = level.ordinal() + 1;
            for (int i = 0; i < 3; i++) {
                g.setColor(i < bars ? accent : Theme.LINE_STRONG);
                g.fill(new RoundRectangle2D.Double(22 + i * 12, 24, 8, 26, 4, 4));
            }
            g.setFont(Theme.display(900, 19f));
            g.setColor(available ? Theme.CHALK : Theme.CHALK_FAINT);
            g.drawString(level.displayName(), 74, 36);
            g.setFont(Theme.ui(500, 13.5f));
            g.setColor(available ? Theme.CHALK_DIM : Theme.CHALK_FAINT);
            g.drawString(summary, 74, 56);
            g.setFont(Theme.ui(600, 12f));
            g.setColor(Theme.CHALK_FAINT);
            g.drawString(details, 74, 74);

            if (w > 540) {
                paintDice(g, w - 132, 27, available);
            }
            if (on > 0.5) {
                double size = 24;
                g.setColor(accent);
                g.fill(new Ellipse2D.Double(w - size - 18, (h - size) / 2, size, size));
                Icons.draw(g, Icon.CHECK, w - size - 18 + 4, (h - size) / 2 + 4, size - 8, Theme.INK);
            } else if (!available) {
                Icons.draw(g, Icon.LOCK, w - 38, (h - 18) / 2.0, 18, Theme.CHALK_FAINT);
            }
            g.dispose();
        }
    }

    /** A small die for the difficulty cards. turn tilts it, value is the number of dots (0 = show the text). */
    private static void paintDie(Graphics2D g0, double cx, double cy, double size, double turn, Color face, Color ink,
                                 int value, String text, float alpha) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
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
            java.awt.FontMetrics fm = g.getFontMetrics();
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

    // ------------------------------------------------------------------ player row

    /** A player row: colored token, name field, the four color dots and Person / Computer. */
    private final class Seat extends JPanel {
        final JTextField name;
        final Swatches swatches = new Swatches();
        final Segmented<Boolean> who;
        PlayerColor color;
        /** 0 = hidden, 1 = in place. Used when a row comes in or goes away. */
        double appear = 1;
        /** Goes from 0 to 1 after a color or Person/Computer change: the pawn hops and the dot pops. */
        double pop = 1;
        /** Counts enter/leave calls, so an older animation can't overwrite a newer one. */
        private int motion;

        Seat(int index, String initialName, PlayerColor color, boolean computer) {
            super(new BorderLayout(14, 0));
            this.color = color;
            setOpaque(false);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
            setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

            name = Field.text("Player name");
            name.setText(initialName);
            name.getAccessibleContext().setAccessibleName("Name of player " + (index + 1));
            name.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) { Field.flagError(name, false); }

                @Override
                public void removeUpdate(DocumentEvent e) { Field.flagError(name, false); }

                @Override
                public void changedUpdate(DocumentEvent e) { }
            });

            JPanel middle = new JPanel(new BorderLayout(0, 8));
            middle.setOpaque(false);
            middle.add(name, BorderLayout.CENTER);
            middle.add(swatches, BorderLayout.SOUTH);
            add(new Token(), BorderLayout.WEST);
            add(middle, BorderLayout.CENTER);

            // US-19: each seat is played by a person or by the computer
            who = new Segmented<>(List.of(false, true), c -> c ? "Computer" : "Person", computer);
            who.setPreferredSize(new Dimension(190, 40));
            who.getAccessibleContext().setAccessibleName("Player " + (index + 1) + " is played by");
            who.onChange(c -> hop());
            JPanel east = new JPanel(new GridBagLayout());
            east.setOpaque(false);
            east.add(who);
            add(east, BorderLayout.EAST);
        }

        void pick(PlayerColor c) {
            // P-SET-3: a color that another player has is not offered
            if (takenByOther(this, c)) {
                return;
            }
            boolean changed = color != c;
            color = c;
            swatches.flagError(false);
            repaintSeats();
            if (changed) {
                hop();
            }
        }

        private void hop() {
            Anim.run(460, Anim.Ease.LINEAR, t -> {
                pop = t;
                repaint();
            });
        }

        void enter(int delay) {
            if (Anim.reducedMotion()) {
                return;
            }
            int mine = ++motion;
            appear = 0;
            repaint();
            Anim.delay(delay, () -> Anim.run(420, Anim.Ease.OUT_EXPO, t -> {
                if (mine == motion) {
                    appear = t;
                    repaint();
                }
            }));
        }

        void leave() {
            int mine = ++motion;
            Anim.run(160, Anim.Ease.OUT_CUBIC, t -> {
                if (mine == motion) {
                    appear = 1 - t;
                    repaint();
                }
            });
        }

        /** Stops a running enter or leave and shows the row in its place. */
        void settle() {
            motion++;
            appear = 1;
        }

        /** The whole row, with its fields, fades and slides while it comes in or goes away. */
        @Override
        public void paint(Graphics g0) {
            if (appear >= 1) {
                super.paint(g0);
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(appear)));
            g.translate((1 - appear) * 44, 0);
            super.paint(g);
            g.dispose();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 20, 20);
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(Theme.player(color), 0.2f), getWidth(), 0,
                    Theme.alpha(Theme.player(color), 0.02f)));
            g.fill(shape);
            g.setColor(Theme.alpha(Theme.player(color), 0.45f));
            g.draw(shape);
            g.dispose();
        }

        /** A 3D pawn in the player's color, with a small badge: person or computer. */
        private final class Token extends JComponent {
            Token() {
                setPreferredSize(new Dimension(62, 62));
            }

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Theme.quality(g0);
                double pixels = g.getTransform().getScaleX();
                double cx = 28;
                double foot = 19;
                double ground = getHeight() / 2.0 + 24;
                // one hop after a change
                double lift = pop < 1 ? Math.abs(Math.sin(pop * Math.PI)) * 12 * (1 - pop * 0.4) : 0;
                double near = 1 / (1 + lift / 20);
                g.setColor(new Color(0, 0, 0, (int) (90 * near)));
                g.fill(new Ellipse2D.Double(cx - foot * 1.05, ground - foot * 0.45, foot * 2.3, foot * 0.95));
                Piece3D.draw(g, Piece3D.pawn(Theme.player(color), (int) Math.round(foot * pixels)), cx, ground - lift, foot);
                double b = 22;
                double bx = cx + 10;
                double by = ground - 12;
                double grow = pop < 1 ? 0.6 + 0.4 * Anim.Ease.OUT_BACK.apply(pop) : 1;
                g.translate(bx + b / 2, by + b / 2);
                g.scale(grow, grow);
                g.setColor(Theme.INK);
                g.fill(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
                g.setColor(Theme.alpha(Theme.player(color), 0.9f));
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
                Icons.draw(g, who.value() ? Icon.BOT : Icon.USER, -7, -7, 14, Theme.CHALK);
                g.dispose();
            }
        }

        /** The four color dots. Taken colors are faded and crossed out. */
        private final class Swatches extends JComponent {
            private boolean error;

            Swatches() {
                setPreferredSize(new Dimension(200, 22));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        int i = (e.getX() - 2) / 30;
                        if (i >= 0 && i < PlayerColor.values().length) {
                            pick(PlayerColor.values()[i]);
                        }
                    }
                });
            }

            void flagError(boolean value) {
                error = value;
                repaint();
            }

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Theme.quality(g0);
                for (int i = 0; i < PlayerColor.values().length; i++) {
                    PlayerColor c = PlayerColor.values()[i];
                    double x = 4 + i * 30;
                    boolean taken = takenByOther(Seat.this, c);
                    g.setColor(Theme.alpha(Theme.player(c), taken ? 0.3f : 1f));
                    // the picked dot pops: bigger for a moment, then back
                    double big = c == color && pop < 1 ? Math.sin(pop * Math.PI) * 3 : 0;
                    g.fill(new Ellipse2D.Double(x - big, 3 - big, 16 + big * 2, 16 + big * 2));
                    if (taken) {
                        g.setColor(Theme.alpha(Theme.CHALK, 0.5f));
                        g.setStroke(new BasicStroke(1.6f));
                        g.draw(new Line2D.Double(x + 3, 6, x + 13, 16));
                    }
                    if (c == color) {
                        g.setColor(error ? Theme.DANGER : Theme.CHALK);
                        g.setStroke(new BasicStroke(2f));
                        g.draw(new Ellipse2D.Double(x - 3, 0, 22, 22));
                    }
                }
                g.setFont(Theme.ui(600, 12f));
                g.setColor(Theme.CHALK_FAINT);
                g.drawString(color.displayName(), 130, 16);
                g.dispose();
            }
        }
    }
}
