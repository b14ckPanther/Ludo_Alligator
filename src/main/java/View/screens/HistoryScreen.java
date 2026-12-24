package View.screens;

import Model.Difficulty;
import Model.GameRecord;
import Model.PlayerColor;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.SmoothScroll;
import View.ui.Text;
import View.ui.Theme;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleStateSet;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * All saved games, newest first, with the date, difficulty, finishing order
 * and duration of each one (P-HIS-1). Rows that couldn't be read were already
 * skipped by the repository, so the rest is still shown (REL-2).
 *
 * <p>It stands in the same night room as the admin screens, on one glass
 * card: a header with the filter, four numbers that count up, and the games
 * as strips of glass. Only the strips that can be seen are painted, so ten
 * thousand games open as fast as ten (PER-3).
 */
public final class HistoryScreen extends NightScreen {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    // rows saved before the DB-2 columns have no player colors, so their places use medal colors
    private static final Color[] PLACE_COLORS = {
        new Color(0xFFC94A), new Color(0xC9D3D6), new Color(0xD08A4E), new Color(0x7E9A98)
    };
    /** The medal of each place: gold, silver, bronze, and a plain one for the last. */
    private static final Color[] MEDALS = {
        new Color(0xFFC94A), new Color(0xD5DEE2), new Color(0xD8925A), new Color(0x5E7A79)
    };
    private static final Font BADGE = Theme.ui(800, 11f).deriveFont(Map.of(TextAttribute.TRACKING, 0.08f));
    private static final Font SMALL_CAPS = Theme.ui(700, 11.5f).deriveFont(Map.of(TextAttribute.TRACKING, 0.06f));

    private final List<GameRecord> all;
    private List<GameRecord> shown = List.of();
    private Optional<Difficulty> level = Optional.empty();
    private final Segmented<Optional<Difficulty>> filter;
    private final Strips list = new Strips();
    private final JScrollPane scroll = Text.scroll(list);
    private final Line status = new Line();
    private final Tile played = new Tile("GAMES PLAYED", Icon.DICE, Theme.CHALK);
    private final Tile average = new Tile("AVERAGE LENGTH", Icon.CLOCK, new Color(0x6FC8E8));
    private final Tile most = new Tile("MOST WINS", Icon.CROWN, Theme.GOLD);
    private final Tile fastest = new Tile("FASTEST GAME", Icon.FLAG, Theme.SUCCESS);
    private Anim.Tween counting;

