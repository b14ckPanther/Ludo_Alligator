package View.screens;

import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons.Icon;

import javax.swing.JPasswordField;
import java.util.Arrays;
import java.util.function.BiFunction;

/**
 * Sets a new admin password (A-AUT-2). After a sign-in with the default
 * password this screen comes first, and going back signs out.
 */
public final class PasswordScreen extends CardScreen {
    private final JPasswordField first = Field.password("New password");
    private final JPasswordField repeat = Field.password("Type it again");
    private final BiFunction<char[], char[], String> onSave;

    /**
     * @param forced true right after a sign-in with the default password
     * @param onSave saves the password; returns null when saved, or why it was refused
     */
    public PasswordScreen(boolean forced, BiFunction<char[], char[], String> onSave, Runnable onBack) {
        super(forced ? "Sign out" : "Back", onBack, forced ? "Set a new password" : "Change password",
                forced ? "You signed in with the default password. Choose your own before you go on."
                        : "Choose a new password for the admin account.");
        this.onSave = onSave;
        first.getAccessibleContext().setAccessibleName("New password");
        repeat.getAccessibleContext().setAccessibleName("New password again");
        addLabel("New password (at least 8 characters, with a letter and a digit)");
        addRow(first);
        addGap(14);
        addLabel("Type it again");
        addRow(repeat);
        addFooter(new GameButton("Save password", Icon.CHECK, GameButton.Variant.PRIMARY).size(48, 15f)
                .onClick(this::submit));
        done();
        first.addActionListener(e -> repeat.requestFocusInWindow());
        repeat.addActionListener(e -> submit());
    }

    private void submit() {
        char[] a = first.getPassword();
        char[] b = repeat.getPassword();
        String problem = onSave.apply(a, b);
        Arrays.fill(a, '\0');
        Arrays.fill(b, '\0');
        if (problem != null) {
            error.setText(problem);
            Field.flagError(first, true);
            repeat.setText("");
            first.requestFocusInWindow();
        }
    }

    @Override
    public void onShow() {
        first.requestFocusInWindow();
    }
}
