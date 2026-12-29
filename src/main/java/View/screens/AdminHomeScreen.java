package View.screens;

import java.awt.Shape;
import View.ui.DamascusCard;
import Model.QuestionLevel;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.LockEmblem;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalTime;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * First screen after the admin signs in: how many questions the bank has
 * per level (A-QM-1) and how it stands against the smallest bank allowed
 * (A-QM-6), the way to the question bank and to a new password, and Sign out.
 *
 * <p>The line under the card counts down the time until the session ends
 * without activity (A-AUT-4). The Q key opens the question bank.
 */
public final class AdminHomeScreen extends NightScreen {
    private static final int CARD_W = 640;
    private static final int PAD_X = 34;
    private static final int ROW_W = CARD_W - 2 * PAD_X;

    private final BankStatus bank;
    private final LongSupplier sessionMillisLeft;
    private final HintPill sessionHint;
    private final Timer clock = new Timer(1000, e -> showSessionTime());
    private final JPanel body = new JPanel();
    /** How far the bars have grown since the screen opened, 0 to 1. */
    private double grown = 1;

    /**
     * @param counts            the number of questions of every level
     * @param sessionMillisLeft how long the session still lasts without activity, in milliseconds
     */
    public AdminHomeScreen(String username, Map<QuestionLevel, Integer> counts, LongSupplier sessionMillisLeft,
                           Runnable onQuestions, Runnable onChangePassword, Runnable onSignOut) {
        super("Sign out", Icon.LOGOUT, onSignOut, false);
        this.bank = BankStatus.of(counts);
        this.sessionMillisLeft = sessionMillisLeft;
        setEmblem(new LockEmblem(LockEmblem.Glyph.KEY), false);
        sessionHint = setHint(Icon.CLOCK, "You are signed out after ", "10:00", " without a click or a key press.");
        showSessionTime();

        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel heading = Text.label("Admin area", Theme.display(900, 25f), Theme.CHALK);
        heading.setBorder(BorderFactory.createEmptyBorder());
        heading.setHorizontalAlignment(SwingConstants.CENTER);
        addRow(heading);
        addGap(8);
        Note sub = new Note(Theme.ui(500, 15f), ROW_W);
        sub.say(Note.Kind.PLAIN, greeting(LocalTime.now().getHour()) + ". You are signed in as " + username + ".");
        addRow(sub);
        addGap(20);

        addRow(levelTiles());
        addGap(10);
        addRow(new BankBar());
        addGap(18);

        ActionCard questions = new ActionCard("Questions", "Add, edit or delete", Icon.QUESTION, true);
        questions.onClick(onQuestions);
        questions.setToolTipText(Words.say("Open the question bank (Q)"));
        ActionCard password = new ActionCard("Change password", "Choose a new one", Icon.KEY, false);
        password.onClick(onChangePassword);
        JPanel actions = new JPanel(new GridLayout(1, 2, 12, 0));
        actions.setOpaque(false);
        actions.add(questions);
        actions.add(password);
        addRow(actions);
        addGap(12);
        addRow(new GameButton("Sign out", Icon.LOGOUT, GameButton.Variant.SECONDARY).size(44, 14f).onClick(onSignOut));

        card().setBorder(BorderFactory.createEmptyBorder(EMBLEM_ABOVE + 6, PAD_X, 28, PAD_X));
        card().add(body, BorderLayout.CENTER);

        openWithQ(questions);
    }

    /** How many questions there are of every level. */
    private JPanel levelTiles() {
        JPanel tiles = new JPanel(new GridLayout(1, 3, 12, 0));
        tiles.setOpaque(false);
        for (QuestionLevel level : QuestionLevel.values()) {
            tiles.add(new LevelTile(level));
        }
        tiles.setPreferredSize(new Dimension(ROW_W, 118));
        return tiles;
    }

