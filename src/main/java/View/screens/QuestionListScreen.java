package View.screens;

import java.awt.Shape;
import View.ui.DamascusCard;
import Model.QuestionRepository;
import Model.Question;
import Model.QuestionLevel;
import Model.QuestionSearch;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.IconField;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.SmoothScroll;
import View.ui.Text;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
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
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The question bank in the admin area (A-QM-1, A-QM-2): every question with
 * its level, topic and text, the number of questions per level, a search
 * box for the text or topic, and a filter by level.
 *
 * <p>A question is deleted only after a second confirmation (A-QM-5): the
 * first click on Delete turns the row red and asks again inside it, and only
 * "Yes, delete" removes it. Esc keeps the question.
 */
public final class QuestionListScreen extends NightScreen {
    /** Deletes one question; returns null when it worked, or why it didn't. */
    public interface Deleter {
        String delete(int id);
    }

    private static final Font BADGE = Theme.ui(800, 11f).deriveFont(Map.of(TextAttribute.TRACKING, 0.08f));

    private final List<Question> all;
    private final Deleter deleter;
    private final Consumer<Question> editor;
    private final IconField search = IconField.text(Icon.SEARCH, "Search the text or topic").named("Search questions");
    private final Segmented<Optional<QuestionLevel>> filter;
    private final RowList list = new RowList();
    private final JScrollPane scroll = Text.scroll(list);
    private final Status status = new Status();
    private final List<Count> counts = new ArrayList<>();
    private String notice = "";
    /** The row that is asking "Delete for good?" right now, if any. */
    private Row asking;

