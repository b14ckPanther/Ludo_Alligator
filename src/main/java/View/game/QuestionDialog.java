package View.game;

import View.ui.OldLook;
import View.ui.Turned;
import Model.Player;
import Model.Question;
import Model.Trace;
import View.ui.DamascusCard;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Text;
import View.ui.Sfx;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Shape;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The question card shown over the board (P-QUE-3, P-QUE-4). It shows the
 * level, the question, answers A-D and a 45-second countdown. After the
 * answer it marks the right answer and waits for Continue.
 *
 * The screen opens it when the game reports a question (Observer), and the
 * answer goes back to the game through the controller.
 */
final class QuestionDialog extends JComponent {
    static final int SECONDS = 45;
    private static final int CARD_WIDTH = 620;

    private enum State { HIDDEN, ASKING, RESULT }

    /** What the card says about the question: it is not the same in every mode. */
    interface Wording {
        /** After the level, for example: 2 squares forward or back. */
        String stake(Question q);

        String whenRight(Question q);

        String whenWrong(Question q);
    }

    /** A normal game: the answer moves the piece. */
    private static final Wording SQUARES = new Wording() {
        private String squares(Question q) {
            int steps = q.level().steps();
            return steps + (steps == 1 ? " square" : " squares");
        }

        @Override
        public String stake(Question q) {
            return squares(q) + " forward or back";
        }

        @Override
        public String whenRight(Question q) {
            return "The piece moves forward up to " + squares(q) + ".";
        }

        @Override
        public String whenWrong(Question q) {
            return "The piece moves back up to " + squares(q) + ".";
        }
    };

