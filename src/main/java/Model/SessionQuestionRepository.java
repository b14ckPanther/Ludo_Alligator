package Model;

import java.util.List;

/**
 * Proxy for the question bank (A-AUT-5). It has the same interface as the
 * real repository and passes every call on to it, but only while the admin
 * session is valid. Without a session every call is refused, reading
 * included, so no admin screen can reach the bank by mistake.
 *
 * Each allowed call also counts as activity and keeps the session open.
 * The game itself doesn't go through this proxy: it only draws questions
 * to play (P-QUE-1) and never manages the bank.
 */
public final class SessionQuestionRepository implements QuestionRepository {
    private final QuestionRepository bank;
    private final AdminSession session;

    public SessionQuestionRepository(QuestionRepository bank, AdminSession session) {
        this.bank = bank;
        this.session = session;
    }

    @Override
    public List<Question> findAll() {
        check();
        return bank.findAll();
    }

    @Override
    public Question save(Question question) {
        check();
        return bank.save(question);
    }

    @Override
    public void delete(int id) {
        check();
        bank.delete(id);
    }

    /** @throws SessionException if the admin isn't signed in or the session timed out */
    private void check() {
        if (!session.isValid()) {
            throw new SessionException();
        }
        session.touch();
    }
}
