package Controller;

import Model.AdminAccountStore;
import Model.AdminAuth;
import Model.AdminSession;
import Model.Question;
import Model.QuestionRepository;
import Model.SessionException;
import Model.SessionQuestionRepository;
import View.Screen;
import View.screens.AdminHomeScreen;
import View.screens.AdminSignInScreen;
import View.screens.PasswordScreen;
import View.screens.QuestionEditorScreen;
import View.screens.QuestionListScreen;
import View.ui.Anim;

import javax.swing.Timer;
import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.io.UncheckedIOException;
import java.util.function.Consumer;

/**
 * The admin screens: sign-in, the forced password change after the default
 * password (A-AUT-2), and the admin area.
 *
 * The admin screens only get the question bank through the session proxy
 * (A-AUT-5). A key press or a click counts as activity; after 10 minutes
 * without any, the session ends and the sign-in screen opens (A-AUT-4).
 */
final class AdminController {
    static final String TIMED_OUT = "You were signed out after 10 minutes without activity.";

    /** Puts a screen in the window. */
    private final Consumer<Screen> window;
    private final Runnable showHome;
    private final AdminAccountStore accounts;
    private final AdminAuth auth;
    private final AdminSession session = new AdminSession();
    private final QuestionRepository questions;
    private final Timer watch = new Timer(1000, e -> checkSession());
    private final AWTEventListener activity = e -> session.touch();

    AdminController(Consumer<Screen> window, QuestionRepository bank, AdminAccountStore accounts, Runnable showHome) {
        this.window = window;
        this.accounts = accounts;
        this.auth = new AdminAuth(accounts);
        this.questions = new SessionQuestionRepository(bank, session);
        this.showHome = showHome;
    }

    /** Makes the default admin account on first launch (SRS 2.1.8). */
    void createAccountIfMissing() {
        accounts.load();
    }

    void showSignIn() {
        window.accept(new AdminSignInScreen(this::signIn, showHome));
    }

    private AdminAuth.Result signIn(String username, char[] password) {
        AdminAuth.Result result = auth.signIn(username, password);
        if (result.ok()) {
            startSession();
            boolean mustChange = result.status() == AdminAuth.Status.MUST_CHANGE_PASSWORD;
            // the sign-in screen shows its padlock opening for a moment, then the next screen comes;
            // after the default password that is always the new password screen (A-AUT-2)
            Anim.delay(AdminSignInScreen.OPEN_MILLIS, () -> {
                if (mustChange) {
                    window.accept(new PasswordScreen(true, this::changePassword, this::signOut));
                } else {
                    showAdminHome();
                }
            });
        }
        return result;
    }

    private String changePassword(char[] password, char[] repeat) {
        if (!session.isValid()) {
            return "Your admin session has ended. Please sign in again.";
        }
        String problem = auth.changePassword(password, repeat);
        if (problem == null) {
            // the screen shows that the password was saved, then the admin area opens
            Anim.delay(PasswordScreen.SAVED_MILLIS, this::showAdminHome);
        }
        return problem;
    }

    private void showAdminHome() {
        try {
            window.accept(new AdminHomeScreen(accounts.load().username(),
                    QuestionRepository.countByLevel(questions.findAll()),
                    session::millisLeft,
                    this::showQuestions,
                    () -> window.accept(new PasswordScreen(false, this::changePassword, this::showAdminHome)),
                    this::signOut));
        } catch (SessionException | IllegalStateException | UncheckedIOException e) {
            // the session is over, or the bank can't be read (REL-3)
            endSession();
            window.accept(new AdminSignInScreen(this::signIn, showHome).withMessage(e.getMessage()));
        }
    }

    /** The question bank list (A-QM-1, 2), read through the session proxy. */
    private void showQuestions() {
        showQuestions(null);
    }

    /** The list again, with a note such as "Question #31 added" when there is one. */
    private void showQuestions(String notice) {
        try {
            QuestionListScreen list = new QuestionListScreen(questions.findAll(), () -> showEditor(null),
                    this::showEditor, this::deleteQuestion, this::showAdminHome);
            window.accept(notice == null ? list : list.withNotice(notice));
        } catch (SessionException | IllegalStateException | UncheckedIOException e) {
            // the session is over, or the bank can't be read (REL-3)
            endSession();
            window.accept(new AdminSignInScreen(this::signIn, showHome).withMessage(e.getMessage()));
        }
    }

    /** The form for a new question (null) or for one to edit (A-QM-3). */
    private void showEditor(Question question) {
        window.accept(new QuestionEditorScreen(question, this::saveQuestion, this::showQuestions));
    }

    /**
     * Saves through the session proxy, so the file changes right away and the
     * next question a game draws already uses it (A-QM-7). Returns null when
     * it was saved, or why it wasn't.
     */
    private String saveQuestion(Question question) {
        Question saved;
        try {
            saved = questions.save(question);
        } catch (SessionException e) {
            endSession();
            window.accept(new AdminSignInScreen(this::signIn, showHome).withMessage(e.getMessage()));
            return e.getMessage();
        } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException e) {
            return e.getMessage();
        }
        showQuestions("Question #" + saved.id() + (question.id() == 0 ? " added" : " saved"));
        return null;
    }

    /**
     * Deletes through the session proxy; the bank itself refuses a delete
     * that breaks A-QM-6. Returns null when it worked, or why it didn't.
     */
    private String deleteQuestion(int id) {
        try {
            questions.delete(id);
            return null;
        } catch (SessionException e) {
            endSession();
            window.accept(new AdminSignInScreen(this::signIn, showHome).withMessage(e.getMessage()));
            return e.getMessage();
        } catch (IllegalStateException | IllegalArgumentException | UncheckedIOException e) {
            return e.getMessage();
        }
    }

    private void startSession() {
        session.start();
        // any key or click anywhere in the window keeps the session open
        Toolkit.getDefaultToolkit().removeAWTEventListener(activity);
        Toolkit.getDefaultToolkit().addAWTEventListener(activity,
                AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
        watch.start();
    }

    private void endSession() {
        session.end();
        watch.stop();
        Toolkit.getDefaultToolkit().removeAWTEventListener(activity);
    }

    /** Runs every second while signed in: after 10 minutes without activity, back to sign-in. */
    private void checkSession() {
        if (!session.isValid()) {
            endSession();
            window.accept(new AdminSignInScreen(this::signIn, showHome).withMessage(TIMED_OUT));
        }
    }

    private void signOut() {
        endSession();
        showHome.run();
    }
}
