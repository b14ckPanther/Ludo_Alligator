package Controller;

import Model.AdminAccount;
import Model.AdminAccountStore;
import Model.Question;
import Model.QuestionLevel;
import Model.QuestionRepository;
import View.Screen;
import View.screens.AdminHomeScreen;
import View.screens.AdminSignInScreen;
import View.screens.PasswordScreen;
import View.screens.QuestionEditorScreen;
import View.screens.QuestionListScreen;
import View.ui.GameButton;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The way through the admin area, pressed like a person does, without a window (A-AUT, A-QM). */
class AdminControllerTest {
    @TempDir
    Path dir;
    private final Bank bank = new Bank();
    private final AtomicInteger home = new AtomicInteger();
    private volatile Screen shown;
    private AdminController admin;
    private boolean effectsWereOn;

    /** A question bank in memory that can be told to fail like a damaged or read-only file. */
    private static final class Bank implements QuestionRepository {
        private final List<Question> all = new ArrayList<>();
        private RuntimeException failure;

        private Bank() {
            for (int i = 1; i <= 33; i++) {
                all.add(new Question(i, QuestionLevel.values()[i % 3], "Topic", "Question " + i,
                        List.of("a", "b", "c", "d"), 0));
            }
        }

        private void check() {
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        public List<Question> findAll() {
            check();
            return List.copyOf(all);
        }

        @Override
        public Question save(Question question) {
            check();
            Question saved = question.id() == 0 ? question.withId(all.size() + 1) : question;
            all.removeIf(q -> q.id() == saved.id());
            all.add(saved);
            return saved;
        }

        @Override
        public void delete(int id) {
            check();
            all.removeIf(q -> q.id() == id);
        }
    }

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void open() throws Exception {
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
        AdminAccountStore accounts = new AdminAccountStore(dir.resolve("admin.properties"));
        accounts.save(AdminAccount.withPassword("admin", "secret123".toCharArray(), false));
        admin = new AdminController(s -> shown = s, bank, accounts, home::incrementAndGet);
        SwingUtilities.invokeAndWait(admin::showSignIn);
    }

    @AfterEach
    void close() {
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    @Test
    void aWrongPasswordStaysOnSignIn() throws Exception {
        signIn("wrong-one1");
        Thread.sleep(AdminSignInScreen.OPEN_MILLIS + 200);
        assertInstanceOf(AdminSignInScreen.class, shown);
    }

    @Test
    void theRightPasswordOpensTheAdminAreaAndSignOutLeavesIt() throws Exception {
        signIn("secret123");
        waitFor(AdminHomeScreen.class);
        press("Sign out");
        assertEquals(1, home.get());
    }

    @Test
    void theDefaultPasswordMustBeChangedFirst() throws Exception {
        AdminAccountStore first = new AdminAccountStore(dir.resolve("new.properties"));
        admin = new AdminController(s -> shown = s, bank, first, home::incrementAndGet);
        SwingUtilities.invokeAndWait(admin::showSignIn);
        signIn("admin");
        waitFor(PasswordScreen.class);
        assertTrue(first.load().mustChangePassword());
    }

    @Test
    void aNewQuestionIsSavedAndTheListOpensAgain() throws Exception {
        openEditor();
        int before = bank.all.size();
        fillQuestion();
        press("Add question");
        assertInstanceOf(QuestionListScreen.class, shown);
        assertEquals(before + 1, bank.all.size());
    }

    /** A full disk or a read-only folder: the form stays open with the typed text, nothing is lost. */
    @Test
    void whenTheBankCannotBeWrittenTheFormStaysAndSaysWhy() throws Exception {
        openEditor();
        fillQuestion();
        bank.failure = new IllegalStateException("Couldn't save the question");
        press("Add question");
        assertInstanceOf(QuestionEditorScreen.class, shown);
        assertEquals("What is a unit test?", field("Question text").getText());
    }

    /** A damaged database must not stop the game: the admin gets a message (REL-3). */
    @Test
    void aDamagedBankIsReportedAtSignIn() throws Exception {
        bank.failure = new IllegalStateException("The question database is damaged");
        signIn("secret123");
        Screen first = shown;
        long end = System.currentTimeMillis() + 5000;
        while (shown == first && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertInstanceOf(AdminSignInScreen.class, shown);
        assertFalse(shown == first, "a new sign-in screen with the message");
    }

    private void openEditor() throws Exception {
        signIn("secret123");
        waitFor(AdminHomeScreen.class);
        SwingUtilities.invokeAndWait(() -> shown.getActionMap().get("questions")
                .actionPerformed(new ActionEvent(shown, ActionEvent.ACTION_PERFORMED, "questions")));
        assertInstanceOf(QuestionListScreen.class, shown);
        press("New question");
        assertInstanceOf(QuestionEditorScreen.class, shown);
    }

    private void fillQuestion() throws Exception {
        type("Topic", "Testing");
        type("Question text", "What is a unit test?");
        String[] answers = {"A test of one part", "A plan", "A risk", "A meeting"};
        for (int i = 0; i < answers.length; i++) {
            type("Answer " + Question.letter(i), answers[i]);
        }
    }

    private void signIn(String password) throws Exception {
        type("Username", "admin");
        type("Password", password);
        press("Sign in");
    }

    private void type(String field, String text) throws Exception {
        JTextComponent f = field(field);
        SwingUtilities.invokeAndWait(() -> f.setText(text));
    }

    private JTextComponent field(String name) {
        return (JTextComponent) find(shown, JTextComponent.class, name);
    }

    private void press(String button) throws Exception {
        JComponent b = find(shown, GameButton.class, button);
        SwingUtilities.invokeAndWait(() -> b.getActionMap().get("press")
                .actionPerformed(new ActionEvent(b, ActionEvent.ACTION_PERFORMED, "press")));
    }

    private void waitFor(Class<? extends Screen> type) throws Exception {
        long end = System.currentTimeMillis() + 5000;
        while (!type.isInstance(shown) && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertInstanceOf(type, shown);
    }

    private static JComponent find(Container root, Class<?> type, String name) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c) && name.equals(c.getAccessibleContext().getAccessibleName())) {
                return (JComponent) c;
            }
            JComponent inside = c instanceof Container k ? find(k, type, name) : null;
            if (inside != null) {
                return inside;
            }
        }
        if (root instanceof Screen) {
            throw new AssertionError("no " + name + " on " + root.getClass().getSimpleName());
        }
        return null;
    }
}
