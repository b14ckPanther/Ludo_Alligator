package View.screens;

import Model.EncryptedQuestionRepository;
import Model.Question;
import Model.QuestionLevel;
import Model.QuestionSearch;
import View.MainFrame;
import View.Screen;
import View.ui.A11yComponent;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.Text;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The question bank in the admin area (A-QM-1, A-QM-2): every question with
 * its level, topic and text, the number of questions per level, a search
 * box for the text or topic, and a filter by level.
 *
 * <p>A question is deleted only after a second confirmation (A-QM-5): the
 * first click on Delete asks again inside the row, and only "Yes, delete"
 * removes it.
 */
public final class QuestionListScreen extends Screen {
    /** Deletes one question; returns null when it worked, or why it didn't. */
    public interface Deleter {
        String delete(int id);
    }

    private final List<Question> all;
    private final Deleter deleter;
    private final Consumer<Question> editor;
    private final JTextField search = Field.text("Search the text or topic");
    private final Segmented<Optional<QuestionLevel>> filter;
    private final JPanel list = new JPanel();
    private final JLabel shownLabel = Text.label(" ", Theme.ui(600, 13.5f), Theme.CHALK_DIM);
    private final List<Count> counts = new ArrayList<>();
    private String notice = "";

    /**
     * @param questions the whole bank, read through the admin session
     * @param onAdd     opens the form for a new question
     * @param onEdit    opens the form for one question
     * @param onDelete  deletes a question from the bank
     * @param onBack    goes back to the admin home
     */
    public QuestionListScreen(List<Question> questions, Runnable onAdd, Consumer<Question> onEdit,
                              Deleter onDelete, Runnable onBack) {
        this.editor = onEdit;
        this.all = new ArrayList<>(questions);
        this.deleter = onDelete;
        List<Optional<QuestionLevel>> options = new ArrayList<>();
        options.add(Optional.empty());
        for (QuestionLevel level : QuestionLevel.values()) {
            options.add(Optional.of(level));
        }
        filter = new Segmented<>(options, o -> o.map(QuestionLevel::displayName).orElse("All"), Optional.empty());

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 22, 48, 28, 48));
        root.add(top(onAdd, onBack), BorderLayout.NORTH);

        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel listWrap = new JPanel(new BorderLayout());
        listWrap.setOpaque(false);
        listWrap.add(list, BorderLayout.NORTH);
        root.add(Text.scroll(listWrap), BorderLayout.CENTER);
        add(root, BorderLayout.CENTER);
        refresh();
    }

    private JComponent top(Runnable onAdd, Runnable onBack) {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        backWrap.setOpaque(false);
        backWrap.add(new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack));
        header.add(backWrap, BorderLayout.WEST);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(Text.label("Question bank", Theme.display(900, 38f), Theme.CHALK));
        titles.add(Text.label("Every question the game can ask, by level.", Theme.ui(500, 16f), Theme.CHALK_DIM));
        header.add(titles, BorderLayout.CENTER);
        JPanel addWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
        addWrap.setOpaque(false);
        addWrap.add(new GameButton("New question", Icon.PLUS, GameButton.Variant.PRIMARY).size(44, 14f)
                .onClick(onAdd));
        header.add(addWrap, BorderLayout.EAST);
        addPart(top, header, 16);

        // number of questions per level (A-QM-1)
        JPanel countRow = new JPanel(new GridLayout(1, 4, 12, 0));
        countRow.setOpaque(false);
        counts.add(new Count("All questions", null, Theme.CHALK));
        for (QuestionLevel level : QuestionLevel.values()) {
            counts.add(new Count(level.displayName(), level, Theme.level(level)));
        }
        counts.forEach(countRow::add);
        countRow.setPreferredSize(new Dimension(10, 74));
        countRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 74));
        addPart(top, countRow, 16);

        // search and level filter (A-QM-2)
        JPanel tools = new JPanel(new BorderLayout(14, 0));
        tools.setOpaque(false);
        search.getAccessibleContext().setAccessibleName("Search questions");
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refresh(); }
            @Override public void removeUpdate(DocumentEvent e) { refresh(); }
            @Override public void changedUpdate(DocumentEvent e) { refresh(); }
        });
        tools.add(search, BorderLayout.CENTER);
        filter.setPreferredSize(new Dimension(380, 42));
        filter.getAccessibleContext().setAccessibleName("Filter by level");
        filter.accent(o -> o.map(Theme::level).orElse(Theme.CHALK));
        filter.onChange(o -> refresh());
        tools.add(filter, BorderLayout.EAST);
        tools.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        addPart(top, tools, 10);
        // full row width, so the count text is never cut when it gets longer
        shownLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, shownLabel.getPreferredSize().height));
        addPart(top, shownLabel, 0);
        return top;
    }

    private static void addPart(JPanel box, JComponent part, int gapAfter) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(part);
        if (gapAfter > 0) {
            box.add(Box.createVerticalStrut(gapAfter));
        }
    }

    /** Shows the questions that match the search text and the level filter. */
    private void refresh() {
        List<Question> shown = QuestionSearch.filter(all, filter.value(), search.getText());
        shownLabel.setText((shown.size() == all.size()
                ? "Showing all " + all.size() + " questions"
                : "Showing " + shown.size() + " of " + all.size() + " questions") + notice);
        for (Count count : counts) {
            count.update(all);
        }
        list.removeAll();
        if (shown.isEmpty()) {
            JLabel empty = Text.label("No question matches. Try other words or another level.",
                    Theme.ui(500, 16f), Theme.CHALK_DIM);
            empty.setBorder(BorderFactory.createEmptyBorder(30, 8, 0, 4));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(empty);
        }
        for (Question q : shown) {
            Row row = new Row(q);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(row);
            list.add(Box.createVerticalStrut(10));
        }
        list.revalidate();
        list.repaint();
    }

    /** Shows a short note next to the count, e.g. after a question was saved. */
    public QuestionListScreen withNotice(String text) {
        notice = "   ·   " + text;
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
        notice = "   ·   Question #" + q.id() + " deleted";
        refresh();
        notice = "";
    }

    @Override
    public void onShow() {
        search.requestFocusInWindow();
    }

    /** One number on top: all questions (level null), or the questions of one level. */
    private static final class Count extends A11yComponent {
        private final String label;
        private final QuestionLevel level;
        private final Color color;
        private int value;

        Count(String label, QuestionLevel level, Color color) {
            super(AccessibleRole.LABEL);
            this.label = label;
            this.level = level;
            this.color = color;
        }

        /** Counts again, after a delete. */
        void update(List<Question> questions) {
            value = (int) questions.stream().filter(q -> level == null || q.level() == level).count();
            getAccessibleContext().setAccessibleName(label + ": " + value);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 20, 20);
            g.setColor(new Color(6, 23, 27, 150));
            g.fill(shape);
            g.setColor(Theme.LINE);
            g.draw(shape);
            g.setColor(color);
            g.fill(new RoundRectangle2D.Double(0, 14, 5, getHeight() - 28, 4, 4));
            g.setFont(Theme.ui(600, 13f));
            g.setColor(Theme.CHALK_DIM);
            g.drawString(label, 20, 28);
            g.setFont(Theme.display(900, 24f));
            g.setColor(Theme.CHALK);
            g.drawString(String.valueOf(value), 20, 58);
            g.dispose();
        }
    }

    /** One question: level and topic, the text, and the right answer. */
    private final class Row extends JPanel {
        private final Color color;
        private final Question q;
        private final JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        private final JLabel note = Text.label(" ", Theme.ui(600, 13.5f), Theme.CHALK);
        private final JLabel problem = Text.label(" ", Theme.ui(600, 13.5f), Theme.DANGER);

        Row(Question q) {
            super(new BorderLayout(0, 6));
            this.q = q;
            color = Theme.level(q.level());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(14, 24, 14, 20));
            String topic = q.topic().isBlank() ? "" : "  ·  " + q.topic();
            JLabel head = Text.label("#" + q.id() + "  ·  " + q.level().displayName() + topic,
                    Theme.ui(700, 13.5f), color);
            add(head, BorderLayout.NORTH);
            add(Text.wrapping(q.text(), Theme.ui(600, 15.5f), Theme.CHALK, 2000), BorderLayout.CENTER);
            JPanel bottom = new JPanel(new BorderLayout(12, 0));
            bottom.setOpaque(false);
            bottom.add(Text.label("Right answer: " + Question.letter(q.correctIndex()) + "  " + q.correctAnswer(),
                    Theme.ui(500, 13.5f), Theme.CHALK_DIM), BorderLayout.WEST);
            actions.setOpaque(false);
            bottom.add(actions, BorderLayout.EAST);
            // why a delete was refused, on its own line so the text is never cut
            problem.setVisible(false);
            bottom.add(problem, BorderLayout.SOUTH);
            add(bottom, BorderLayout.SOUTH);
            // antialiased text can measure a little short, so leave room for the last letter
            note.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
            showDelete();
            getAccessibleContext().setAccessibleName(q.level().displayName() + " question: " + q.text());
        }

        /** The normal state: Edit and Delete. */
        private void showDelete() {
            problem.setVisible(false);
            actions.removeAll();
            actions.add(new GameButton("Edit", Icon.EDIT, GameButton.Variant.GHOST).size(34, 13f)
                    .onClick(() -> editor.accept(q)));
            actions.add(new GameButton("Delete", Icon.TRASH, GameButton.Variant.GHOST).size(34, 13f)
                    .onClick(this::askAgain));
            actions.revalidate();
            actions.repaint();
        }

        /** The second confirmation (A-QM-5), unless the delete would be refused anyway (A-QM-6). */
        private void askAgain() {
            String problem = EncryptedQuestionRepository.deleteProblem(all, q.id());
            if (problem != null) {
                showProblem(problem);
                return;
            }
            actions.removeAll();
            note.setText("Delete #" + q.id() + " for good?");
            actions.add(note);
            GameButton yes = new GameButton("Yes, delete", Icon.TRASH, GameButton.Variant.DANGER).size(34, 13f)
                    .onClick(() -> delete(this, q));
            actions.add(yes);
            actions.add(new GameButton("Keep it", GameButton.Variant.GHOST).size(34, 13f).onClick(this::showDelete));
            actions.revalidate();
            actions.repaint();
            yes.requestFocusInWindow();
        }

        /** The delete was refused: say why and go back to the Delete button. */
        void showProblem(String why) {
            showDelete();
            problem.setText(why);
            problem.setVisible(true);
            revalidate();
            repaint();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 20, 20);
            g.setColor(new Color(6, 23, 27, 140));
            g.fill(shape);
            g.setColor(Theme.LINE);
            g.draw(shape);
            g.setColor(color);
            g.fill(new RoundRectangle2D.Double(0, 14, 5, h - 28, 4, 4));
            g.dispose();
        }
    }
}
