package View.screens;

import Model.AdminAuth;
import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.GameButton;
import View.ui.IconField;
import View.ui.Icons.Icon;
import View.ui.LockEmblem;
import View.ui.Sfx;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.Arrays;
import java.util.function.BiFunction;

/**
 * Admin sign-in (A-AUT-1, A-AUT-3). The screen only shows the form and the
 * message; the controller checks the details and decides what opens next.
 *
 * <p>A padlock sits on top of the card. It shakes on a wrong try, the row of
 * dots under the fields shows how many tries are left, and while sign-in is
 * locked the ring around the padlock runs down with the seconds. When the
 * sign-in works the padlock opens, and a moment later the next screen comes.
 */
public final class AdminSignInScreen extends AuthScreen {
    /** How long the open padlock is shown before the next screen comes, in milliseconds. */
    public static final int OPEN_MILLIS = 750;

    private final IconField username = IconField.text(Icon.USER, "Username").named("Username").limit(32, () -> { });
    private final IconField password = IconField.secret(Icon.LOCK, "Password").named("Password").limit(PasswordScreen.TYPED, () -> { });
    private final TriesMeter tries = new TriesMeter();
    private final Note message = new Note(Theme.ui(600, 14f));
    private final GameButton signIn;
    private final BiFunction<String, char[], AdminAuth.Result> onSignIn;
    private Timer countdown;

    /** @param onSignIn checks the username and password and returns what happened */
    public AdminSignInScreen(BiFunction<String, char[], AdminAuth.Result> onSignIn, Runnable onBack) {
        super("Home", onBack, LockEmblem.Glyph.LOCK, "Admin sign-in", "Sign in to manage the question bank.",
                Icon.KEY, "First time? Sign in with ", "admin / admin", ", then choose your own password.");
        this.onSignIn = onSignIn;
        addRow(username);
        addGap(6);
        addRow(password);
        addGap(14);
        addRow(tries);
        addGap(8);
        addRow(message);
        addGap(14);
        signIn = new GameButton("Sign in", Icon.KEY, GameButton.Variant.PRIMARY).size(50, 15.5f).onClick(this::submit);
        addRow(signIn);
        username.onEnter(password::requestFocusInWindow);
        password.onEnter(this::submit);
        // typing again takes the red border away
        username.onChange(() -> username.setError(false));
        password.onChange(() -> password.setError(false));
    }

    /** A note above the button, for example why the admin was signed out. */
    public AdminSignInScreen withMessage(String message) {
        this.message.say(Note.Kind.NOTICE, message);
        return this;
    }

    private void submit() {
        if (!signIn.isEnabled() || isClosed()) {
            return;
        }
        char[] typed = password.secret();
        AdminAuth.Result result = onSignIn.apply(username.text(), typed);
        Arrays.fill(typed, '\0');
        if (result.ok()) {
            opened();
            return;
        }
        password.clear();
        username.setError(true);
        password.setError(true);
        message.say(Note.Kind.ERROR, result.message());
        Sfx.get().play(Sfx.Sound.BLOCKED);
        shakeCard();
        if (result.status() == AdminAuth.Status.LOCKED) {
            lockFor(result.secondsLeft());
        } else {
            tries.show(result.attemptsLeft());
            emblem.showTries(result.attemptsLeft(), AdminAuth.MAX_ATTEMPTS);
            password.requestFocusInWindow();
        }
    }

    /** The sign-in worked: the padlock opens and nothing can be typed or pressed any more. */
    private void opened() {
        close();
        signIn.setText("Signed in");
        signIn.setIcon(Icon.CHECK);
        signIn.setVariant(GameButton.Variant.ACCENT);
        signIn.accent(Theme.SUCCESS);
        username.setEditable(false);
        password.setEditable(false);
        tries.rest();
        message.say(Note.Kind.PLAIN, "");
        Sfx.get().play(Sfx.Sound.CORRECT);
        emblem.open();
    }

    /** Turns the button off and counts down until sign-in opens again. */
    private void lockFor(int seconds) {
        signIn.setEnabled(false);
        tries.locked();
        emblem.lock(seconds, (int) (AdminAuth.LOCK_MILLIS / 1000));
        long opensAt = System.currentTimeMillis() + seconds * 1000L;
        if (countdown != null) {
            countdown.stop();
        }
        countdown = new Timer(250, e -> {
            int left = (int) Math.ceil((opensAt - System.currentTimeMillis()) / 1000.0);
            if (left <= 0) {
                ((Timer) e.getSource()).stop();
                signIn.setEnabled(true);
                username.setError(false);
                password.setError(false);
                tries.rest();
                emblem.release();
                message.say(Note.Kind.GOOD, "You can try again now.");
                password.requestFocusInWindow();
            } else {
                message.say(Note.Kind.ERROR, "Too many wrong tries. Try again in " + left
                        + (left == 1 ? " second." : " seconds."));
                emblem.repaint();
            }
        });
        countdown.start();
    }

