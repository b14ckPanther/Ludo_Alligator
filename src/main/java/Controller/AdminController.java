package Controller;

import Model.AdminAccountStore;
import Model.AdminAuth;
import Model.DataFiles;
import Model.EncryptedQuestionRepository;
import Model.QuestionRepository;
import View.MainFrame;
import View.screens.AdminHomeScreen;
import View.screens.AdminSignInScreen;
import View.screens.PasswordScreen;

/**
 * The admin screens: sign-in, the forced password change after the default
 * password (A-AUT-2), and the admin area.
 */
final class AdminController {
    private final MainFrame frame;
    private final Runnable showHome;
    private final AdminAccountStore accounts = new AdminAccountStore(DataFiles.adminFile());
    private final AdminAuth auth = new AdminAuth(accounts);
    private final QuestionRepository questions;
    private boolean signedIn;

    AdminController(MainFrame frame, QuestionRepository questions, Runnable showHome) {
        this.frame = frame;
        this.questions = questions;
        this.showHome = showHome;
    }

    /** Makes the default admin account on first launch (SRS 2.1.8). */
    void createAccountIfMissing() {
        accounts.load();
    }

    void showSignIn() {
        frame.showScreen(new AdminSignInScreen(this::signIn, showHome));
    }

    private AdminAuth.Result signIn(String username, char[] password) {
        AdminAuth.Result result = auth.signIn(username, password);
        if (result.status() == AdminAuth.Status.MUST_CHANGE_PASSWORD) {
            signedIn = true;
            frame.showScreen(new PasswordScreen(true, this::changePassword, this::signOut));
        } else if (result.status() == AdminAuth.Status.SIGNED_IN) {
            signedIn = true;
            showAdminHome();
        }
        return result;
    }

    private String changePassword(char[] password, char[] repeat) {
        if (!signedIn) {
            return "Please sign in again";
        }
        String problem = auth.changePassword(password, repeat);
        if (problem == null) {
            showAdminHome();
        }
        return problem;
    }

    private void showAdminHome() {
        if (!signedIn) {
            showSignIn();
            return;
        }
        frame.showScreen(new AdminHomeScreen(accounts.load().username(),
                EncryptedQuestionRepository.countByLevel(questions.findAll()),
                () -> frame.showScreen(new PasswordScreen(false, this::changePassword, this::showAdminHome)),
                this::signOut));
    }

    private void signOut() {
        signedIn = false;
        showHome.run();
    }
}
