package View.screens;

import Model.Question;
import Model.QuestionException;
import Model.QuestionLevel;
import Model.QuestionRules;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.IconArea;
import View.ui.IconField;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FocusTraversalPolicy;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.HeadlessException;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Adds a new question or edits one from the bank (A-QM-3): level, topic,
 * text, the four answers and which one is right. The right answer is picked
 * with the round button in front of it.
 *
 * <p>An invalid question is not saved (A-QM-4): everything typed stays in
 * the form, the line at the bottom says what is wrong, and the field gets a
 * red border, a short shake and the focus.
 */
public final class QuestionEditorScreen extends NightScreen {
    private static final int CARD_W = 1040;
    private static final int PAD_X = 30;

    /** Saves the question; returns null when it was saved, or why it wasn't. */
    public interface Saver {
        String save(Question question);
    }

    private final Question original;
    private final Saver saver;
    private final Segmented<QuestionLevel> level;
    private final IconField topic = IconField.text(Icon.HASH, "For example: Design patterns").named("Topic");
    private final IconArea text = new IconArea(Icon.QUESTION, "Type the question").named("Question text");
    private final List<IconField> answers = new ArrayList<>();
    private final List<Pick> picks = new ArrayList<>();
    private final Note error = new Note(Theme.ui(600, 14f), 300).left();
    private final GameButton save;
    private final GameButton cancel;
    /** Index of the answer that is marked as the right one. */
    private int correct;