    @Override
    public void onShow() {
        super.onShow();
        focusFirst(username);
    }

    @Override
    public void onHide() {
        super.onHide();
        if (countdown != null) {
            countdown.stop();
        }
    }

    /**
     * The row of dots under the fields: one dot per try. Before the first
     * wrong try it only tells the rule; after it, the dots that are left stay
     * light and the used ones turn red.
     */
    private static final class TriesMeter extends A11yComponent {
        private static final int DOT = 9;
        private static final int GAP = 7;
        /** Tries left, or -1 while no try went wrong, or -2 while sign-in is locked. */
        private int left = -1;
        /** How far the dot of the last wrong try has turned red, 0 to 1. */
        private double turned = 1;

        TriesMeter() {
            super(AccessibleRole.LABEL);
            setOpaque(false);
            setFocusable(false);
            getAccessibleContext().setAccessibleName(Words.say(label()));
        }

        void show(int triesLeft) {
            left = triesLeft;
            changed();
            Anim.run(380, Anim.Ease.OUT_BACK, t -> {
                turned = t;
                repaint();
            });
        }

        void locked() {
            left = -2;
            changed();
        }

        /** Back to the start: all tries are there again. */
        void rest() {
            left = -1;
            changed();
        }

        private void changed() {
            getAccessibleContext().setAccessibleName(Words.say(label()));
            repaint();
        }

        private String label() {
            if (left == -2) {
                return "Sign-in is locked";
            }
            if (left < 0) {
                return AdminAuth.MAX_ATTEMPTS + " wrong tries lock sign-in for "
                        + AdminAuth.LOCK_MILLIS / 1000 + " seconds";
            }
            return left + (left == 1 ? " try left" : " tries left");
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(ROW_W, 18);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            int dots = AdminAuth.MAX_ATTEMPTS;
            String label = label();
            g.setFont(Theme.ui(left >= 0 || left == -2 ? 700 : 500, 13f));
            FontMetrics fm = g.getFontMetrics();
            int dotsW = dots * DOT + (dots - 1) * GAP;
            g.setFont(Text.shrink(g, g.getFont(), label, getWidth() - dotsW - 12));
            fm = g.getFontMetrics();
            double x = (getWidth() - dotsW - 12 - Words.width(fm, label)) / 2.0;
            double y = (getHeight() - DOT) / 2.0;
            Color text = left == -2 || left == 1 ? Theme.DANGER : left == 2 ? Theme.GOLD
                    : left >= 0 ? Theme.CHALK : Theme.CHALK_FAINT;
            for (int i = 0; i < dots; i++) {
                double dx = x + i * (DOT + GAP);
                if (left == -1) {
                    // nothing went wrong yet: quiet rings
                    g.setColor(Theme.alpha(Theme.CHALK, 0.34f));
                    g.setStroke(new BasicStroke(1.3f));
                    g.draw(new Ellipse2D.Double(dx + 0.65, y + 0.65, DOT - 1.3, DOT - 1.3));
                } else if (left >= 0 && i < left) {
                    g.setColor(Theme.CHALK);
                    g.fill(new Ellipse2D.Double(dx, y, DOT, DOT));
                } else {
                    // a used try; the newest one pops as it turns red
                    double grow = left >= 0 && i == left ? (1 - turned) * 3 : 0;
                    g.setColor(Theme.alpha(Theme.DANGER, 0.24f));
                    g.fill(new Ellipse2D.Double(dx - grow, y - grow, DOT + grow * 2, DOT + grow * 2));
                    g.setColor(Theme.DANGER);
                    g.setStroke(new BasicStroke(1.5f));
                    g.draw(new Ellipse2D.Double(dx + 0.75 - grow, y + 0.75 - grow, DOT - 1.5 + grow * 2,
                            DOT - 1.5 + grow * 2));
                }
            }
            g.setColor(text);
            Words.draw(g, label, (float) (x + dotsW + 12), (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent()));
            g.dispose();
        }
    }
}