    /** Q opens the question bank, like a click on its card. */
    private void openWithQ(ActionCard questions) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("Q"), "questions");
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("alt Q"), "questions");
        getActionMap().put("questions", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                questions.getActionMap().get("press").actionPerformed(e);
            }
        });
    }

    /** The greeting for the hour of the day, 0 to 23. */
    static String greeting(int hour) {
        if (hour >= 5 && hour < 12) {
            return "Good morning";
        }
        if (hour >= 12 && hour < 18) {
            return "Good afternoon";
        }
        return "Good evening";
    }

    /** The time on the line under the card, from what the session has left; rounded up, so it ends at 00:00. */
    static String timeLeft(long millis) {
        return Theme.formatDuration((Math.max(0, millis) + 999) / 1000);
    }

    private void showSessionTime() {
        sessionHint.setPart(1, timeLeft(sessionMillisLeft.getAsLong()));
    }

    private void addRow(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        body.add(c);
    }

    private void addGap(int height) {
        body.add(Box.createVerticalStrut(height));
    }

    @Override
    protected int cardWidth() {
        return CARD_W;
    }

    @Override
    public void onShow() {
        super.onShow();
        showSessionTime();
        clock.start();
        if (!Anim.reducedMotion()) {
            grown = 0;
            Anim.delay(180, () -> Anim.run(700, Anim.Ease.OUT_CUBIC, t -> {
                grown = t;
                body.repaint();
            }));
        }
    }

    @Override
    public void onHide() {
        super.onHide();
        clock.stop();
    }

    private static RoundRectangle2D bar(double x, double y, double w, double h) {
        return new RoundRectangle2D.Double(x, y, Math.max(0, w), h, h, h);
    }

    /** One level: its name, the number of questions and a bar for its share of the bank. */
    private final class LevelTile extends A11yComponent {
        private final QuestionLevel level;

        LevelTile(QuestionLevel level) {
            super(AccessibleRole.LABEL);
            this.level = level;
            setOpaque(false);
            setFocusable(false);
            int count = bank.count(level);
            getAccessibleContext().setAccessibleName(Words.say(level.displayName() + ": " + count
                    + (count == 1 ? " question. " : " questions. ") + bank.levelNote(level)));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            int w = getWidth();
            int h = getHeight();
            Color color = Theme.level(level);
            DamascusCard.tile(g, w, h, color, false, false);

            int x = 16;
            g.setColor(color);
            g.fill(new Ellipse2D.Double(x, 17, 9, 9));
            g.setFont(Theme.ui(700, 13.5f));
            g.setColor(Theme.CHALK_DIM);
            Words.draw(g, level.displayName(), x + 16, 26);

            int count = bank.count(level);
            String number = String.valueOf(count);
            g.setFont(Theme.display(900, 30f));
            g.setColor(Theme.CHALK);
            Words.draw(g, number, x - 1, 66);
            int numberW = Words.width(g.getFontMetrics(), number);
            g.setFont(Theme.ui(500, 13.5f));
            g.setColor(Theme.CHALK_FAINT);
            Words.draw(g, count == 1 ? "question" : "questions", x + numberW + 7, 66);

            double barW = w - 2 * x;
            g.setColor(Theme.alpha(Color.WHITE, 0.10f));
            g.fill(bar(x, 79, barW, 6));
            g.setColor(color);
            g.fill(bar(x, 79, barW * bank.share(level) * grown, 6));

            BankStatus.LevelState state = bank.state(level);
            g.setFont(Theme.ui(state == BankStatus.LevelState.FINE ? 500 : 700, 12.5f));
            g.setColor(switch (state) {
                case EMPTY -> Theme.DANGER;
                case LAST_ONE -> Theme.GOLD;
                case FINE -> Theme.CHALK_DIM;
            });
            FontMetrics fm = g.getFontMetrics();
            Words.draw(g, Text.fit(Words.say(bank.levelNote(level)), (int) barW, fm::stringWidth), x, 104);
            g.dispose();
        }
    }

    /**
     * The whole bank against the fewest questions it may have: the bar is
     * full when the bank is at the minimum or above it, and a mark shows
     * where the minimum is. What is right of the mark can still be deleted.
     */
    private final class BankBar extends A11yComponent {
        BankBar() {
            super(AccessibleRole.LABEL);
            setOpaque(false);
            setFocusable(false);
            getAccessibleContext().setAccessibleName(Words.say("Question bank: " + bank.total() + " questions. "
                    + bank.totalNote()));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(ROW_W, 62);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            int w = getWidth();
            int h = getHeight();
            DamascusCard.tile(g, w, h, Theme.INK, false, false);

            int x = 16;
            g.setFont(Theme.ui(700, 13.5f));
            g.setColor(Theme.CHALK_DIM);
            String label = "Question bank";
            Words.draw(g, label, x, 26);
            int labelW = Words.width(g.getFontMetrics(), label);
            g.setFont(Theme.ui(700, 14.5f));
            g.setColor(Theme.CHALK);
            Words.draw(g, bank.total() + (bank.total() == 1 ? " question" : " questions"), x + labelW + 12, 26);

            int spare = bank.spare();
            Color mood = spare > 0 ? Theme.SUCCESS : spare == 0 ? Theme.GOLD : Theme.DANGER;
            g.setFont(Theme.ui(600, 13f));
            FontMetrics fm = g.getFontMetrics();
            String note = bank.totalNote();
            int noteX = w - x - Words.width(fm, note);
            g.setColor(mood);
            Words.draw(g, note, noteX, 26);
            if (spare > 0) {
                Icons.draw(g, Icon.CHECK, noteX - 20, 13.5, 15, mood);
            } else {
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(noteX - 12, 15, noteX - 12, 22));
                g.fill(new Ellipse2D.Double(noteX - 13.2, 24.8, 2.4, 2.4));
            }

            // up to the mark: what the bank must have; right of it: what it has to spare
            double barW = w - 2 * x;
            double filled = barW * bank.filled() * grown;
            double mark = barW * bank.minimumMark();
            g.setColor(Theme.alpha(Color.WHITE, 0.10f));
            g.fill(bar(x, 42, barW, 6));
            g.setColor(spare < 0 ? Theme.DANGER : Theme.alpha(Theme.CHALK, 0.62f));
            g.fill(bar(x, 42, Math.min(filled, mark), 6));
            if (filled > mark + 3) {
                g.setColor(Theme.SUCCESS);
                g.fill(bar(x + mark + 3, 42, filled - mark - 3, 6));
            }
            if (mark < barW - 1) {
                g.setColor(Theme.CHALK);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(x + mark + 1.5, 38, x + mark + 1.5, 52));
            }
            g.dispose();
        }
    }

    /**
     * One of the two big actions: an icon in a circle, a title and a short
     * line about it. The main one is brass like the game's main buttons.
     */
    private static final class ActionCard extends GameButton {
        private static final int HEIGHT = 76;
        private final Icon glyph;
        private final String about;
        private final boolean main;

        ActionCard(String title, String about, Icon glyph, boolean main) {
            super(title, glyph, main ? Variant.PRIMARY : Variant.SECONDARY);
            this.glyph = glyph;
            this.about = about;
            this.main = main;
            getAccessibleContext().setAccessibleDescription(Words.say(about));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(200, HEIGHT);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, HEIGHT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            int w = getWidth();
            int h = getHeight();
            float hover = hoverAmount();
            double scale = 1 - pressAmount() * 0.025;
            g.translate(w / 2.0, h / 2.0);
            g.scale(scale, scale);
            g.translate(-w / 2.0, -h / 2.0);
            Shape shape = DamascusCard.plate(1, 1, w - 2, h - 2, 12);
            paintPlate(g, shape, w, h);
            Color ink = main ? Theme.INK : Theme.CHALK;
            Color quiet = main ? Theme.alpha(Theme.INK, 0.66f) : Theme.CHALK_DIM;
            if (showsFocus()) {
                g.setColor(Theme.alpha(main ? Theme.INK : Theme.CHALK, 0.85f));
                g.setStroke(new BasicStroke(2f));
                g.draw(DamascusCard.plate(4, 4, w - 8, h - 8, 10));
            }

            double disc = 42;
            double dx = 17;
            double dy = (h - disc) / 2.0;
            g.setColor(main ? Theme.INK : Theme.alpha(Color.WHITE, 0.10f));
            g.fill(new Ellipse2D.Double(dx, dy, disc, disc));
            Icons.draw(g, glyph, dx + 11.5, dy + 11.5, 19, main ? Theme.GOLD : Theme.CHALK);

            double tx = dx + disc + 14;
            g.setFont(Theme.ui(700, 16.5f));
            FontMetrics big = g.getFontMetrics();
            g.setFont(Theme.ui(500, 13f));
            FontMetrics small = g.getFontMetrics();
            double top = (h - big.getHeight() - small.getHeight()) / 2.0;
            g.setFont(Theme.ui(700, 16.5f));
            g.setColor(ink);
            Words.draw(g, getText(), (float) tx, (float) (top + big.getAscent()));
            g.setFont(Theme.ui(500, 13f));
            g.setColor(quiet);
            Words.draw(g, about, (float) tx, (float) (top + big.getHeight() + small.getAscent()));

            Icons.draw(g, Icon.ARROW, w - 36 + hover * 3, (h - 15) / 2.0, 15,
                    Theme.alpha(ink, 0.45f + hover * 0.45f));
            g.dispose();
        }

        /** Brass for the main action, glass for the other one. */
        private void paintPlate(Graphics2D g, Shape shape, int w, int h) {
            float hover = hoverAmount();
            if (main) {
                g.setPaint(new GradientPaint(0, 0, Theme.mix(new Color(0xF3D08A), Color.WHITE, hover * 0.3f), 0, h,
                        Theme.mix(new Color(0xC98F38), new Color(0xF3D08A), hover * 0.3f)));
                g.fill(shape);
                g.setColor(new Color(255, 255, 255, 160));
                g.draw(DamascusCard.plate(1.5, 1.5, w - 3, h - 3, 12));
            } else {
                g.setColor(Theme.alpha(Color.WHITE, 0.06f + hover * 0.07f));
                g.fill(shape);
                g.setColor(Theme.alpha(DamascusCard.BRASS, 0.5f + hover * 0.4f));
                g.setStroke(new BasicStroke(1.2f));
                g.draw(DamascusCard.plate(1.5, 1.5, w - 3, h - 3, 12));
            }
        }
    }
}
