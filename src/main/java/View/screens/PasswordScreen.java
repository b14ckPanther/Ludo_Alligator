package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.IconField;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.LockEmblem;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.function.BiFunction;

/**
 * Sets a new admin password (A-AUT-2). After a sign-in with the default
 * password this screen comes first, and going back signs out.
 *
 * <p>While the admin types, a bar shows how strong the password is and the
 * four rules get a green tick one by one; the ring around the shield fills
 * up with them. The rules themselves are still checked when Save is pressed.
 */
public final class PasswordScreen extends AuthScreen {
    /** How long the green shield is shown before the next screen comes, in milliseconds. */
    public static final int SAVED_MILLIS = 650;
    /** More than a password may have, so one that is too long is refused with a reason and never cut in silence. */
    static final int TYPED = 128;

    private final IconField first = IconField.secret(Icon.KEY, "New password").named("New password").limit(TYPED, () -> { });
    private final IconField repeat = IconField.secret(Icon.LOCK, "Type it again").named("New password again").limit(TYPED, () -> { });
    private final StrengthBar strength = new StrengthBar();
    private final Rules rules = new Rules();
    private final Note message = new Note(Theme.ui(600, 14f));
    private final GameButton save;
    private final BiFunction<char[], char[], String> onSave;

    /**
     * @param forced true right after a sign-in with the default password
     * @param onSave saves the password; returns null when saved, or why it was refused
     */
    public PasswordScreen(boolean forced, BiFunction<char[], char[], String> onSave, Runnable onBack) {
        super(forced ? "Sign out" : "Back", onBack, LockEmblem.Glyph.SHIELD,
                forced ? "Set a new password" : "Change password",
                forced ? "You signed in with the default password. Choose your own before you go on."
                        : "Choose a new password for the admin account.",
                Icon.SHIELD, "Only a salted hash of the password is kept, never the password itself.");
        this.onSave = onSave;
        addRow(first);
        addGap(4);
        addRow(strength);
        addGap(8);
        addRow(repeat);
        addGap(12);
        addRow(rules);
        addGap(10);
        addRow(message);
        addGap(12);
        save = new GameButton("Save password", Icon.CHECK, GameButton.Variant.PRIMARY).size(50, 15.5f)
                .onClick(this::submit);
        addRow(save);
        first.onEnter(repeat::requestFocusInWindow);
        repeat.onEnter(this::submit);
        first.onChange(this::typed);
        repeat.onChange(this::typed);
    }

    /** Runs on every key: the ticks, the bar and the ring follow what is in the two fields. */
    private void typed() {
        char[] a = first.secret();
        char[] b = repeat.secret();
        PasswordCheck check = PasswordCheck.of(a, b);
        Arrays.fill(a, '\0');
        Arrays.fill(b, '\0');
        first.setError(false);
        repeat.setError(false);
        // what Save said about the old text is not true any more
        message.say(Note.Kind.PLAIN, "");
        strength.show(check);
        rules.show(check);
        // the shield is only full for a password that can be saved
        emblem.fill(check.allMet() ? 1 : Math.min(3, check.met()) / 4.0);
    }

    private void submit() {
        if (isClosed()) {
            return;
        }
        char[] a = first.secret();
        char[] b = repeat.secret();
        String problem = onSave.apply(a, b);
        Arrays.fill(a, '\0');
        Arrays.fill(b, '\0');
        if (problem != null) {
            repeat.clear();
            first.setError(true);
            // after the fields, because clearing one of them wipes the message
            message.say(Note.Kind.ERROR, problem);
            Sfx.get().play(Sfx.Sound.BLOCKED);
            shakeCard();
            first.requestFocusInWindow();
            return;
        }
        close();
        save.setText("Password saved");
        save.setVariant(GameButton.Variant.ACCENT);
        save.accent(Theme.SUCCESS);
        first.setEditable(false);
        repeat.setEditable(false);
        Sfx.get().play(Sfx.Sound.CORRECT);
        emblem.open();
    }

    @Override
    public void onShow() {
        super.onShow();
        focusFirst(first);
    }

    /** Four short bars under the first field: the stronger the password, the more of them light up. */
    private static final class StrengthBar extends A11yComponent {
        private static final Color[] COLORS = {Theme.DANGER, Theme.DANGER, Theme.GOLD, Theme.LEVEL_EASY, Theme.SUCCESS};
        private PasswordCheck check = PasswordCheck.of(new char[0], new char[0]);
        private double level;
        private Anim.Tween tween;

        StrengthBar() {
            super(AccessibleRole.PROGRESS_BAR);
            setOpaque(false);
            setFocusable(false);
            getAccessibleContext().setAccessibleName(Words.say("Password strength"));
        }

