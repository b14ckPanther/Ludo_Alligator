package View.screens;

import Model.Question;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Icons;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Locale;

/**
 * One question on a strip of glass: the level in its color, the topic,
 * the text and the right answer, with Edit and Delete on the right.
 */
final class QuestionRow extends JPanel {
    /** What a row asks its screen to do. */
    interface Actions {
        /** Opens the form for this question. */
        void edit(Question q);

        /** Deletes the question, after the second confirmation. */
        void delete(QuestionRow row, Question q);

        /** Why this question can't be deleted, or null when it can (A-QM-6). */
        String refusal(Question q);

        /** This row asks "Delete for good?" from now on. */
        void asks(QuestionRow row);

        /** This row doesn't ask any more. */
        void stopped(QuestionRow row);
    }

    private static Font badge() {
        return Theme.spaced(Theme.ui(800, 11f), 0.08f);
    }
    private static final int LEFT = 22;
    private static final int RIGHT = 14;
    private static final int TOP = 10;
    private static final int HEAD = 34;
    private static final int LINE = 22;
    private static final int BUTTON = 34;

    private final Question q;
    private final Actions actions;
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
            Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), QuestionRow.this);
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

    QuestionRow(Question q, Actions actions) {
        super(null);
        this.q = q;
        this.actions = actions;
        color = Theme.level(q.level());
        setOpaque(false);
        getAccessibleContext().setAccessibleName(Words.say(q.level().displayName() + " question") + ": " + q.text());
        edit.onClick(() -> actions.edit(q));
        remove.onClick(this::askAgain);
        yes.onClick(() -> actions.delete(this, q));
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
        b.getAccessibleContext().setAccessibleName(Words.say(name));
        b.setToolTipText(Words.say(name));
        return b;
    }

    /** The normal state: Edit and Delete. */
    void showDelete() {
        boolean hadFocus = yes.isFocusOwner() || keep.isFocusOwner();
        confirming = false;
        problem = null;
        actions.stopped(this);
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
        String refused = actions.refusal(q);
        if (refused != null) {
            showProblem(refused);
            return;
        }
        actions.asks(this);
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
            Component c = getComponent(i);
            int w = c == edit || c == remove ? BUTTON : c.getPreferredSize().width;
            x -= w;
            c.setBounds(x, TOP, w, BUTTON);
            x -= 8;
        }
        if (Words.rightToLeft()) {
            for (Component c : getComponents()) {
                c.setLocation(getWidth() - c.getX() - c.getWidth(), c.getY());
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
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
            Words.drawAsIs(g, line, LEFT, y + (LINE - fm.getHeight()) / 2f + fm.getAscent());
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
        g.setFont(badge());
        FontMetrics fm = g.getFontMetrics();
        double badgeW = Words.width(fm, level) + 20;
        RoundRectangle2D badge = new RoundRectangle2D.Double(LEFT, middle - 11, badgeW, 22, 22, 22);
        g.setColor(Theme.alpha(color, 0.20f));
        g.fill(badge);
        g.setColor(Theme.alpha(color, 0.55f));
        g.setStroke(new BasicStroke(1f));
        g.draw(badge);
        g.setColor(Theme.mix(color, Color.WHITE, 0.45f));
        Words.draw(g, level, (float) (LEFT + 10), (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));

        double x = LEFT + badgeW + 12;
        g.setFont(Theme.mono(700, 12.5f));
        fm = g.getFontMetrics();
        String id = "#" + q.id();
        g.setColor(Theme.CHALK_FAINT);
        Words.draw(g, id, (float) x, (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));
        x += Words.width(fm, id) + 10;

        int actionsLeft = getComponentCount() == 0 ? w - RIGHT : actionsStart(w);
        if (confirming) {
            g.setFont(Theme.ui(700, 14f));
            fm = g.getFontMetrics();
            String ask = "Delete #" + q.id() + " for good?";
            actionsLeft -= 14 + Words.width(fm, ask);
            g.setColor(Theme.CHALK);
            Words.draw(g, ask, actionsLeft, (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));
        }
        if (!q.topic().isBlank()) {
            g.setFont(Theme.ui(600, 13.5f));
            fm = g.getFontMetrics();
            g.setColor(Theme.CHALK_DIM);
            String topic = Text.fit(q.topic(), (int) Math.max(0, actionsLeft - 16 - x), fm::stringWidth);
            Words.drawAsIs(g, topic, (float) x, (float) (middle - fm.getHeight() / 2.0 + fm.getAscent()));
        }
    }

    /** Where the first button begins, counted from the side where the row starts. */
    private int actionsStart(int w) {
        Component first = getComponent(0);
        return Words.rightToLeft() ? w - first.getX() - first.getWidth() : first.getX();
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
        Words.draw(g, label, LEFT + 24, baseline);
        int x = LEFT + 24 + Words.width(fm, label) + 10;
        g.setFont(Theme.ui(800, 13f));
        String letter = String.valueOf(Question.letter(q.correctIndex()));
        g.setColor(Theme.SUCCESS);
        Words.draw(g, letter, x, baseline);
        x += Words.width(g.getFontMetrics(), letter) + 8;
        g.setFont(Theme.ui(500, 13.5f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK_DIM);
        Words.drawAsIs(g, Text.fit(q.correctAnswer(), Math.max(0, w - RIGHT - x), fm::stringWidth), x, baseline);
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
        Words.draw(g, Text.fit(Words.say(problem), Math.max(0, w - RIGHT - LEFT - 24), fm::stringWidth), LEFT + 24,
                y + (20 - fm.getHeight()) / 2f + fm.getAscent());
    }
}
