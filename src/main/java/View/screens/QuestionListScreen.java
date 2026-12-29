package View.screens;

import Model.QuestionRepository;
import Model.Question;
import Model.QuestionLevel;
import Model.QuestionSearch;
import View.ui.GameButton;
import View.ui.IconField;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.SmoothScroll;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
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
 * first click on Delete turns the row red and asks again inside it, and only
 * "Yes, delete" removes it. Esc keeps the question.
 */
public final class QuestionListScreen extends NightScreen {
    /** Deletes one question; returns null when it worked, or why it didn't. */
    public interface Deleter {
        String delete(int id);
    }

    private final List<Question> all;
    private final Deleter deleter;
    private final Consumer<Question> editor;
    private final IconField search = IconField.text(Icon.SEARCH, "Search the text or topic").named("Search questions").limit(60, () -> { });
    private final Segmented<Optional<QuestionLevel>> filter;
    private final QuestionRows list = new QuestionRows();
    private final JScrollPane scroll = Text.scroll(list);
    private final QuestionStatus status = new QuestionStatus();
    private final List<QuestionCount> counts = new ArrayList<>();
    private String notice = "";
    private final RowActions actions = new RowActions();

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
        card.add(new FadingList(scroll), BorderLayout.CENTER);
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
        counts.add(new QuestionCount("All questions", null, Theme.CHALK));
        for (QuestionLevel level : QuestionLevel.values()) {
            counts.add(new QuestionCount(level.displayName(), level, Theme.level(level)));
        }
        for (QuestionCount count : counts) {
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
        filter.getAccessibleContext().setAccessibleName(Words.say("Filter by level"));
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

    /** Back to the whole bank, ready for other words. */
    private void clearSearch() {
        filter.setValue(Optional.empty());
        search.clear();
        search.requestFocusInWindow();
    }

    /** Shows the questions that match the search text and the level filter. */
    private void refresh() {
        List<Question> shown = QuestionSearch.filter(all, filter.value(), search.text());
        status.say(shown.size() == all.size()
                ? "Showing all " + all.size() + " questions"
                : "Showing " + shown.size() + " of " + all.size() + " questions", notice);
        for (QuestionCount count : counts) {
            count.update(all);
        }
        actions.asking = null;
        list.removeAll();
        if (shown.isEmpty()) {
            list.add(new NoQuestions(this::clearSearch));
        }
        for (Question q : shown) {
            list.add(new QuestionRow(q, actions));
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

    /** Esc first takes back a "Delete for good?", and only goes back when no row is asking. */
    @Override
    protected void escape() {
        if (actions.asking != null) {
            actions.asking.showDelete();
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

    /** What the rows ask for; only one row asks "Delete for good?" at a time. */
    private final class RowActions implements QuestionRow.Actions {
        /** The row that is asking right now, if any. */
        private QuestionRow asking;

        @Override
        public void edit(Question q) {
            editor.accept(q);
        }

        @Override
        public void delete(QuestionRow row, Question q) {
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

        @Override
        public String refusal(Question q) {
            return QuestionRepository.deleteProblem(all, q.id());
        }

        @Override
        public void asks(QuestionRow row) {
            if (asking != null && asking != row) {
                asking.showDelete();
            }
            asking = row;
        }

        @Override
        public void stopped(QuestionRow row) {
            if (asking == row) {
                asking = null;
            }
        }
    }
}