    /**
     * @param questions the whole bank, read through the admin session
     * @param onAdd     opens the form for a new question
     * @param onEdit    opens the form for one question
     * @param onDelete  deletes a question from the bank
     * @param onBack    goes back to the admin home
     */
    public QuestionListScreen(List<Question> questions, Runnable onAdd, Consumer<Question> onEdit,
                              Deleter onDelete, Runnable onBack) {
        super("Back", Icon.BACK, onBack, true);
        this.editor = onEdit;
        this.all = new ArrayList<>(questions);
        this.deleter = onDelete;
        List<Optional<QuestionLevel>> options = new ArrayList<>();
        options.add(Optional.empty());
        for (QuestionLevel level : QuestionLevel.values()) {
            options.add(Optional.of(level));
        }
        filter = new Segmented<>(options, o -> o.map(QuestionLevel::displayName).orElse("All"), Optional.empty());

        setHeading("Question bank", "Every question the game can ask, by level.");
        setCornerAction(new GameButton("New question", Icon.PLUS, GameButton.Variant.PRIMARY).size(44, 14f)
                .onClick(onAdd));

        JPanel card = card();
        card.setLayout(new BorderLayout(0, 12));
        card.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 10));
        card.add(top(), BorderLayout.NORTH);
        card.add(new ListArea(), BorderLayout.CENTER);
        SmoothScroll.install(scroll);

        // Page Up and Page Down move the list from anywhere on the screen
        bindPage("PAGE_UP", -1);
        bindPage("PAGE_DOWN", 1);
        refresh();
    }

    private JComponent top() {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        // number of questions per level (A-QM-1)
        JPanel countRow = new JPanel(new BorderLayout(12, 0));
        countRow.setOpaque(false);
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        chips.setOpaque(false);
        counts.add(new Count("All questions", null, Theme.CHALK));
        for (QuestionLevel level : QuestionLevel.values()) {
            counts.add(new Count(level.displayName(), level, Theme.level(level)));
        }
        for (Count count : counts) {
            chips.add(count);
            chips.add(Box.createHorizontalStrut(8));
        }
        countRow.add(chips, BorderLayout.WEST);
        countRow.add(status, BorderLayout.CENTER);
        addPart(top, countRow, 12);

        // search and level filter (A-QM-2)
        JPanel tools = new JPanel(new BorderLayout(12, 0));
        tools.setOpaque(false);
        search.onChange(this::search);
        tools.add(search, BorderLayout.CENTER);
        filter.setPreferredSize(new Dimension(380, 42));
        filter.getAccessibleContext().setAccessibleName("Filter by level");
        filter.accent(o -> o.map(Theme::level).orElse(Theme.CHALK));
        filter.onChange(o -> search());
        JPanel filterWrap = new JPanel(new GridBagLayout());
        filterWrap.setOpaque(false);
        filterWrap.add(filter);
        tools.add(filterWrap, BorderLayout.EAST);
        addPart(top, tools, 0);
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

    /** New search words or another level: the list starts from its top again. */
    private void search() {
        refresh();
        scroll.getVerticalScrollBar().setValue(0);
    }

    /** Shows the questions that match the search text and the level filter. */
    private void refresh() {
        List<Question> shown = QuestionSearch.filter(all, filter.value(), search.text());
        status.say(shown.size() == all.size()
                ? "Showing all " + all.size() + " questions"
                : "Showing " + shown.size() + " of " + all.size() + " questions", notice);
        for (Count count : counts) {
            count.update(all);
        }
        asking = null;
        list.removeAll();
        if (shown.isEmpty()) {
            list.add(new Empty());
        }
        for (Question q : shown) {
            list.add(new Row(q));
        }
        list.revalidate();
        list.repaint();
    }

    /** Shows a short note next to the count, e.g. after a question was saved. */
    public QuestionListScreen withNotice(String text) {
        notice = "   \u00b7   " + text;
        refresh();
        notice = "";
        return this;
    }

    /** Called by a row after the second confirmation. */
    private void delete(Row row, Question q) {
        String problem = deleter.delete(q.id());
        if (problem != null) {
            row.showProblem(problem);
            return;
        }
        all.removeIf(x -> x.id() == q.id());
        notice = "   \u00b7   Question #" + q.id() + " deleted";
        refresh();
        notice = "";
    }

    /** Esc first takes back a "Delete for good?", and only goes back when no row is asking. */
    @Override
    protected void escape() {
        if (asking != null) {
            asking.showDelete();
        } else {
            super.escape();
        }
    }

    @Override
    protected Rectangle cardPlace(int w, int h) {
        return placeUnderHeader(w, h, Integer.MAX_VALUE, 0);
    }

    @Override
    public void onShow() {
        super.onShow();
        search.requestFocusInWindow();
    }

    /** One number on top: all questions (level null), or the questions of one level. */
    private static final class Count extends A11yComponent {
        private static final int HEIGHT = 34;
        private final String label;
        private final QuestionLevel level;
        private final Color color;
        private int value;

        Count(String label, QuestionLevel level, Color color) {
            super(AccessibleRole.LABEL);
            this.label = label;
            this.level = level;
            this.color = color;
            setOpaque(false);
            setFocusable(false);
        }

        /** Counts again, after a delete. */
        void update(List<Question> questions) {
            int before = value;
            value = (int) questions.stream().filter(q -> level == null || q.level() == level).count();
            getAccessibleContext().setAccessibleName(label + ": " + value);
            if (String.valueOf(before).length() != String.valueOf(value).length()) {
                revalidate();
            }
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            int labelW = getFontMetrics(Theme.ui(600, 13f)).stringWidth(label);
            int valueW = getFontMetrics(Theme.display(700, 13f)).stringWidth(String.valueOf(value));
            return new Dimension(14 + 8 + 8 + labelW + 8 + valueW + 14, HEIGHT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            Shape pill = DamascusCard.plate(0.5, 0.5, w - 1, h - 1, 8);
            g.setColor(new Color(13, 6, 2, 100));
            g.fill(pill);
            g.setColor(Theme.alpha(DamascusCard.BRASS, 0.42f));
            g.draw(pill);
            g.setColor(color);
            g.fill(new Ellipse2D.Double(14, (h - 8) / 2.0, 8, 8));
            g.setFont(Theme.ui(600, 13f));
            FontMetrics fm = g.getFontMetrics();
            float baseline = (float) ((h - fm.getHeight()) / 2.0 + fm.getAscent());
            g.setColor(Theme.CHALK_DIM);
            g.drawString(label, 30f, baseline);
            int x = 30 + fm.stringWidth(label) + 8;
            g.setFont(Theme.display(700, 13f));
            FontMetrics big = g.getFontMetrics();
            g.setColor(Theme.CHALK);
            g.drawString(String.valueOf(value), (float) x, (float) ((h - big.getHeight()) / 2.0 + big.getAscent()));
            g.dispose();
        }
    }

    /** How many questions are shown, on the right of the counts, with a green note after a save or a delete. */
    private static final class Status extends A11yComponent {
        private String text = "";
        private String note = "";

        Status() {
            super(AccessibleRole.LABEL);
            setOpaque(false);
            setFocusable(false);
        }

        void say(String text, String note) {
            this.text = text;
            this.note = note;
            getAccessibleContext().setAccessibleName(text + note);
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(120, Count.HEIGHT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            g.setFont(Theme.ui(600, 13.5f));
            FontMetrics fm = g.getFontMetrics();
            float baseline = (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent());
            String all = Text.fit(text + note, getWidth() - 2, fm::stringWidth);
            int x = getWidth() - 2 - fm.stringWidth(all);
            String first = all.length() >= text.length() ? text : all;
            g.setColor(Theme.CHALK_DIM);
            g.drawString(first, x, baseline);
            if (all.length() > first.length()) {
                g.setColor(Theme.SUCCESS);
                g.drawString(all.substring(first.length()), x + fm.stringWidth(first), baseline);
            }
            g.dispose();
        }
    }

    /** The list in its scroll pane; the rows fade into the glass where they go under its top and bottom edge. */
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

    /** The rows under each other. A row is as wide as the list and as high as its text needs at that width. */
    private static final class RowList extends JPanel implements Scrollable {
        private static final int GAP = 8;
        /** Room between the rows and the scroll bar. */
        private static final int RIGHT = 12;

        RowList() {
            super(null);
            setOpaque(false);
        }

        private int heightOf(java.awt.Component c, int width) {
            return c instanceof Row row ? row.heightFor(width) : c.getPreferredSize().height;
        }

        @Override
        public void doLayout() {
            int width = Math.max(0, getWidth() - RIGHT);
            int y = 0;
            for (java.awt.Component c : getComponents()) {
                int h = heightOf(c, width);
                c.setBounds(0, y, width, h);
                y += h + GAP;
            }
        }

        @Override
        public Dimension getPreferredSize() {
            int width = getWidth() > 0 ? getWidth() : getParent() == null ? 600 : getParent().getWidth();
            int rowWidth = Math.max(0, width - RIGHT);
            int y = 0;
            for (java.awt.Component c : getComponents()) {
                y += heightOf(c, rowWidth) + GAP;
            }
            return new Dimension(width, Math.max(0, y - GAP));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(60, visible.height - 60);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Shown in place of the rows when no question matches the search. */
    private final class Empty extends JPanel {
        Empty() {
            super(null);
            setOpaque(false);
            getAccessibleContext().setAccessibleName("No question matches. Try other words or another level.");
            GameButton clear = new GameButton("Clear the search", Icon.CLOSE, GameButton.Variant.SECONDARY)
                    .size(38, 13.5f).onClick(() -> {
                        filter.setValue(Optional.empty());
                        search.clear();
                        search.requestFocusInWindow();
                    });
            add(clear);
        }

        @Override
        public void doLayout() {
            Dimension d = getComponent(0).getPreferredSize();
            getComponent(0).setBounds((getWidth() - d.width) / 2, 168, d.width, d.height);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(200, 230);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            double cx = getWidth() / 2.0;
            g.setColor(Theme.alpha(Color.WHITE, 0.06f));
            g.fill(new Ellipse2D.Double(cx - 34, 26, 68, 68));
            g.setColor(Theme.alpha(Color.WHITE, 0.12f));
            g.draw(new Ellipse2D.Double(cx - 34, 26, 68, 68));
            Icons.draw(g, Icon.SEARCH, cx - 14, 46, 28, Theme.CHALK_DIM);
            g.setFont(Theme.ui(700, 17f));
            g.setColor(Theme.CHALK);
            String title = "No question matches";
            g.drawString(title, (float) (cx - g.getFontMetrics().stringWidth(title) / 2.0), 124f);
            g.setFont(Theme.ui(500, 14.5f));
            g.setColor(Theme.CHALK_DIM);
            String hint = "Try other words or another level.";
            g.drawString(hint, (float) (cx - g.getFontMetrics().stringWidth(hint) / 2.0), 148f);
            g.dispose();
        }
    }

    /**
     * One question on a strip of glass: the level in its color, the topic,
     * the text and the right answer, with Edit and Delete on the right.
     */
    private final class Row extends JPanel {
        private static final int LEFT = 22;
        private static final int RIGHT = 14;
        private static final int TOP = 10;
        private static final int HEAD = 34;
        private static final int LINE = 22;
        private static final int BUTTON = 34;

        private final Question q;
        private final Color color;
        private final Font textFont = Theme.ui(600, 15.5f);
        private final GameButton edit = round(Icon.EDIT, "Edit");
        private final GameButton remove = round(Icon.TRASH, "Delete");
        private final GameButton yes = new GameButton("Yes, delete", Icon.TRASH, GameButton.Variant.DANGER).size(BUTTON, 13f);
        private final GameButton keep = new GameButton("Keep it", GameButton.Variant.SECONDARY).size(BUTTON, 13f);
        private final MouseAdapter pointer = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover(true); }

            @Override public void mouseExited(MouseEvent e) {
                // leaving a button of the row for the row itself is not leaving the row
                Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), Row.this);
                hover(contains(p));
            }
        };
        private boolean confirming;
        private String problem;
        private List<String> lines = List.of();
        private int wrappedFor = -1;
        private boolean hovered;
        private float glow;
        private Anim.Tween glowTween;

        Row(Question q) {
            super(null);
            this.q = q;
            color = Theme.level(q.level());
            setOpaque(false);
            getAccessibleContext().setAccessibleName(q.level().displayName() + " question: " + q.text());
            edit.onClick(() -> editor.accept(q));
            remove.onClick(this::askAgain);
            yes.onClick(() -> delete(this, q));
            keep.onClick(this::showDelete);
            addMouseListener(pointer);
            for (GameButton b : List.of(edit, remove, yes, keep)) {
                b.addMouseListener(pointer);
                // a button reached with Tab is scrolled into view with its row
                b.addFocusListener(new FocusAdapter() {
                    @Override public void focusGained(FocusEvent e) {
                        scrollRectToVisible(new Rectangle(0, -8, getWidth(), getHeight() + 16));
                    }
                });
            }
            add(edit);
            add(remove);
        }

        /** A round button with only an icon; its name is for the tooltip and the screen reader. */
        private static GameButton round(Icon icon, String name) {
            GameButton b = new GameButton("", icon, GameButton.Variant.SECONDARY).size(BUTTON, 13f);
            b.getAccessibleContext().setAccessibleName(name);
            b.setToolTipText(name);
            return b;
        }

        /** The normal state: Edit and Delete. */
        private void showDelete() {
            boolean hadFocus = yes.isFocusOwner() || keep.isFocusOwner();
            confirming = false;
            problem = null;
            if (asking == this) {
                asking = null;
            }
            removeAll();
            add(edit);
            add(remove);
            changed();
            if (hadFocus) {
                remove.requestFocusInWindow();
            }
        }

        /** The second confirmation (A-QM-5), unless the delete would be refused anyway (A-QM-6). */
        private void askAgain() {
            String refused = QuestionRepository.deleteProblem(all, q.id());
            if (refused != null) {
                showProblem(refused);
                return;
            }
            if (asking != null && asking != this) {
                asking.showDelete(); // only one row asks at a time
            }
            asking = this;
            confirming = true;
            problem = null;
            removeAll();
            add(yes);
            add(keep);
            changed();
            yes.requestFocusInWindow();
        }

        /** The delete was refused: say why and go back to the Delete button. */
        void showProblem(String why) {
            showDelete();
            problem = why;
            changed();
        }

        private void changed() {
            revalidate();
            repaint();
        }

        private void hover(boolean on) {
            if (on == hovered) {
                return;
            }
            hovered = on;
            if (glowTween != null) {
                glowTween.cancel();
            }
            float from = glow;
            float to = on ? 1 : 0;
            glowTween = Anim.run(140, Anim.Ease.OUT_CUBIC, t -> {
                glow = (float) Anim.lerp(from, to, t);
                repaint();
            });
        }

        private int textWidth(int width) {
            return Math.max(40, width - LEFT - RIGHT - 6);
        }

        private void wrap(int width) {
            if (width != wrappedFor) {
                wrappedFor = width;
                FontMetrics fm = getFontMetrics(textFont);
                lines = Text.wrap(q.text(), textWidth(width), 0, fm::stringWidth);
            }
        }

        /** The height the row needs when it is this wide: the text can take one line or more. */
        int heightFor(int width) {
            wrap(width);
            return TOP + HEAD + Math.max(1, lines.size()) * LINE + 6 + 20 + (problem == null ? 0 : 26) + 12;
        }

        @Override
        public Dimension getPreferredSize() {
            int width = getWidth() > 0 ? getWidth() : 600;
            return new Dimension(width, heightFor(width));
        }

        @Override
        public void doLayout() {
            int x = getWidth() - RIGHT;
            // from the right edge to the left: the last button added is the one at the edge
            for (int i = getComponentCount() - 1; i >= 0; i--) {
                java.awt.Component c = getComponent(i);
                int w = c == edit || c == remove ? BUTTON : c.getPreferredSize().width;
                x -= w;
                c.setBounds(x, TOP, w, BUTTON);
                x -= 8;
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            wrap(w);
            Shape shape = DamascusCard.plate(0.5, 0.5, w - 1, h - 1, 10);
            if (confirming) {
                g.setColor(Theme.alpha(Theme.DANGER, 0.13f));
                g.fill(shape);
                g.setColor(Theme.alpha(Theme.DANGER, 0.60f));
            } else {
                g.setColor(Theme.alpha(Color.WHITE, 0.045f + glow * 0.045f));
                g.fill(shape);
                g.setColor(Theme.alpha(DamascusCard.BRASS, Math.min(1f, 3 * (0.10f + glow * 0.14f))));
            }
            g.draw(shape);
            // the level's color down the left edge
            Graphics2D edge = (Graphics2D) g.create();
            edge.clip(shape);
            edge.setColor(confirming ? Theme.DANGER : color);
            edge.fillRect(0, 0, 4, h);
            edge.dispose();

            paintHead(g, w);
            g.setFont(textFont);
            g.setColor(Theme.CHALK);
            FontMetrics fm = g.getFontMetrics();
            int y = TOP + HEAD;
            for (String line : lines) {
                g.drawString(line, LEFT, y + (LINE - fm.getHeight()) / 2f + fm.getAscent());
                y += LINE;
            }
            y = TOP + HEAD + Math.max(1, lines.size()) * LINE + 6;
            paintAnswer(g, y, w);
            if (problem != null) {
                paintProblem(g, y + 26, w);
            }
            g.dispose();
        }

        /** The level badge, the number and the topic; while the row asks, also the question on the right. */
        private void paintHead(Graphics2D g, int w) {
            double middle = TOP + BUTTON / 2.0;
            String level = q.level().displayName().toUpperCase(Locale.ROOT);
            g.setFont(BADGE);
            FontMetrics fm = g.getFontMetrics();
            double badgeW = fm.stringWidth(level) + 20;
            RoundRectangle2D badge = new RoundRectangle2D.Double(LEFT, middle - 11, badgeW, 22, 22, 22);
            g.setColor(Theme.alpha(color, 0.20f));
            g.fill(badge);
            g.setColor(Theme.alpha(color, 0.55f));
            g.setStroke(new BasicStroke(1f));
            g.draw(badge);
            g.setColor(Theme.mix(color, Color.WHITE, 0.45f));
            g.drawString(level, (float) (LEFT + 10), (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));

            double x = LEFT + badgeW + 12;
            g.setFont(Theme.mono(700, 12.5f));
            fm = g.getFontMetrics();
            String id = "#" + q.id();
            g.setColor(Theme.CHALK_FAINT);
            g.drawString(id, (float) x, (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));
            x += fm.stringWidth(id) + 10;

            int actionsLeft = getComponentCount() == 0 ? w - RIGHT : getComponent(0).getX();
            if (confirming) {
                g.setFont(Theme.ui(700, 14f));
                fm = g.getFontMetrics();
                String ask = "Delete #" + q.id() + " for good?";
                actionsLeft -= 14 + fm.stringWidth(ask);
                g.setColor(Theme.CHALK);
                g.drawString(ask, actionsLeft, (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));
            }
            if (!q.topic().isBlank()) {
                g.setFont(Theme.ui(600, 13.5f));
                fm = g.getFontMetrics();
                g.setColor(Theme.CHALK_DIM);
                String topic = Text.fit(q.topic(), (int) Math.max(0, actionsLeft - 16 - x), fm::stringWidth);
                g.drawString(topic, (float) x, (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));
            }
        }

        /** The right answer: a green tick, its letter and the answer. */
        private void paintAnswer(Graphics2D g, int y, int w) {
            g.setColor(Theme.alpha(Theme.SUCCESS, 0.18f));
            g.fill(new Ellipse2D.Double(LEFT, y + 2, 16, 16));
            Icons.draw(g, Icon.CHECK, LEFT + 3, y + 5, 10, Theme.SUCCESS);
            g.setFont(Theme.ui(600, 13f));
            FontMetrics fm = g.getFontMetrics();
            float baseline = y + (20 - fm.getHeight()) / 2f + fm.getAscent();
            String label = "Right answer";
            g.setColor(Theme.CHALK_FAINT);
            g.drawString(label, LEFT + 24, baseline);
            int x = LEFT + 24 + fm.stringWidth(label) + 10;
            g.setFont(Theme.ui(800, 13f));
            String letter = String.valueOf(Question.letter(q.correctIndex()));
            g.setColor(Theme.SUCCESS);
            g.drawString(letter, x, baseline);
            x += g.getFontMetrics().stringWidth(letter) + 8;
            g.setFont(Theme.ui(500, 13.5f));
            fm = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            g.drawString(Text.fit(q.correctAnswer(), Math.max(0, w - RIGHT - x), fm::stringWidth), x, baseline);
        }

        /** Why a delete was refused, on its own line so the text is never cut. */
        private void paintProblem(Graphics2D g, int y, int w) {
            g.setColor(Theme.alpha(Theme.DANGER, 0.18f));
            g.fill(new Ellipse2D.Double(LEFT, y + 1.5, 17, 17));
            g.setColor(Theme.DANGER);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(LEFT + 8.5, y + 5.9, LEFT + 8.5, y + 10.9));
            g.fill(new Ellipse2D.Double(LEFT + 7.3, y + 13.1, 2.4, 2.4));
            g.setFont(Theme.ui(600, 13.5f));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(Text.fit(problem, Math.max(0, w - RIGHT - LEFT - 24), fm::stringWidth), LEFT + 24,
                    y + (20 - fm.getHeight()) / 2f + fm.getAscent());
        }
    }
}
