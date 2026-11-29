package Model;

import java.util.List;

/**
 * Where the questions are kept (Repository pattern, SDP 6.2). The game and
 * the wizard only use this interface, so they don't care that the bank is
 * an encrypted file (DB-4).
 */
public interface QuestionRepository {

    /** Every question of the bank, by id. */
    List<Question> findAll();

    /**
     * Adds a question (id 0) or replaces the one with the same id, and saves
     * the bank right away (A-QM-7). Returns the question as saved, with its id.
     */
    Question save(Question question);

    /**
     * Deletes a question. Refused if the bank would have fewer than the
     * minimum questions or a level would be left empty (A-QM-6).
     *
     * @throws IllegalStateException if the delete is refused
     */
    void delete(int id);
}