    /** The card is always 620 px wide; its height follows the text in it. */
    private final JPanel card = new JPanel() {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(CARD_WIDTH, super.getPreferredSize().height);
        }
    };
    private final JLabel levelLabel = Text.label(" ", Theme.display(700, 15f), Theme.CHALK);
    private final JLabel playerLabel = Text.label(" ", Theme.ui(600, 13f), Theme.CHALK_DIM);
    private final Countdown countdown = new Countdown();
    private final JTextArea questionText = Text.typed(Text.wrapping(" ", Theme.display(800, 21f), Theme.CHALK, 548));
    private final List<AnswerRow> rows = new ArrayList<>();
    private final JLabel resultLabel = Text.label(" ", Theme.ui(700, 15f), Theme.CHALK);
    private final JTextArea resultDetail = Text.wrapping(" ", Theme.ui(500, 14f), Theme.CHALK_DIM, 548);
    private final GameButton continueButton = new GameButton("Continue", Icon.CHECK, GameButton.Variant.PRIMARY);
    private final Timer ticker;
    private long lastTick = -1;
    private final IntConsumer onAnswer;
    private final Wording wording;

    /** The wood of the card, kept as a picture; EDGE is the room round it for the shadow. */
    private static final int EDGE = 30;
    /** The card without its texts, and how wide the texts are. */
    private static final int AROUND = 290;
    private static final int TEXT_W = 548;
    private static final int ANSWER_W = 480;
    private static final float SMALLEST = 0.6f;
    private final StillFrame wood = new StillFrame();
    private String woodOf = "";
    private State state = State.HIDDEN;
    private Question question;
    private long deadline;
    private Runnable onContinue;
    private float shown;
    /** Time left when the game was paused, -1 if not paused. */
    private long pausedLeft = -1;
    /** True while a computer player answers: clicks and keys are ignored. */
    private boolean computerAnswers;

    /** @param onAnswer gets 0-3 for A-D, or -1 if the time ran out */
    QuestionDialog(IntConsumer onAnswer) {
        this(onAnswer, SQUARES);
    }

    QuestionDialog(IntConsumer onAnswer, Wording wording) {
        this.onAnswer = onAnswer;
        this.wording = wording;
        setOpaque(false);
        setVisible(false);
        setLayout(new GridBagLayout());
        // clicks outside the card must not reach the board under it
        addMouseListener(new MouseAdapter() { });
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { fitTexts(); }
        });

        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(50, 32, 48, 32));

        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        // a grid stretches both lines to the full width, so long text isn't cut
        JPanel names = new JPanel(new GridLayout(2, 1, 0, 4));
        names.setOpaque(false);
        names.add(levelLabel);
        names.add(playerLabel);
        head.add(names, BorderLayout.CENTER);
        head.add(countdown, BorderLayout.EAST);
        addPart(head, 14);
        addPart(questionText, 16);
        for (int i = 0; i < Question.ANSWERS; i++) {
            AnswerRow row = new AnswerRow(i);
            rows.add(row);
            addPart(row, 8);
        }
        card.add(Box.createVerticalStrut(6));
        addPart(resultLabel, 4);
        addPart(resultDetail, 14);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        continueButton.size(42, 15f);
        continueButton.onClick(this::pressContinue);
        buttons.add(continueButton);
        addPart(buttons, 0);
        add(card);

        Turned.round(card);
        ticker = new Timer(200, e -> tick());
    }

    /** Long texts get smaller letters, so the whole card with its Continue button fits in the window. */
    private void fitTexts() {
        if (question == null || getHeight() == 0) {
            return;
        }
        float size = 1;
        while (size > SMALLEST && heightWith(size) > getHeight()) {
            size -= 0.05f;
        }
        questionText.setFont(questionFont(size));
        for (AnswerRow row : rows) {
            row.text.setFont(answerFont(size));
        }
        revalidate();
    }

    /** How high the card is once the answer is shown, with the letters this much of their size. */
    private int heightWith(float size) {
        int high = AROUND + 4 * getFontMetrics(Theme.ui(500, 14f)).getHeight() + textHeight(question.text(), questionFont(size), TEXT_W);
        for (String answer : question.answers()) {
            high += textHeight(answer, answerFont(size), ANSWER_W) + 20;
        }
        return high;
    }

    private int textHeight(String text, Font font, int width) {
        FontMetrics fm = getFontMetrics(Words.fontFor(font, text));
        return Math.max(1, Text.wrap(text, width, 0, fm::stringWidth).size()) * fm.getHeight();
    }

    private static Font questionFont(float size) {
        return Theme.display(800, 21f * size);
    }

    private static Font answerFont(float size) {
        return Theme.ui(600, 15f * size);
    }

    private void addPart(JComponent part, int gapAfter) {
        part.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(part);
        if (gapAfter > 0) {
            card.add(Box.createVerticalStrut(gapAfter));
        }
    }

    boolean isAsking() {
        return state == State.ASKING;
    }

    boolean isShowingResult() {
        return state == State.RESULT;
    }

    /** Shows the question and starts the countdown. */
    void ask(Player player, Question q) {
        Trace.here();
        question = q;
        state = State.ASKING;
        computerAnswers = player.isComputer();
        Color level = BoardView.questionColor(q.level());
        levelLabel.setText(q.level().displayName() + " question: " + wording.stake(q));
        levelLabel.setForeground(level);
        playerLabel.setText(player.name() + (q.topic().isBlank() ? "" : ", topic: " + q.topic()));
        questionText.setText(q.text());
        for (AnswerRow row : rows) {
            row.reset(q.answers().get(row.index));
        }
        fitTexts();
        resultLabel.setVisible(false);
        resultDetail.setText(computerAnswers ? player.name() + " (computer) is thinking..."
                : "Click an answer or press 1-4 or A-D. No answer in time counts as wrong.");
        resultDetail.setForeground(Theme.CHALK_FAINT);
        continueButton.setVisible(false);
        deadline = System.currentTimeMillis() + SECONDS * 1000L;
        pausedLeft = -1;
        lastTick = -1;
        Sfx.get().play(Sfx.Sound.QUESTION);
        countdown.repaint();
        setVisible(true);
        revalidate();
        Anim.run(240, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) t;
            repaint();
        });
        ticker.start();
    }

    /** The player picked answer 0-3 (by click or key). Ignored once answered, and on a computer's question. */
    void choose(int index) {
        if (!computerAnswers) {
            pick(index);
        }
    }

    /** The answer a computer player gives. */
    void computerChoose(int index) {
        if (computerAnswers) {
            pick(index);
        }
    }

    private void pick(int index) {
        if (state != State.ASKING || index < 0 || index >= rows.size()) {
            return;
        }
        ticker.stop();
        state = State.RESULT;
        onAnswer.accept(index);
    }

    private void tick() {
        countdown.repaint();
        long left = secondsLeft();
        if (state == State.ASKING && left <= 5 && left > 0 && left != lastTick) {
            lastTick = left;
            Sfx.get().play(Sfx.Sound.TICK); // the last five seconds
        }
        if (state == State.ASKING && secondsLeft() <= 0) {
            ticker.stop();
            state = State.RESULT;
            onAnswer.accept(-1);
        }
    }

    /** The game was paused: the countdown stops where it is (P-CTL-2). */
    void pause() {
        if (state == State.ASKING && pausedLeft < 0) {
            ticker.stop();
            pausedLeft = Math.max(0, deadline - System.currentTimeMillis());
        }
    }

    /** The game goes on: the countdown continues with the time that was left. */
    void resume() {
        if (pausedLeft >= 0) {
            deadline = System.currentTimeMillis() + pausedLeft;
            pausedLeft = -1;
            if (state == State.ASKING) {
                ticker.start();
            }
        }
    }

    private long now() {
        // while paused the countdown is frozen
        return pausedLeft >= 0 ? deadline - pausedLeft : System.currentTimeMillis();
    }

    long secondsLeft() {
        return Math.max(0, (deadline - now() + 999) / 1000);
    }

    /**
     * Shows if the answer was right and which answer is correct (P-QUE-4).
     * {@code after} runs when the player presses Continue.
     */
    void showResult(Question q, int chosen, boolean correct, Runnable after) {
        ticker.stop();
        state = State.RESULT;
        onContinue = after;
        for (AnswerRow row : rows) {
            row.mark(row.index == q.correctIndex(), row.index == chosen);
        }
        Sfx.get().play(correct ? Sfx.Sound.CORRECT : Sfx.Sound.WRONG);
        if (correct) {
            resultLabel.setText("Right answer!");
            resultLabel.setForeground(Theme.SUCCESS);
            resultDetail.setText(wording.whenRight(q));
        } else {
            resultLabel.setText(chosen < 0 ? "Time is up." : "Wrong answer.");
            resultLabel.setForeground(Theme.DANGER);
            resultDetail.setText("The right answer is " + Question.letter(q.correctIndex()) + ": "
                    + q.correctAnswer() + ". " + wording.whenWrong(q));
        }
        resultLabel.setVisible(true);
        resultDetail.setForeground(Theme.CHALK_DIM);
        continueButton.setVisible(true);
        countdown.repaint();
        revalidate();
        repaint();
    }

    /** Closes the card after the result. Enter, Space or the button. */
    void pressContinue() {
        if (state != State.RESULT || onContinue == null) {
            return;
        }
        Runnable after = onContinue;
        onContinue = null;
        close();
        after.run();
    }

    void close() {
        ticker.stop();
        pausedLeft = -1;
        state = State.HIDDEN;
        question = null;
        setVisible(false);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        // dim the board, then draw the card background
        g.setColor(OldLook.or(new Color(3, 12, 14, (int) (150 * shown)), new Color(14, 7, 3, (int) (150 * shown))));
        g.fillRect(0, 0, getWidth(), getHeight());
        int x = card.getX();
        int y = card.getY() + (int) ((1 - shown) * 14);
        int w = card.getWidth();
        int h = card.getHeight();
        if (question != null && w > 0) {
            Color level = BoardView.questionColor(question.level());
            String now = w + "/" + h + "/" + level.getRGB();
            if (!now.equals(woodOf)) {
                wood.clear();
                woodOf = now;
            }
            g.translate(x - EDGE, y - EDGE);
            wood.paint(g, w + EDGE * 2, h + EDGE * 2, gw -> {
                Graphics2D gq = Theme.quality(gw);
                DamascusCard.paint(gq, EDGE, EDGE, w, h, level);
                gq.dispose();
            });
        }
        g.dispose();
    }

    /** Ring that empties over 45 seconds, with the seconds left in the middle. */
    private final class Countdown extends JComponent {
        /** The board behind the card moves, so the ring is painted in every frame: it is kept as a picture. */
        private final StillFrame still = new StillFrame();
        private String stillOf = "";

        Countdown() {
            setPreferredSize(new Dimension(58, 58));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            long left = state == State.ASKING ? secondsLeft() : 0;
            double part = state == State.ASKING
                    ? Math.max(0, deadline - now()) / (SECONDS * 1000.0) : 0;
            String now = left + "/" + Math.round(part * 160) + "/" + state;
            if (!now.equals(stillOf)) {
                still.clear();
                stillOf = now;
            }
            still.paint(g0, getWidth(), getHeight(), gs -> paintRing(gs, left, part));
        }

        private void paintRing(Graphics2D g0, long left, double part) {
            Graphics2D g = Theme.quality(g0);
            Color c = left <= 10 ? Theme.DANGER : Theme.CHALK;
            double d = 50;
            double x = (getWidth() - d) / 2;
            double y = (getHeight() - d) / 2;
            g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.LINE_STRONG);
            g.draw(new Ellipse2D.Double(x, y, d, d));
            g.setColor(c);
            g.draw(new Arc2D.Double(x, y, d, d, 90, 360 * part, Arc2D.OPEN));
            g.setFont(Theme.mono(700, 16f));
            FontMetrics fm = g.getFontMetrics();
            String s = state == State.ASKING ? String.valueOf(left) : "-";
            Words.draw(g, s, (float) (getWidth() - Words.width(fm, s)) / 2f,
                    (float) (getHeight() + fm.getAscent() - fm.getDescent()) / 2f);
            g.dispose();
        }
    }

    /** One answer: the letter in a circle and the text. Click it to answer. */
    private final class AnswerRow extends JPanel {
        final int index;
        private final JTextArea text = Text.typed(Text.wrapping(" ", Theme.ui(600, 15f), Theme.CHALK, 500));
        private boolean hover;
        private boolean right;
        private boolean picked;
        /** Kept as a picture for the same reason as the ring. */
        private final StillFrame still = new StillFrame();
        private String stillOf = "";

        AnswerRow(int index) {
            super(new BorderLayout());
            this.index = index;
            setOpaque(false);
            setBorder(Words.rightToLeft() ? BorderFactory.createEmptyBorder(10, 14, 10, 54)
                    : BorderFactory.createEmptyBorder(10, 54, 10, 14));
            add(text, BorderLayout.CENTER);
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { setHover(true); }
                @Override public void mouseExited(MouseEvent e) { setHover(false); }
                // the moment the button goes down: a click that slides a little is no mouseClicked for Swing
                @Override public void mousePressed(MouseEvent e) { choose(index); }
                @Override public void mouseClicked(MouseEvent e) { choose(index); }
            };
            addMouseListener(mouse);
            text.addMouseListener(mouse);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            text.setCursor(getCursor());
        }

        void reset(String answer) {
            text.setText(answer);
            right = false;
            picked = false;
            hover = false;
            repaint();
        }

        void mark(boolean isRight, boolean isPicked) {
            right = isRight;
            picked = isPicked;
            hover = false;
            repaint();
        }

        private void setHover(boolean on) {
            hover = on && state == State.ASKING;
            repaint();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            String now = state == State.RESULT ? "done/" + right + "/" + picked : "ask/" + hover;
            if (!now.equals(stillOf)) {
                still.clear();
                stillOf = now;
            }
            still.paint(g0, getWidth(), getHeight(), this::paintRow);
        }

        private void paintRow(Graphics2D g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            int w = getWidth();
            int h = getHeight();
            boolean done = state == State.RESULT;
            Color edge = Theme.alpha(DamascusCard.BRASS, hover && !done ? 0.95f : 0.45f);
            Color fill = hover && !done ? new Color(217, 164, 65, 46) : new Color(0, 0, 0, 84);
            if (done && right) {
                edge = Theme.SUCCESS;
                fill = Theme.alpha(Theme.SUCCESS, 0.16f);
            } else if (done && picked) {
                edge = Theme.DANGER;
                fill = Theme.alpha(Theme.DANGER, 0.16f);
            }
            Shape shape = DamascusCard.plate(0.5, 0.5, w - 1, h - 1, 9);
            g.setColor(fill);
            g.fill(shape);
            g.setColor(edge);
            g.setStroke(new BasicStroke(1.2f));
            g.draw(shape);

            double d = 28;
            double cx = 14;
            double cy = (h - d) / 2;
            g.setColor(done && (right || picked) ? edge : DamascusCard.BRASS);
            g.fill(DamascusCard.star(cx + d / 2, cy + d / 2, d * 0.6));
            g.setFont(Theme.display(800, 13f));
            FontMetrics fm = g.getFontMetrics();
            String letter = String.valueOf(Question.letter(index));
            g.setColor(Theme.INK);
            Words.draw(g, letter, (float) (cx + (d - Words.width(fm, letter)) / 2),
                    (float) (cy + (d + fm.getAscent() - fm.getDescent()) / 2));
            g.dispose();
        }
    }
}
