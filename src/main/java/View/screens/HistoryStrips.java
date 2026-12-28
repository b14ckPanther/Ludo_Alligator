package View.screens;

import Model.Difficulty;
import Model.GameRecord;
import Model.PlayerColor;
import View.game.DamascusArt;
import View.ui.A11yComponent;
import View.ui.DamascusCard;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleStateSet;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The games as strips of glass. It is one component as high as all the
 * strips together, but it only paints the strips inside the part that is
 * drawn, so the number of games does not change the cost of a frame.
 * Up and Down go from game to game; the screen reader hears each one.
 */
final class HistoryStrips extends A11yComponent implements Scrollable, Accessible {
    static final int ROW = 78;
    static final int GAP = 8;
    static final int STEP = ROW + GAP;
    /** Room between the strips and the scroll bar. */
    static final int RIGHT = 12;
    private List<GameRecord> shown = List.of();
    /** No game was saved at all, on any level. */
    private boolean none = true;
    private Optional<Difficulty> level = Optional.empty();
    /** What the screen reader says when no game is chosen. */
    private String summary = "";
    private int hover = -1;
    private int current = -1;
    private boolean focused;

    HistoryStrips() {
        super(AccessibleRole.LIST);
        setOpaque(false);
        setFocusable(true);
        getAccessibleContext().setAccessibleName(Words.say("Games"));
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
        addMouseWheelListener(e -> SwingUtilities.invokeLater(() -> {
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

    /**
     * New games in the list: back to the top, nothing hovered.
     *
     * @param games   the games to show, newest first
     * @param none    true when no game was saved at all
     * @param level   the chosen level (empty = all)
     * @param summary how many games are shown, in words
     */
    void show(List<GameRecord> games, boolean none, Optional<Difficulty> level, String summary) {
        this.shown = games;
        this.none = none;
        this.level = level;
        this.summary = summary;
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
        ac.setAccessibleDescription(Words.say(current >= 0 && current < shown.size()
                ? HistoryScreen.describe(shown.get(current)) : summary));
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
            HistoryStrip.paint(rg, shown.get(i), r.width, r.height, i == hover, focused && i == current);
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
        // the four men wait round it for their first game
        double orbit = r + 34;
        g.setColor(Theme.alpha(DamascusCard.BRASS, 0.35f));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Ellipse2D.Double(cx - orbit, cy - orbit, orbit * 2, orbit * 2));
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            double a = Math.toRadians(-160 + i * 140 / 3.0);
            DamascusArt.medallion(g, colors[i], cx + Math.cos(a) * orbit, cy + Math.sin(a) * orbit, 23);
        }
        Icons.draw(g, Icon.DICE, cx - 22, cy - 22, 44, Theme.CHALK);

        String title = none ? "No games yet, play one!"
                : "No " + level.map(d -> d.displayName().toLowerCase(Locale.ROOT)).orElse("") + " games yet";
        String hint = none ? "Finish a game and it shows up here, with its podium."
                : "Pick another level, or play one on " + level.map(Difficulty::displayName).orElse("") + ".";
        g.setFont(Theme.display(800, 19f));
        FontMetrics big = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        double ty = cy + orbit + 40;
        Words.draw(g, title, (float) (cx - Words.width(big, title) / 2.0), (float) ty);
        g.setFont(Theme.ui(500, 14.5f));
        FontMetrics small = g.getFontMetrics();
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, hint, (float) (cx - Words.width(small, hint) / 2.0), (float) (ty + 26));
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
            setAccessibleName(Words.say(HistoryScreen.describe(shown.get(index))));
            setAccessibleParent(HistoryStrips.this);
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
