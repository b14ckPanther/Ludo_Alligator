package View.screens;

import Model.AdminAuth;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons.Icon;

import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.Timer;
import java.util.Arrays;
import java.util.function.BiFunction;

/**
 * Admin sign-in (A-AUT-1, A-AUT-3). The screen only shows the form and the
 * message; the controller checks the details and decides what opens next.
 */
public final class AdminSignInScreen extends CardScreen {
    private final JTextField username = Field.text("Username");
    private final JPasswordField password = Field.password("Password");
    private final GameButton signIn;
    private final BiFunction<String, char[], AdminAuth.Result> onSignIn;
    private Timer countdown;

    /** @param onSignIn checks the username and password and returns what happened */
    public AdminSignInScreen(BiFunction<String, char[], AdminAuth.Result> onSignIn, Runnable onBack) {
        super("Home", onBack, "Admin sign-in", "Sign in to manage the question bank.");
        this.onSignIn = onSignIn;
        username.getAccessibleContext().setAccessibleName("Username");
        password.getAccessibleContext().setAccessibleName("Password");
        addLabel("Username");
        addRow(username);
        addGap(14);
        addLabel("Password");
        addRow(password);
        signIn = new GameButton("Sign in", Icon.KEY, GameButton.Variant.PRIMARY).size(48, 15f).onClick(this::submit);
        addFooter(signIn);
        done();
        username.addActionListener(e -> password.requestFocusInWindow());
        password.addActionListener(e -> submit());
    }

    /** A note above the button, for example why the admin was signed out. */
    public AdminSignInScreen withMessage(String message) {
        error.setText(message);
        return this;
    }

    private void submit() {
        if (!signIn.isEnabled()) {
            return;
        }
        char[] typed = password.getPassword();
        AdminAuth.Result result = onSignIn.apply(username.getText(), typed);
        Arrays.fill(typed, '\0');
        if (result.ok()) {
            return;
        }
        password.setText("");
        Field.flagError(username, true);
        Field.flagError(password, true);
        error.setText(result.message());
        if (result.status() == AdminAuth.Status.LOCKED) {
            lockFor(result.secondsLeft());
        } else {
            password.requestFocusInWindow();
        }
    }

    /** Turns the button off and counts down until sign-in opens again. */
    private void lockFor(int seconds) {
        signIn.setEnabled(false);
        int[] left = {seconds};
        countdown = new Timer(1000, e -> {
            left[0]--;
            if (left[0] <= 0) {
                ((Timer) e.getSource()).stop();
                signIn.setEnabled(true);
                error.setText("You can try again now.");
                password.requestFocusInWindow();
            } else {
                error.setText("Too many wrong tries. Try again in " + left[0] + " seconds.");
            }
        });
        countdown.start();
    }

    @Override
    public void onShow() {
        username.requestFocusInWindow();
    }

    @Override
    public void onHide() {
        if (countdown != null) {
            countdown.stop();
        }
    }
}
