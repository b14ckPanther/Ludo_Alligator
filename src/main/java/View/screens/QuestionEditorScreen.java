package View.screens;

import Model.Question;
import Model.QuestionException;
import Model.QuestionLevel;
import View.MainFrame;
import View.Screen;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.Text;
import View.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Adds a new question or edits one from the bank (A-QM-3): level, topic,
 * text, the four answers and which one is right.
 *
 * <p>An invalid question is not saved (A-QM-4): everything typed stays in
 * the form, the error line says what is wrong and the field gets a red
 * border and the focus.
 */
public final class QuestionEditorScreen extends Screen {
    private static final int FORM_WIDTH = 760;

    /** Saves the question; returns null when it was saved, or why it wasn't. */
    public interface Saver {
        String save(Question question);
    }

    private final Question original;
    private final Saver saver;
    private final Segmented<QuestionLevel> level;
    private final JTextField topic = Field.text("For example: Design patterns");
    private final JTextArea text = Field.area("Type the question");
    private final List<JTextField> answers = new ArrayList<>();
    private final Segmented<Integer> correct;
    private final JLabel error = Text.label(" ", Theme.ui(600, 14f), Theme.DANGER);
    private final JPanel form = new JPanel();

    /**
     * @param question the question to edit, or null for a new one
     * @param onSave   saves it to the bank
     * @param onBack   goes back to the question list
     */
    public QuestionEditorScreen(Question question, Saver onSave, Runnable onBack) {
        this.original = question;
        this.saver = onSave;
        level = new Segmented<>(Arrays.asList(QuestionLevel.values()), QuestionLevel::displayName,
                question == null ? QuestionLevel.EASY : question.level());
        level.accent(Theme::level);
        correct = new Segmented<>(List.of(0, 1, 2, 3), i -> String.valueOf(Question.letter(i)),
                question == null ? 0 : question.correctIndex());
        correct.accent(i -> Theme.SUCCESS);

        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(MainFrame.titleBarInset() + 22, 48, 28, 48));
        root.add(header(onBack), BorderLayout.NORTH);

        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        buildForm();
        for (JTextComponent field : textFields()) {
            clearFlagWhenTyping(field);
        }
        topic.addActionListener(e -> text.requestFocusInWindow());
        for (int i = 0; i < answers.size() - 1; i++) {
            JTextField next = answers.get(i + 1);
            answers.get(i).addActionListener(e -> next.requestFocusInWindow());
        }
        answers.get(answers.size() - 1).addActionListener(e -> submit());
        // a fixed width, so long answers don't stretch the form
        form.setPreferredSize(new Dimension(FORM_WIDTH, form.getPreferredSize().height));
        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        center.setOpaque(false);
        center.add(form);
        root.add(Text.scroll(center), BorderLayout.CENTER);
        add(root, BorderLayout.CENTER);
    }

    private JComponent header(Runnable onBack) {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        backWrap.setOpaque(false);
        backWrap.add(new GameButton("Back", Icon.BACK, GameButton.Variant.GHOST).size(40, 14f).onClick(onBack));
        header.add(backWrap, BorderLayout.WEST);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(Text.label(original == null ? "New question" : "Edit question #" + original.id(),
                Theme.display(900, 38f), Theme.CHALK));
        titles.add(Text.label(original == null
                        ? "Write the question and its four answers, then mark the right one."
                        : "Change any field. The game uses the new version from the next question it draws.",
                Theme.ui(500, 16f), Theme.CHALK_DIM));
        header.add(titles, BorderLayout.CENTER);
        return header;
    }

    private void buildForm() {
        label("Level");
        level.getAccessibleContext().setAccessibleName("Level");
        part(left(level, 380), 18);

        label("Topic");
        topic.getAccessibleContext().setAccessibleName("Topic");
        part(topic, 18);

        label("Question");
        text.getAccessibleContext().setAccessibleName("Question text");
        text.setRows(3);
        // Tab moves on to the answers instead of typing a tab into the question
        text.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        text.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        text.setPreferredSize(new Dimension(FORM_WIDTH, 96));
        text.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        part(text, 18);

        label("Answers");
        for (int i = 0; i < Question.ANSWERS; i++) {
            JTextField answer = Field.text("Answer " + Question.letter(i));
            answer.getAccessibleContext().setAccessibleName("Answer " + Question.letter(i));
            answers.add(answer);
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(false);
            JLabel letter = Text.label(String.valueOf(Question.letter(i)), Theme.display(900, 18f), Theme.CHALK_DIM);
            letter.setPreferredSize(new Dimension(26, 10));
            row.add(letter, BorderLayout.WEST);
            row.add(answer, BorderLayout.CENTER);
            part(row, 10);
        }
        form.add(Box.createVerticalStrut(8));

        label("Right answer");
        correct.getAccessibleContext().setAccessibleName("Right answer");
        part(left(correct, 300), 14);

        part(error, 14);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(new GameButton(original == null ? "Add question" : "Save changes", Icon.CHECK,
                GameButton.Variant.PRIMARY).size(48, 15f).onClick(this::submit));
        part(buttons, 0);

        if (original != null) {
            topic.setText(original.topic());
            text.setText(original.text());
            for (int i = 0; i < Question.ANSWERS; i++) {
                answers.get(i).setText(original.answers().get(i));
            }
        }
    }

    private void label(String text) {
        part(Text.label(text, Theme.ui(700, 13f), Theme.CHALK_DIM), 6);
    }

    /** A choice of the given width on the left of its row (it would stretch to the full row otherwise). */
    private static JComponent left(JComponent choice, int width) {
        choice.setPreferredSize(new Dimension(width, 42));
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.add(choice);
        return row;
    }

    /** Adds a row to the form; rows without a fixed size take the full width. */
    private void part(JComponent c, int gapAfter) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (!c.isMaximumSizeSet()) {
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        }
        form.add(c);
        if (gapAfter > 0) {
            form.add(Box.createVerticalStrut(gapAfter));
        }
    }

    /** Builds the question from the fields and hands it to the saver. */
    private void submit() {
        List<String> typed = new ArrayList<>();
        for (JTextField a : answers) {
            typed.add(a.getText());
        }
        for (JTextComponent field : textFields()) {
            Field.flagError(field, false);
        }
        String problem;
        try {
            Question q = new Question(original == null ? 0 : original.id(), level.value(), topic.getText(),
                    text.getText(), typed, correct.value());
            problem = saver.save(q);
        } catch (QuestionException e) {
            problem = e.getMessage();
            markField(e);
        }
        if (problem != null) {
            error.setText(problem);
        }
    }

    /** Red border and focus on the field the problem is about; the typed text stays. */
    private void markField(QuestionException e) {
        JComponent field = switch (e.field()) {
            case LEVEL -> level;
            case TOPIC -> topic;
            case TEXT -> text;
            case ANSWER -> answers.get(Math.max(0, e.answer()));
            case CORRECT -> correct;
        };
        if (field instanceof JTextComponent t) {
            Field.flagError(t, true);
        }
        field.requestFocusInWindow();
    }

    private List<JTextComponent> textFields() {
        List<JTextComponent> all = new ArrayList<>(List.of(topic, text));
        all.addAll(answers);
        return all;
    }

    private static void clearFlagWhenTyping(JTextComponent field) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { Field.flagError(field, false); }
            @Override public void removeUpdate(DocumentEvent e) { Field.flagError(field, false); }
            @Override public void changedUpdate(DocumentEvent e) { }
        });
    }

    @Override
    public void onShow() {
        topic.requestFocusInWindow();
    }
}