    /**
     * @param question the question to edit, or null for a new one
     * @param onSave   saves it to the bank
     * @param onBack   goes back to the question list
     */
    public QuestionEditorScreen(Question question, Saver onSave, Runnable onBack) {
        super("Back", Icon.BACK, onBack, true);
        this.original = question;
        this.saver = onSave;
        correct = question == null ? 0 : question.correctIndex();
        level = new Segmented<>(Arrays.asList(QuestionLevel.values()), QuestionLevel::displayName,
                question == null ? QuestionLevel.EASY : question.level());
        level.accent(Theme::level);
        level.getAccessibleContext().setAccessibleName(Words.say("Level"));
        save = new GameButton(original == null ? "Add question" : "Save changes", Icon.CHECK,
                GameButton.Variant.PRIMARY).size(48, 15f).onClick(this::submit);
        cancel = new GameButton("Cancel", GameButton.Variant.GHOST).size(48, 15f).onClick(this::goBack);

        setHeading(original == null ? "New question" : "Edit question #" + original.id(),
                original == null ? "It joins the bank as soon as you add it."
                        : "The game uses the new version from the next question it draws.");
        setHint(Icon.EDIT, original == null
                ? "Write the question and its four answers, then mark the right one."
                : "Change any field. Nothing is saved until you press Save changes.");

        JPanel columns = new JPanel(new GridLayout(1, 2, 30, 0));
        columns.setOpaque(false);
        columns.add(questionColumn());
        columns.add(answersColumn());
        JPanel card = card();
        card.setLayout(new BorderLayout(0, 18));
        card.setBorder(BorderFactory.createEmptyBorder(24, PAD_X, 22, PAD_X));
        card.add(columns, BorderLayout.CENTER);
        card.add(footer(), BorderLayout.SOUTH);
        card.setFocusTraversalPolicyProvider(true);
        card.setFocusTraversalPolicy(new FormOrder());

        if (original != null) {
            fillIn();
        }
        followFields();
        markRight(correct, false);

        // Ctrl+S (Cmd+S on a Mac) saves from any field
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_S, menuKey()), "save");
        getActionMap().put("save", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                submit();
            }
        });
    }

    /** The question to edit goes into the fields. */
    private void fillIn() {
        topic.setText(original.topic());
        text.setText(original.text());
        for (int i = 0; i < Question.ANSWERS; i++) {
            answers.get(i).setText(original.answers().get(i));
        }
    }

    /** Typing in a field takes its red border away, and Enter goes to the next field. */
    private void followFields() {
        topic.onChange(() -> topic.setError(false));
        text.onChange(() -> text.setError(false));
        for (IconField answer : answers) {
            answer.onChange(() -> answer.setError(false));
        }
        topic.limit(QuestionRules.MAX_TOPIC, () -> full(topic, "The topic can have at most " + QuestionRules.MAX_TOPIC + " characters"));
        text.limit(QuestionRules.MAX_TEXT, () -> {
            text.setError(true);
            say("The question can have at most " + QuestionRules.MAX_TEXT + " characters");
        });
        for (int i = 0; i < answers.size(); i++) {
            IconField answer = answers.get(i);
            String name = "Answer " + Question.letter(i);
            answer.limit(QuestionRules.MAX_ANSWER, () -> full(answer, name + " can have at most " + QuestionRules.MAX_ANSWER + " characters"));
        }
        topic.onEnter(text::requestFocusInWindow);
        for (int i = 0; i < answers.size() - 1; i++) {
            answers.get(i).onEnter(answers.get(i + 1)::requestFocusInWindow);
        }
        answers.get(answers.size() - 1).onEnter(this::submit);
    }

    private void full(IconField field, String why) {
        field.setError(true);
        say(why);
    }

    private void say(String why) {
        error.say(Note.Kind.ERROR, why);
    }

    /** The key that goes with S to save: Cmd on a Mac, Ctrl elsewhere and where there is no screen to ask. */
    private static int menuKey() {
        try {
            return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        } catch (HeadlessException e) {
            return InputEvent.CTRL_DOWN_MASK;
        }
    }

    /** The left half of the form: level, topic and the question itself, which takes the height that is left. */
    private JComponent questionColumn() {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        part(top, label("Level"), 6);
        part(top, level, 14);
        part(top, label("Topic"), 3);
        part(top, topic, 11);
        part(top, label("Question"), 3);

        JPanel column = new JPanel(new BorderLayout());
        column.setOpaque(false);
        column.add(top, BorderLayout.NORTH);
        column.add(text, BorderLayout.CENTER);
        return column;
    }

    /** The right half: the four answers, each with the button that marks it as the right one. */
    private JComponent answersColumn() {
        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        part(column, label("Answers"), 3);
        for (int i = 0; i < Question.ANSWERS; i++) {
            IconField answer = IconField.plain("Answer " + Question.letter(i)).named("Answer " + Question.letter(i));
            answers.add(answer);
            Pick pick = new Pick(i);
            picks.add(pick);
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.add(pick, BorderLayout.WEST);
            row.add(answer, BorderLayout.CENTER);
            part(column, row, 6);
        }
        part(column, Text.label("Press the letter in front of the answer that is right.", Theme.ui(500, 13f),
                Theme.CHALK_DIM), 0);
        column.add(Box.createVerticalGlue());
        return column;
    }

    /** What is wrong on the left, Cancel and Save on the right, under a thin line. */
    private JComponent footer() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(Box.createHorizontalStrut(8));
        buttons.add(save);
        JPanel footer = new JPanel(new BorderLayout(16, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.LINE);
                g.fillRect(0, 0, getWidth(), 1);
            }
        };
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        footer.add(error, BorderLayout.CENTER);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    private static JComponent label(String text) {
        return Text.label(text, Theme.ui(700, 13f), Theme.CHALK_DIM);
    }

    /** Adds a row to a column; it takes the full width and keeps its own height. */
    private static void part(JPanel column, JComponent c, int gapAfter) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        column.add(c);
        if (gapAfter > 0) {
            column.add(Box.createVerticalStrut(gapAfter));
        }
    }

    /** Marks answer {@code index} as the right one: its button turns green and its field gets a green border. */
    private void markRight(int index, boolean byUser) {
        boolean moved = index != correct;
        correct = index;
        for (int i = 0; i < picks.size(); i++) {
            picks.get(i).turn(i == index);
            answers.get(i).setGood(i == index);
            answers.get(i).setTag(i == index ? "RIGHT ANSWER" : null);
        }
        if (byUser && moved) {
            Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1.2f);
        }
    }

    /** Builds the question from the fields and hands it to the saver. */
    private void submit() {
        List<String> typed = new ArrayList<>();
        for (IconField a : answers) {
            typed.add(a.text());
        }
        topic.setError(false);
        text.setError(false);
        for (IconField a : answers) {
            a.setError(false);
        }
        String problem;
        try {
            Question q = new Question(original == null ? 0 : original.id(), level.value(), topic.text(),
                    text.text(), typed, correct);
            problem = saver.save(q);
        } catch (QuestionException e) {
            problem = e.getMessage();
            markField(e);
        }
        if (problem != null) {
            error.say(Note.Kind.ERROR, problem);
            Sfx.get().play(Sfx.Sound.BLOCKED);
        }
    }

    /** Red border, a short shake and the focus on the field the problem is about; the typed text stays. */
    private void markField(QuestionException e) {
        switch (e.field()) {
            case LEVEL -> level.requestFocusInWindow();
            case TOPIC -> {
                topic.setError(true);
                topic.shake();
                topic.requestFocusInWindow();
            }
            case TEXT -> {
                text.setError(true);
                text.shake();
                text.requestFocusInWindow();
            }
            case ANSWER -> {
                IconField answer = answers.get(Math.max(0, e.answer()));
                answer.setError(true);
                answer.shake();
                answer.requestFocusInWindow();
            }
            case CORRECT -> picks.get(0).requestFocusInWindow();
        }
    }

    @Override
    protected Rectangle cardPlace(int w, int h) {
        return placeUnderHeader(w, h, CARD_W, card().getPreferredSize().height);
    }

    @Override
    public void onShow() {
        super.onShow();
        topic.requestFocusInWindow();
    }

    /**
     * The round button in front of an answer, with the answer's letter. The
     * four work like radio buttons: one of them is on, a click or Space
     * turns one on, and the arrow keys move from one to the next.
     */
    private final class Pick extends A11yComponent {
        private static final int SIDE = 38;
        private final int index;
        private boolean on;
        private double lit;
        private boolean hover;
        private boolean focused;
        private Anim.Tween tween;

        Pick(int index) {
            super(AccessibleRole.RADIO_BUTTON);
            this.index = index;
            setOpaque(false);
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(Words.say("Mark answer " + Question.letter(index) + " as the right one"));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        requestFocusInWindow();
                        markRight(index, true);
                    }
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { focused = false; repaint(); }
            });
            bind("SPACE", 0);
            bind("ENTER", 0);
            bind("UP", -1);
            bind("LEFT", -1);
            bind("DOWN", 1);
            bind("RIGHT", 1);
        }

        /** The key turns on this button (step 0) or the one before or after it, and moves the focus there. */
        private void bind(String key, int step) {
            getInputMap().put(KeyStroke.getKeyStroke(key), key);
            getActionMap().put(key, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    int next = Math.max(0, Math.min(picks.size() - 1, index + step));
                    markRight(next, true);
                    picks.get(next).requestFocusInWindow();
                }
            });
        }

        void turn(boolean nowOn) {
            getAccessibleContext().setAccessibleName(Words.say("Right answer: " + Question.letter(index)
                    + (nowOn ? ", selected" : ", not selected")));
            if (nowOn == on && lit == (nowOn ? 1 : 0)) {
                return;
            }
            on = nowOn;
            if (tween != null) {
                tween.cancel();
            }
            double from = lit;
            double to = nowOn ? 1 : 0;
            tween = Anim.run(220, nowOn ? Anim.Ease.OUT_BACK : Anim.Ease.OUT_CUBIC, t -> {
                lit = Anim.lerp(from, to, t);
                repaint();
            });
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(SIDE + 8, 54);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            double t = Anim.clamp01(lit);
            double grow = (lit - t) * 10; // a small bounce past its size when it turns on
            double cx = 4 + SIDE / 2.0;
            double cy = getHeight() / 2.0;
            double r = SIDE / 2.0 - 2 + grow;
            if (t > 0) {
                g.setColor(Theme.alpha(Theme.SUCCESS, (float) (0.20 * t)));
                g.fill(new Ellipse2D.Double(cx - r - 3, cy - r - 3, (r + 3) * 2, (r + 3) * 2));
            }
            Ellipse2D disc = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
            g.setColor(Theme.mix(new Color(13, 6, 2, hover ? 150 : 105), Theme.SUCCESS, (float) t));
            g.fill(disc);
            g.setStroke(new BasicStroke(focused ? 2f : 1.2f));
            g.setColor(focused ? Theme.alpha(Theme.CHALK, 0.9f)
                    : Theme.mix(hover ? Theme.alpha(Theme.CHALK, 0.6f) : Theme.LINE_STRONG, Theme.SUCCESS, (float) t));
            g.draw(disc);
            g.setFont(Theme.ui(800, 15f));
            FontMetrics fm = g.getFontMetrics();
            String letter = String.valueOf(Question.letter(index));
            g.setColor(Theme.mix(hover ? Theme.CHALK : Theme.CHALK_DIM, Theme.INK, (float) t));
            Words.draw(g, letter, (float) (cx - Words.width(fm, letter) / 2.0),
                    (float) (cy - fm.getHeight() / 2.0 + fm.getAscent()));
            g.dispose();
        }
    }

    /**
     * The order Tab goes through the form: level, topic, question, the four
     * answers, then the button of the right answer (one stop for all four,
     * like radio buttons), Cancel and Save.
     */
    private final class FormOrder extends FocusTraversalPolicy {
        private List<Component> order() {
            List<Component> order = new ArrayList<>(List.of(level, topic.input(), text.input()));
            for (IconField answer : answers) {
                order.add(answer.input());
            }
            order.add(picks.get(correct));
            order.add(cancel);
            order.add(save);
            return order;
        }

        private int indexOf(List<Component> order, Component c) {
            // any of the four round buttons stands where the one that is on stands
            return order.indexOf(c instanceof Pick ? picks.get(correct) : c);
        }

        @Override
        public Component getComponentAfter(Container root, Component c) {
            List<Component> order = order();
            int i = indexOf(order, c);
            // null after the last one: the focus leaves the card
            return i < 0 ? order.get(0) : i + 1 < order.size() ? order.get(i + 1) : null;
        }

        @Override
        public Component getComponentBefore(Container root, Component c) {
            List<Component> order = order();
            int i = indexOf(order, c);
            return i < 0 ? order.get(order.size() - 1) : i > 0 ? order.get(i - 1) : null;
        }

        @Override
        public Component getFirstComponent(Container root) {
            return order().get(0);
        }

        @Override
        public Component getLastComponent(Container root) {
            List<Component> order = order();
            return order.get(order.size() - 1);
        }

        @Override
        public Component getDefaultComponent(Container root) {
            return getFirstComponent(root);
        }
    }
}