    /**
     * @param records saved games, newest first
     * @param onBack  goes back to Home
     */
    public HistoryScreen(List<GameRecord> records, Runnable onBack) {
        super("Back", Icon.BACK, onBack, true);
        this.all = records;
        List<Optional<Difficulty>> options = new ArrayList<>();
        options.add(Optional.empty());
        for (Difficulty d : Difficulty.values()) {
            options.add(Optional.of(d));
        }
        filter = new Segmented<>(options, o -> o.map(Difficulty::displayName).orElse("All"), Optional.empty());
        filter.accent(o -> o.map(HistoryScreen::levelColor).orElse(Theme.CHALK));
        filter.setPreferredSize(new Dimension(360, 42));
        filter.getAccessibleContext().setAccessibleName("Filter by difficulty");
        filter.onChange(this::show);

        JPanel card = card();
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 12));
        card.add(top(), BorderLayout.NORTH);
        card.add(new ListArea(), BorderLayout.CENTER);
        SmoothScroll.install(scroll);
        bindPage("PAGE_UP", -1);
        bindPage("PAGE_DOWN", 1);
        show(Optional.empty());
    }

    private JComponent top() {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        // the glass header: the title on the left, the filter on the right
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        header.add(new Title(), BorderLayout.CENTER);
        JPanel filterWrap = new JPanel(new GridBagLayout());
        filterWrap.setOpaque(false);
        filterWrap.add(filter);
        header.add(filterWrap, BorderLayout.EAST);
        addPart(top, header, 16);

        JPanel tiles = new JPanel(new GridLayout(1, 4, 12, 0));
        tiles.setOpaque(false);
        tiles.add(played);
        tiles.add(average);
        tiles.add(most);
        tiles.add(fastest);
        tiles.setPreferredSize(new Dimension(400, Tile.HEIGHT));
        addPart(top, tiles, 14);
        addPart(top, status, 0);
        return top;
    }

    private static void addPart(JPanel box, JComponent part, int gapAfter) {
        part.setAlignmentX(LEFT_ALIGNMENT);
        part.setMaximumSize(new Dimension(Integer.MAX_VALUE, part.getPreferredSize().height));
        box.add(part);
        if (gapAfter > 0) {
            box.add(Box.createVerticalStrut(gapAfter));
        }
    }

    private void bindPage(String key, int direction) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JScrollBar bar = scroll.getVerticalScrollBar();
                bar.setValue(bar.getValue() + direction * Math.max(60, bar.getVisibleAmount() - 60));
            }
        });
    }

    /** Fills the numbers and the list for the chosen difficulty (empty = all). */
    private void show(Optional<Difficulty> chosen) {
        level = chosen;
        shown = chosen.isEmpty() ? all : all.stream().filter(r -> r.difficulty() == chosen.get()).toList();
        HistoryStats stats = HistoryStats.of(shown);
        played.set(stats.games(), HistoryScreen::count, null);
        average.set(stats.games() == 0 ? -1 : stats.average(), Theme::formatDuration, null);
        fastest.set(stats.fastest(), Theme::formatDuration, null);
        if (stats.topWinner() == null) {
            most.set(-1, String::valueOf, null);
        } else {
            most.setName(stats.topWinner(), stats.winnerColor(), stats.topWins());
        }
        status.say(statusText(shown.size(), all.size(), chosen));
        list.reset();
        scroll.getVerticalScrollBar().setValue(0);
        countUp();
    }

    /** The line over the list: how many games are shown. */
    static String statusText(int shownCount, int allCount, Optional<Difficulty> chosen) {
        if (allCount == 0) {
            return "No games saved yet";
        }
        if (chosen.isEmpty()) {
            return allCount == 1 ? "Showing the only game" : "Showing all " + count(allCount) + " games";
        }
        String name = chosen.get().displayName().toLowerCase(Locale.ROOT);
        if (shownCount == 0) {
            return "No " + name + " games out of " + count(allCount);
        }
        return "Showing " + count(shownCount) + " " + name + (shownCount == 1 ? " game" : " games") + " of " + count(allCount);
    }

    /** The numbers count up from 0, unless motion is reduced. */
    private void countUp() {
        if (counting != null) {
            counting.cancel();
        }
        Tile[] tiles = {played, average, most, fastest};
        if (Anim.reducedMotion() || !isShowing()) {
            for (Tile t : tiles) {
                t.progress(1);
            }
            return;
        }
        counting = Anim.run(720, Anim.Ease.OUT_CUBIC, t -> {
            for (Tile tile : tiles) {
                tile.progress(t);
            }
        });
    }

    @Override
    protected Rectangle cardPlace(int w, int h) {
        return placeUnderHeader(w, h, 1240, 0);
    }

    @Override
    public void ahead(Graphics2D g) {
        super.ahead(g);
        for (Tile t : new Tile[]{played, average, most, fastest}) {
            t.paintComponent(g);
        }
    }

    @Override
    public void onShow() {
        super.onShow();
        if (!Anim.reducedMotion()) {
            for (Tile t : new Tile[]{played, average, most, fastest}) {
                t.progress(0);
            }
            Anim.delay(140, this::countUp);
        }
        focusFirst(list);
    }

    // ------------------------------------------------------------ for the tests

    /** How many games the list holds now. */
    int rowCount() {
        return shown.size();
    }

    /** What a screen reader says for the game in row i. */
    String rowName(int i) {
        return describe(shown.get(i));
    }

    /** The number on a tile, as it is shown when the count is done. */
    String tileText(int tile) {
        return new Tile[]{played, average, most, fastest}[tile].finalText();
    }

    String statusLine() {
        return status.text;
    }

    void filterBy(Optional<Difficulty> chosen) {
        filter.setValue(chosen);
    }

    JComponent listComponent() {
        return list;
    }

    JScrollPane scrollPane() {
        return scroll;
    }

    // ------------------------------------------------------------ helpers

    /** A number with a comma every three digits: 10,000. */
    static String count(long n) {
        return String.format(Locale.ENGLISH, "%,d", n);
    }

    static Color levelColor(Difficulty d) {
        return switch (d) {
            case EASY -> Theme.LEVEL_EASY;
            case MEDIUM -> Theme.LEVEL_MEDIUM;
            case HARD -> Theme.LEVEL_HARD;
        };
    }

    private static Color placeColor(GameRecord r, int i) {
        PlayerColor c = r.colors().get(i);
        return c != null ? Theme.player(c) : PLACE_COLORS[i];
    }

    static String ordinal(int place) {
        return switch (place) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> place + "th";
        };
    }

    /** One game in words: the number, the winner first (as before), then when, the level, the length and the others. */
    static String describe(GameRecord r) {
        StringBuilder s = new StringBuilder("Game " + r.id() + ", won by " + r.places().get(0));
        if (r.computers().get(0)) {
            s.append(" (computer)");
        }
        s.append(". ").append(DAY.format(r.endedAt())).append(' ').append(TIME.format(r.endedAt()))
                .append(", ").append(r.difficulty().displayName())
                .append(", ").append(Theme.formatDuration(r.durationSeconds()));
        for (int i = 1; i < r.places().size(); i++) {
            s.append(", ").append(ordinal(i + 1)).append(' ').append(r.places().get(i));
            if (r.computers().get(i)) {
                s.append(" (computer)");
            }
        }
        return s.toString();
    }

    private static float middle(FontMetrics fm, double center) {
        return (float) (center - fm.getHeight() / 2.0 + fm.getAscent());
    }

    // ------------------------------------------------------------ parts

    /** The title of the card, with the history icon in a glass ring. */
    private static final class Title extends A11yComponent {
        Title() {
            super(AccessibleRole.LABEL);
            setOpaque(false);
            setFocusable(false);
            getAccessibleContext().setAccessibleName("Game history");
            getAccessibleContext().setAccessibleDescription("Every finished game, newest first.");
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(300, 52);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int h = getHeight();
            double r = 22;
            double cy = h / 2.0;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(r, cy - 6), (float) (r * 1.4), new float[]{0f, 1f},
                    new Color[]{Theme.alpha(Theme.GOLD, 0.30f), Theme.alpha(Theme.GOLD, 0.06f)}));
            g.fill(new Ellipse2D.Double(0, cy - r, r * 2, r * 2));
            g.setColor(Theme.alpha(Theme.GOLD, 0.55f));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new Ellipse2D.Double(0.6, cy - r + 0.6, r * 2 - 1.2, r * 2 - 1.2));
            Icons.draw(g, Icon.HISTORY, r - 11, cy - 11, 22, Theme.GOLD);

            double x = r * 2 + 14;
            g.setFont(Theme.display(900, 22f));
            FontMetrics big = g.getFontMetrics();
            g.setColor(Theme.CHALK);
            g.drawString("Game history", (float) x, (float) (cy - 3));
            g.setFont(Theme.ui(500, 13.5f));
            FontMetrics small = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            g.drawString(Text.fit("Every finished game, newest first.", (int) (getWidth() - x), small::stringWidth),
                    (float) x, (float) (cy + 3 + small.getAscent()));
            g.dispose();
        }
    }

    /**
     * One number on a small glass tile, with an icon in a ring of its color.
     * The number counts up from 0 when it changes.
     */
    private static final class Tile extends A11yComponent {
        static final int HEIGHT = 86;
        private final String label;
        private final Icon icon;
        private final Color accent;
        private long value = -1;
        private java.util.function.LongFunction<String> format = String::valueOf;
        /** For "most wins": the name and the color of the player. */
        private String name;
        private Color nameColor;
        private double progress = 1;

        Tile(String label, Icon icon, Color accent) {
            super(AccessibleRole.LABEL);
            this.label = label;
            this.icon = icon;
            this.accent = accent;
            setOpaque(false);
            setFocusable(false);
        }

        /** A number; -1 shows a dash. */
        void set(long value, java.util.function.LongFunction<String> format, String name) {
            this.value = value;
            this.format = format;
            this.name = name;
            this.nameColor = null;
            named();
        }

        /** The player with the most wins, in their color, with the number of wins. */
        void setName(String name, PlayerColor color, int wins) {
            this.value = wins;
            this.format = n -> count(n) + (n == 1 ? " win" : " wins");
            this.name = name;
            this.nameColor = color == null ? Theme.GOLD : Theme.player(color);
            named();
        }

        private void named() {
            String words = label.charAt(0) + label.substring(1).toLowerCase(Locale.ROOT);
            getAccessibleContext().setAccessibleName(words + ": " + finalText());
            repaint();
        }

        String finalText() {
            if (value < 0) {
                return "-";
            }
            return name == null ? format.apply(value) : name + ", " + format.apply(value);
        }

        void progress(double t) {
            if (t != progress) {
                progress = t;
                repaint();
            }
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(180, HEIGHT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 22, 22);
            g.setColor(Theme.alpha(Color.WHITE, 0.05f));
            g.fill(shape);
            g.setPaint(new GradientPaint(0, 0, Theme.alpha(accent, 0.10f), 0, h, Theme.alpha(accent, 0f)));
            g.fill(shape);
            g.setColor(Theme.alpha(Color.WHITE, 0.11f));
            g.setStroke(new BasicStroke(1f));
            g.draw(shape);

            double ring = 40;
            double rx = 16;
            double ry = (h - ring) / 2.0;
            g.setColor(Theme.alpha(accent, 0.16f));
            g.fill(new Ellipse2D.Double(rx, ry, ring, ring));
            g.setColor(Theme.alpha(accent, 0.45f));
            g.draw(new Ellipse2D.Double(rx + 0.5, ry + 0.5, ring - 1, ring - 1));
            Icons.draw(g, icon, rx + ring / 2 - 10, ry + ring / 2 - 10, 20, accent);

            double x = rx + ring + 14;
            int room = (int) (w - x - 14);
            g.setFont(SMALL_CAPS);
            FontMetrics small = g.getFontMetrics();
            g.setColor(Theme.CHALK_FAINT);
            g.drawString(Text.fit(label, room, small::stringWidth), (float) x, (float) (h / 2.0 - 12));

            long now = value < 0 ? -1 : Math.round(value * progress);
            double base = h / 2.0 + 18;
            if (name == null) {
                g.setFont(Theme.display(800, 22f));
                FontMetrics big = g.getFontMetrics();
                g.setColor(Theme.CHALK);
                String text = now < 0 ? "-" : format.apply(now);
                g.drawString(Text.fit(text, room, big::stringWidth), (float) x, (float) base);
            } else {
                // the color dot, the name, and the number of wins after it
                double dot = 10;
                g.setColor(nameColor);
                g.fill(new Ellipse2D.Double(x, base - 8 - dot / 2, dot, dot));
                g.setColor(Theme.alpha(Color.WHITE, 0.5f));
                g.draw(new Ellipse2D.Double(x, base - 8 - dot / 2, dot, dot));
                double nx = x + dot + 8;
                String wins = format.apply(now);
                g.setFont(Theme.ui(600, 13f));
                FontMetrics wfm = g.getFontMetrics();
                g.setFont(Theme.display(800, 18f));
                FontMetrics big = g.getFontMetrics();
                if (big.stringWidth(name) + 8 + wfm.stringWidth(wins) > w - nx - 14) {
                    wins = count(now); // the name first: only the number when room is short
                }
                int winsW = wfm.stringWidth(wins);
                String shownName = Text.fit(name, (int) Math.max(20, w - nx - 14 - winsW - 8), big::stringWidth);
                g.setColor(Theme.CHALK);
                g.drawString(shownName, (float) nx, (float) base - 2);
                g.setFont(Theme.ui(600, 13f));
                g.setColor(Theme.CHALK_DIM);
                g.drawString(wins, (float) (nx + big.stringWidth(shownName) + 8), (float) base - 2);
            }
            g.dispose();
        }
    }

    /** How many games are shown, over the list, and the order on the right. */
    private static final class Line extends A11yComponent {
        private String text = "";

        Line() {
            super(AccessibleRole.LABEL);
            setOpaque(false);
            setFocusable(false);
        }

        void say(String text) {
            this.text = text;
            getAccessibleContext().setAccessibleName(text);
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(200, 26);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int h = getHeight();
            g.setFont(Theme.ui(600, 13.5f));
            FontMetrics fm = g.getFontMetrics();
            String order = "Newest first";
            int orderW = fm.stringWidth(order);
            g.setColor(Theme.CHALK);
            g.drawString(Text.fit(text, getWidth() - orderW - 40, fm::stringWidth), 2f, middle(fm, h / 2.0));
            g.setColor(Theme.CHALK_FAINT);
            g.drawString(order, getWidth() - 2 - orderW, middle(fm, h / 2.0));
            Icons.draw(g, Icon.ARROW, getWidth() - orderW - 22, h / 2.0 - 7, 14, Theme.CHALK_FAINT);
            g.dispose();
        }
    }

    /** The list in its scroll pane; the strips fade into the glass under its top and bottom edge. */
    private final class ListArea extends JPanel {
        ListArea() {
            super(new BorderLayout());
            setOpaque(false);
            add(scroll, BorderLayout.CENTER);
            scroll.getVerticalScrollBar().addAdjustmentListener(e -> repaint());
        }

        @Override
        protected void paintChildren(Graphics g0) {
            super.paintChildren(g0);
            JScrollBar bar = scroll.getVerticalScrollBar();
            int w = getWidth() - 12;
            int h = getHeight();
            Graphics2D g = (Graphics2D) g0.create();
            Color dark = new Color(27, 13, 7, 170);
            Color clear = new Color(27, 13, 7, 0);
            if (bar.getValue() > 0) {
                g.setPaint(new GradientPaint(0, 0, dark, 0, 22, clear));
                g.fillRect(0, 0, w, 22);
            }
            if (bar.getValue() < bar.getMaximum() - bar.getVisibleAmount()) {
                g.setPaint(new GradientPaint(0, h - 22, clear, 0, h, dark));
                g.fillRect(0, h - 22, w, 22);
            }
            g.dispose();
        }
    }

    /**
     * The games as strips of glass. It is one component as high as all the
     * strips together, but it only paints the strips inside the part that is
     * drawn, so the number of games does not change the cost of a frame.
     * Up and Down go from game to game; the screen reader hears each one.
     */
    private final class Strips extends A11yComponent implements Scrollable, Accessible {
        static final int ROW = 78;
        static final int GAP = 8;
        static final int STEP = ROW + GAP;
        /** Room between the strips and the scroll bar. */
        static final int RIGHT = 12;
        private int hover = -1;
        private int current = -1;
        private boolean focused;

        Strips() {
            super(AccessibleRole.LIST);
            setOpaque(false);
            setFocusable(true);
            getAccessibleContext().setAccessibleName("Games");
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { setHover(rowAt(e.getY())); }
                @Override public void mouseExited(MouseEvent e) { setHover(-1); }
                @Override public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    int row = rowAt(e.getY());
                    if (row >= 0) {
                        setCurrent(row);
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            // the wheel moves the list under the mouse, so the hover follows it
            addMouseWheelListener(e -> javax.swing.SwingUtilities.invokeLater(() -> {
                if (getMousePosition() != null) {
                    setHover(rowAt(getMousePosition().y));
                }
            }));
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) {
                    focused = true;
                    if (current < 0 && !shown.isEmpty()) {
                        current = Math.max(0, firstVisible());
                    }
                    repaintRow(current);
                    announce();
                }

                @Override public void focusLost(FocusEvent e) {
                    focused = false;
                    repaintRow(current);
                }
            });
            key("UP", () -> setCurrent(current - 1));
            key("DOWN", () -> setCurrent(current + 1));
            key("HOME", () -> setCurrent(0));
            key("END", () -> setCurrent(shown.size() - 1));
            // Esc on the list still goes back (the screen's key)
        }

        private void key(String stroke, Runnable action) {
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(stroke), stroke);
            getActionMap().put(stroke, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    action.run();
                }
            });
        }

        /** New games in the list: back to the top, nothing hovered. */
        void reset() {
            hover = -1;
            current = shown.isEmpty() ? -1 : 0;
            revalidate();
            repaint();
            announce();
        }

        private int firstVisible() {
            Rectangle r = getVisibleRect();
            return Math.min(shown.size() - 1, r.y / STEP);
        }

        int rowAt(int y) {
            if (shown.isEmpty() || y < 0) {
                return -1;
            }
            int i = y / STEP;
            return i < shown.size() && y - i * STEP < ROW ? i : -1;
        }

        Rectangle rowBounds(int i) {
            return new Rectangle(0, i * STEP, Math.max(0, getWidth() - RIGHT), ROW);
        }

        private void setHover(int i) {
            if (i != hover) {
                repaintRow(hover);
                hover = i;
                repaintRow(hover);
            }
        }

        private void setCurrent(int i) {
            if (shown.isEmpty()) {
                return;
            }
            int next = Math.max(0, Math.min(shown.size() - 1, i));
            if (next != current) {
                repaintRow(current);
                current = next;
                repaintRow(current);
            }
            Rectangle r = rowBounds(current);
            r.grow(0, GAP);
            scrollRectToVisible(r);
            announce();
        }

        private void announce() {
            AccessibleContext ac = getAccessibleContext();
            ac.setAccessibleDescription(current >= 0 && current < shown.size()
                    ? describe(shown.get(current)) : status.text);
        }

        private void repaintRow(int i) {
            if (i >= 0 && i < shown.size()) {
                Rectangle r = rowBounds(i);
                r.grow(3, 3);
                repaint(r);
            }
        }

        @Override
        public Dimension getPreferredSize() {
            int width = getParent() == null ? 600 : getParent().getWidth();
            if (shown.isEmpty()) {
                return new Dimension(width, 260);
            }
            return new Dimension(width, shown.size() * STEP - GAP);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(600, 400); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(60, visible.height - 60);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            // the empty picture stands in the middle of the room there is
            return shown.isEmpty();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            if (shown.isEmpty()) {
                paintEmpty(g);
                g.dispose();
                return;
            }
            Rectangle clip = g.getClipBounds();
            if (clip == null) {
                clip = new Rectangle(0, 0, getWidth(), getHeight());
            }
            int first = Math.max(0, clip.y / STEP);
            int last = Math.min(shown.size() - 1, (clip.y + clip.height) / STEP);
            for (int i = first; i <= last; i++) {
                Rectangle r = rowBounds(i);
                Graphics2D rg = (Graphics2D) g.create();
                rg.translate(r.x, r.y);
                paintStrip(rg, shown.get(i), r.width, r.height, i == hover, focused && i == current);
                rg.dispose();
            }
            g.dispose();
        }

        /** "No games yet": a die in a glass ring, with the four player colors around it. */
        private void paintEmpty(Graphics2D g) {
            int w = getWidth() - RIGHT;
            int h = getHeight();
            double cx = w / 2.0;
            double cy = Math.max(70, h / 2.0 - 40);
            double r = 46;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (r * 2.4), new float[]{0f, 1f},
                    new Color[]{Theme.alpha(Theme.GOLD, 0.12f), Theme.alpha(Theme.GOLD, 0f)}));
            g.fill(new Ellipse2D.Double(cx - r * 2.4, cy - r * 2.4, r * 4.8, r * 4.8));
            g.setColor(Theme.alpha(Color.WHITE, 0.06f));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            g.setColor(Theme.alpha(Color.WHITE, 0.16f));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            // a dashed orbit with the four pawns' colors on it
            g.setColor(Theme.alpha(Color.WHITE, 0.10f));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{3f, 5f}, 0f));
            double orbit = r + 22;
            g.draw(new Ellipse2D.Double(cx - orbit, cy - orbit, orbit * 2, orbit * 2));
            PlayerColor[] colors = PlayerColor.values();
            for (int i = 0; i < colors.length; i++) {
                double a = Math.toRadians(-130 + i * 72);
                double px = cx + Math.cos(a) * orbit;
                double py = cy + Math.sin(a) * orbit;
                Color c = Theme.player(colors[i]);
                g.setColor(Theme.alpha(c, 0.25f));
                g.fill(new Ellipse2D.Double(px - 11, py - 11, 22, 22));
                g.setColor(c);
                g.fill(new Ellipse2D.Double(px - 6, py - 6, 12, 12));
            }
            Icons.draw(g, Icon.DICE, cx - 22, cy - 22, 44, Theme.CHALK);

            boolean none = all.isEmpty();
            String title = none ? "No games yet, play one!"
                    : "No " + level.map(d -> d.displayName().toLowerCase(Locale.ROOT)).orElse("") + " games yet";
            String hint = none ? "Finish a game and it shows up here, with its podium."
                    : "Pick another level, or play one on " + level.map(Difficulty::displayName).orElse("") + ".";
            g.setFont(Theme.display(800, 19f));
            FontMetrics big = g.getFontMetrics();
            g.setColor(Theme.CHALK);
            double ty = cy + orbit + 40;
            g.drawString(title, (float) (cx - big.stringWidth(title) / 2.0), (float) ty);
            g.setFont(Theme.ui(500, 14.5f));
            FontMetrics small = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            g.drawString(hint, (float) (cx - small.stringWidth(hint) / 2.0), (float) (ty + 26));
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override public AccessibleRole getAccessibleRole() { return AccessibleRole.LIST; }
                    @Override public int getAccessibleChildrenCount() { return shown.size(); }
                    @Override public Accessible getAccessibleChild(int i) {
                        return i >= 0 && i < shown.size() ? new RowAccessible(i) : null;
                    }
                };
            }
            return accessibleContext;
        }

        /** One game for the screen reader; only made when it asks for it. */
        private final class RowAccessible extends AccessibleContext implements Accessible {
            private final int index;

            RowAccessible(int index) {
                this.index = index;
                setAccessibleName(describe(shown.get(index)));
                setAccessibleParent(Strips.this);
            }

            @Override public AccessibleContext getAccessibleContext() { return this; }
            @Override public AccessibleRole getAccessibleRole() { return AccessibleRole.LIST_ITEM; }
            @Override public AccessibleStateSet getAccessibleStateSet() {
                AccessibleStateSet set = new AccessibleStateSet();
                set.add(AccessibleState.VISIBLE);
                if (index == current) {
                    set.add(AccessibleState.SELECTED);
                }
                return set;
            }
            @Override public int getAccessibleIndexInParent() { return index; }
            @Override public int getAccessibleChildrenCount() { return 0; }
            @Override public Accessible getAccessibleChild(int i) { return null; }
            @Override public Locale getLocale() { return Locale.ENGLISH; }
        }
    }

    // ------------------------------------------------------------ one strip

    /**
     * One saved game on a strip of glass: when it ended, the level in its
     * color, how long it took, and the places as a podium, 1st with a crown.
     */
    private static void paintStrip(Graphics2D g, GameRecord r, int w, int h, boolean hover, boolean focus) {
        RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 20, 20);
        g.setColor(Theme.alpha(Color.WHITE, hover ? 0.095f : 0.045f));
        g.fill(shape);
        Color levelColor = levelColor(r.difficulty());
        g.setColor(focus ? Theme.alpha(Theme.CHALK, 0.8f) : Theme.alpha(Color.WHITE, hover ? 0.24f : 0.10f));
        g.setStroke(new BasicStroke(focus ? 1.6f : 1f));
        g.draw(shape);
        Graphics2D edge = (Graphics2D) g.create();
        edge.clip(shape);
        edge.setColor(levelColor);
        edge.fillRect(0, 0, 4, h);
        edge.dispose();

        double mid = h / 2.0;
        boolean narrow = w < 980;
        // when: the day big, the time and the game number under it
        double x = 22;
        g.setFont(Theme.ui(700, 15f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        g.drawString(DAY.format(r.endedAt()), (float) x, (float) (mid - 4));
        g.setFont(Theme.mono(600, 12f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK_FAINT);
        g.drawString(TIME.format(r.endedAt()) + "  \u00b7  #" + r.id(), (float) x, (float) (mid + 4 + fm.getAscent()));
        x += narrow ? 140 : 160;

        // the level badge in the level's color
        String levelName = r.difficulty().displayName().toUpperCase(Locale.ROOT);
        g.setFont(BADGE);
        fm = g.getFontMetrics();
        double badgeW = 72;
        RoundRectangle2D badge = new RoundRectangle2D.Double(x, mid - 12, badgeW, 24, 24, 24);
        g.setColor(Theme.alpha(levelColor, 0.20f));
        g.fill(badge);
        g.setColor(Theme.alpha(levelColor, 0.55f));
        g.setStroke(new BasicStroke(1f));
        g.draw(badge);
        g.setColor(Theme.mix(levelColor, Color.WHITE, 0.45f));
        g.drawString(levelName, (float) (x + (badgeW - fm.stringWidth(levelName)) / 2.0), middle(fm, mid));
        x += badgeW + 16;

        // the length, with a clock
        Icons.draw(g, Icon.CLOCK, x, mid - 8, 16, Theme.CHALK_DIM);
        g.setFont(Theme.mono(700, 14f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        String length = Theme.formatDuration(r.durationSeconds());
        g.drawString(length, (float) (x + 22), middle(fm, mid));
        x += 22 + fm.stringWidth("0:00:00") + 12;
        g.setColor(Theme.alpha(Color.WHITE, 0.10f));
        g.draw(new Line2D.Double(x, 16, x, h - 16));
        x += 16;

        // the podium: one chip per place
        int n = r.places().size();
        double gap = 8;
        double room = w - 14 - x;
        double chipW = Math.min(214, (room - gap * (n - 1)) / n);
        for (int i = 0; i < n; i++) {
            paintChip(g, r, i, x, mid, chipW);
            x += chipW + gap;
        }
    }

    /** One place: the medal with the place (a crown for 1st), the player's color, the name, and a robot for the computer. */
    private static void paintChip(Graphics2D g, GameRecord r, int i, double x, double mid, double chipW) {
        double chipH = 40;
        Color medal = MEDALS[i];
        Color color = placeColor(r, i);
        RoundRectangle2D chip = new RoundRectangle2D.Double(x, mid - chipH / 2, chipW, chipH, chipH, chipH);
        g.setColor(i == 0 ? Theme.alpha(medal, 0.14f) : Theme.alpha(Color.WHITE, 0.04f));
        g.fill(chip);
        g.setColor(i == 0 ? Theme.alpha(medal, 0.50f) : Theme.alpha(Color.WHITE, 0.10f));
        g.setStroke(new BasicStroke(1f));
        g.draw(chip);

        double m = 28;
        double mx = x + 6;
        double my = mid - m / 2;
        g.setColor(i == 3 ? Theme.alpha(medal, 0.6f) : medal);
        g.fill(new Ellipse2D.Double(mx, my, m, m));
        g.setColor(Theme.alpha(Color.WHITE, 0.35f));
        g.draw(new Ellipse2D.Double(mx + 0.5, my + 0.5, m - 1, m - 1));
        Color ink = new Color(0x1B1A12);
        if (i == 0) {
            Icons.draw(g, Icon.CROWN, mx + 6, my + 6, 16, ink);
        } else {
            g.setFont(Theme.display(800, 12f));
            FontMetrics fm = g.getFontMetrics();
            String place = String.valueOf(i + 1);
            g.setColor(i == 3 ? Theme.CHALK : ink);
            g.drawString(place, (float) (mx + (m - fm.stringWidth(place)) / 2.0), middle(fm, mid));
        }

        double x2 = mx + m + 9;
        if (chipW < 160) {
            // little room: the player's color goes around the medal, so the name keeps its room
            g.setColor(color);
            g.setStroke(new BasicStroke(2.2f));
            g.draw(new Ellipse2D.Double(mx - 1.5, my - 1.5, m + 3, m + 3));
            g.setStroke(new BasicStroke(1f));
            x2 -= 2;
        } else {
            double dot = 9;
            g.setColor(color);
            g.fill(new Ellipse2D.Double(x2, mid - dot / 2, dot, dot));
            x2 += dot + 7;
        }
        boolean computer = r.computers().get(i);
        double end = x + chipW - 12 - (computer ? 20 : 0);
        g.setFont(Theme.ui(i == 0 ? 700 : 600, 14f));
        FontMetrics fm = g.getFontMetrics();
        String name = Text.fit(r.places().get(i), (int) Math.max(0, end - x2), fm::stringWidth);
        g.setColor(i == 0 ? Theme.CHALK : Theme.alpha(Theme.CHALK, 0.88f));
        g.drawString(name, (float) x2, middle(fm, mid));
        if (computer) {
            // DB-2: this place was played by the computer
            Icons.draw(g, Icon.BOT, x2 + fm.stringWidth(name) + 6, mid - 8, 16, Theme.CHALK_DIM);
        }
    }
}
