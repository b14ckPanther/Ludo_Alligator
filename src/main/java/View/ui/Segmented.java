package View.ui;

import javax.swing.KeyStroke;
import javax.swing.AbstractAction;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A row of options where exactly one is selected (like "2 players | 3 | 4").
 * Left and right arrow keys also change the selection.
 *
 * @param <T> type of the options
 */
public class Segmented<T> extends A11yComponent {
    private static final int ICON = 15;
    private static final int ICON_GAP = 6;
    private final List<T> options;
    private final Function<T, String> label;
    private final List<Consumer<T>> listeners = new ArrayList<>();
    private int selected;
    private double thumb;
    private boolean focused;
    private final Skin skin = new Skin();
    private Function<T, Color> accent = t -> Theme.CHALK;
    /** Optional small picture in front of each label, or null. */
    private Function<T, Icons.Icon> icons;

    public Segmented(List<T> options, Function<T, String> label, T initial) {
        super(javax.accessibility.AccessibleRole.PAGE_TAB_LIST);
        this.options = List.copyOf(options);
        this.label = label;
        this.selected = Math.max(0, options.indexOf(initial));
        this.thumb = selected;
        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                int i = (int) (Words.turned(e.getX(), getWidth() - 1) / (getWidth() / (double) options.size()));
                select(Math.max(0, Math.min(options.size() - 1, i)), true);
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { focused = true; repaint(); }
            @Override public void focusLost(FocusEvent e) { focused = false; repaint(); }
        });
        getInputMap().put(KeyStroke.getKeyStroke(Words.rightToLeft() ? "RIGHT" : "LEFT"), "prev");
        getInputMap().put(KeyStroke.getKeyStroke(Words.rightToLeft() ? "LEFT" : "RIGHT"), "next");
        getActionMap().put("prev", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { select(Math.max(0, selected - 1), true); }
        });
        getActionMap().put("next", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { select(Math.min(options.size() - 1, selected + 1), true); }
        });
    }

    public Segmented<T> accent(Function<T, Color> accent) {
        this.accent = accent;
        return this;
    }

    /** Shows an icon in front of every label (for example a person and a robot). */
    public Segmented<T> icons(Function<T, Icons.Icon> icons) {
        this.icons = icons;
        skin.clear();
        revalidate();
        repaint();
        return this;
    }

    public void onChange(Consumer<T> listener) { listeners.add(listener); }

    public T value() { return options.get(selected); }

    /** Chooses a value as if it was clicked. */
    public void choose(T value) { select(options.indexOf(value), true); }

    public void setValue(T value) { select(options.indexOf(value), false); }

    private void select(int index, boolean user) {
        if (index < 0 || index == selected) return;
        double from = thumb;
        selected = index;
        if (user) {
            Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1.2f);
        }
        Anim.run(240, Anim.Ease.OUT_BACK, t -> { thumb = Anim.lerp(from, index, t); repaint(); });
        for (Consumer<T> l : listeners) l.accept(options.get(index));
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(Theme.ui(600, 14f));
        int w = 0;
        for (T o : options) w = Math.max(w, Words.width(fm, label.apply(o)));
        return new Dimension((w + 36 + (icons == null ? 0 : ICON + ICON_GAP)) * options.size(), 42);
    }

    @Override
    public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 42); }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        if (thumb != selected) {
            paintAll(g); // the thumb moves
        } else {
            skin.paint(g, getWidth(), getHeight(), selected + "/" + focused + "/" + accent.apply(options.get(selected)),
                    this::paintAll);
        }
        g.dispose();
    }

    private void paintAll(Graphics2D g0) {
        Graphics2D g = (Graphics2D) g0.create();
        int w = getWidth();
        Words.turn(g, w);
        int h = getHeight();
        double seg = w / (double) options.size();
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(DamascusCard.plate(0, 0, w, h, 10));
        g.setColor(Theme.alpha(DamascusCard.BRASS, 0.5f));
        g.draw(DamascusCard.plate(0.5, 0.5, w - 1, h - 1, 10));
        Color acc = accent.apply(options.get(selected));
        if (acc.equals(Theme.CHALK) && !OldLook.on()) {
            acc = DamascusCard.BRASS; // no color of its own: brass, like the main buttons
        }
        g.setColor(acc);
        g.fill(DamascusCard.plate(thumb * seg + 3, 3, seg - 6, h - 6, 8));
        if (focused) {
            g.setColor(Theme.alpha(Theme.CHALK, 0.8f));
            g.setStroke(new BasicStroke(2f));
            g.draw(DamascusCard.plate(1, 1, w - 2, h - 2, 10));
        }
        Font font = Theme.ui(600, 14f);
        double room = seg - 14 - (icons == null ? 0 : ICON + ICON_GAP);
        for (T option : options) {
            font = Text.shrink(g, font, label.apply(option), room); // big letters in a small window
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < options.size(); i++) {
            String s = label.apply(options.get(i));
            boolean on = i == selected;
            Color ink = on ? (GameButton.luminance(acc) > 0.45 ? Theme.INK : Color.WHITE) : Theme.CHALK_DIM;
            double x = i * seg + (seg - Words.width(fm, s)) / 2;
            if (icons != null) {
                x += (ICON + ICON_GAP) / 2.0;
                Icons.draw(g, icons.apply(options.get(i)), x - ICON - ICON_GAP, (h - ICON) / 2.0, ICON, ink);
            }
            g.setColor(ink);
            Words.draw(g, s, (float) x, (float) ((h - fm.getHeight()) / 2.0 + fm.getAscent()));
        }
        g.dispose();
    }
}