        void show(PasswordCheck next) {
            boolean moved = next.strength() != check.strength();
            check = next;
            getAccessibleContext().setAccessibleName(Words.say("Password strength: "
                    + (next.strength() == 0 ? "nothing typed" : next.strengthName())));
            if (moved) {
                if (tween != null) {
                    tween.cancel();
                }
                double from = level;
                tween = Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
                    level = Anim.lerp(from, next.strength(), t);
                    repaint();
                });
            }
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(ROW_W, 20);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            String name = check.strength() == 0 ? "Strength" : check.strengthName();
            g.setFont(Theme.ui(700, 12.5f));
            FontMetrics fm = g.getFontMetrics();
            int labelW = 76;
            double left = 6;
            double barsW = getWidth() - left - labelW - 6;
            double gap = 5;
            double barW = (barsW - 3 * gap) / 4;
            double y = (getHeight() - 5) / 2.0;
            Color color = COLORS[check.strength()];
            for (int i = 0; i < 4; i++) {
                double x = left + i * (barW + gap);
                g.setColor(Theme.alpha(Color.WHITE, 0.12f));
                g.fill(new RoundRectangle2D.Double(x, y, barW, 5, 5, 5));
                double part = Anim.clamp01(level - i);
                if (part > 0) {
                    g.setColor(color);
                    g.fill(new RoundRectangle2D.Double(x, y, barW * part, 5, 5, 5));
                }
            }
            g.setColor(check.strength() == 0 ? Theme.CHALK_FAINT : color);
            Words.draw(g, name, (float) (getWidth() - 6 - Words.width(fm, name)),
                    (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent()));
            g.dispose();
        }
    }

    /** The four password rules in two columns; each gets a green tick when the typed password meets it. */
    private static final class Rules extends A11yComponent {
        private static final String[] TEXTS = {"8 characters or more", "A letter", "A digit", "Typed the same twice"};
        private static final int LINE = 24;
        private final double[] ticked = new double[TEXTS.length];
        private final boolean[] met = new boolean[TEXTS.length];

        Rules() {
            super(AccessibleRole.LABEL);
            setOpaque(false);
            setFocusable(false);
            name();
        }

        void show(PasswordCheck check) {
            boolean[] next = {check.longEnough(), check.letter(), check.digit(), check.same()};
            for (int i = 0; i < next.length; i++) {
                if (next[i] != met[i]) {
                    met[i] = next[i];
                    int k = i;
                    double from = ticked[k];
                    double to = next[k] ? 1 : 0;
                    Anim.run(280, next[k] ? Anim.Ease.OUT_BACK : Anim.Ease.OUT_CUBIC, t -> {
                        ticked[k] = Anim.lerp(from, to, t);
                        repaint();
                    });
                }
            }
            name();
        }

        private void name() {
            StringBuilder all = new StringBuilder("Password rules. ");
            for (int i = 0; i < TEXTS.length; i++) {
                all.append(TEXTS[i]).append(met[i] ? ": met. " : ": not met yet. ");
            }
            getAccessibleContext().setAccessibleName(Words.say(all.toString().trim()));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(ROW_W, LINE * 2);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            g.setFont(Theme.ui(500, 13.5f));
            FontMetrics fm = g.getFontMetrics();
            double columnW = getWidth() / 2.0;
            for (int i = 0; i < TEXTS.length; i++) {
                // down the first column, then down the second
                double x = 6 + (i / 2) * (columnW + 14);
                double y = (i % 2) * LINE;
                double t = Anim.clamp01(ticked[i]);
                double side = 16;
                double cy = y + LINE / 2.0;
                double grow = (ticked[i] - t) * 14 + (met[i] ? Math.sin(t * Math.PI) * 1.5 : 0);
                Ellipse2D dot = new Ellipse2D.Double(x - grow, cy - side / 2 - grow, side + grow * 2, side + grow * 2);
                g.setColor(Theme.mix(Theme.alpha(Color.WHITE, 0.07f), Theme.SUCCESS, (float) t));
                g.fill(dot);
                if (t < 1) {
                    g.setColor(Theme.alpha(Theme.CHALK, (float) (0.32 * (1 - t))));
                    g.setStroke(new BasicStroke(1.2f));
                    g.draw(dot);
                }
                if (t > 0.3) {
                    Icons.draw(g, Icon.CHECK, x + 2.5, cy - 5.5, 11, Theme.alpha(Theme.INK, (float) t));
                }
                g.setColor(Theme.mix(Theme.CHALK_DIM, Theme.CHALK, (float) t));
                Words.draw(g, TEXTS[i], (float) (x + side + 9), (float) (y + (LINE - fm.getHeight()) / 2.0 + fm.getAscent()));
            }
            g.dispose();
        }
    }
}
