package Model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The question bank in an SQLite database, questions.db in the data folder
 * (DB-4). Every question is one row of the table {@code questions}:
 * id, level, topic, the question, answers A-D and which answer is right.
 * The database checks the values itself (a known level, four answers, the
 * right answer is 0-3).
 *
 * <p>The question, the answers and the right answer are kept encrypted
 * (AES-256-GCM, SEC-1), each cell on its own; id, level and topic are plain,
 * so the bank can be counted and sorted with SQL. The key is made once from
 * the game's passphrase and a salt that is kept in the table {@code bank}.
 * Each cell is tied to its row and column, so a cell copied to another place
 * is refused just like a changed one.
 *
 * <p>If the database is missing it is made: from the old encrypted file
 * questions.dat if there is one (so questions added by the admin are kept),
 * otherwise with the 40 starting questions (SRS 2.1.8).
 */
public final class SqliteQuestionRepository implements QuestionRepository {
    /** One lock for every repository: two of them on the same file must not make it at the same time. */
    private static final Object LOCK = new Object();
    private static final String SCHEMA = """
            CREATE TABLE IF NOT EXISTS bank (
                name  TEXT PRIMARY KEY,
                value BLOB NOT NULL
            );
            CREATE TABLE IF NOT EXISTS questions (
                id       INTEGER PRIMARY KEY CHECK (id > 0),
                level    TEXT    NOT NULL CHECK (level IN ('EASY', 'MEDIUM', 'HARD')),
                topic    TEXT    NOT NULL,
                question BLOB    NOT NULL,
                answer_a BLOB    NOT NULL,
                answer_b BLOB    NOT NULL,
                answer_c BLOB    NOT NULL,
                answer_d BLOB    NOT NULL,
                correct  BLOB    NOT NULL
            );
            CREATE INDEX IF NOT EXISTS questions_by_level ON questions(level);
            """;
    private static final String[] CELLS = {"question", "answer_a", "answer_b", "answer_c", "answer_d", "correct"};
    private static final int IV = 12;
    private static final int TAG_BITS = 128;

    private final Path database;
    private final Path oldFile;
    private final SecureRandom random = new SecureRandom();
    /** The key, made once per salt: making it is slow on purpose (PBKDF2). */
    private byte[] keySalt;
    private SecretKey key;

    /**
     * @param database the SQLite file
     * @param oldFile  the encrypted bank of earlier versions, read once to move its questions in (may be null)
     */
    public SqliteQuestionRepository(Path database, Path oldFile) {
        this.database = database;
        this.oldFile = oldFile;
    }

    public SqliteQuestionRepository(Path database) {
        this(database, null);
    }

    /** Makes the database with the questions (see the class comment) if there is none yet. */
    public void createIfMissing() {
        synchronized (LOCK) {
            if (Files.exists(database)) {
                return;
            }
            List<Question> start = oldFile != null && Files.exists(oldFile)
                    ? new EncryptedQuestionRepository(oldFile).findAll()
                    : DefaultQuestions.all();
            // made in a temp file and then moved in, so a crash can't leave a half-made bank
            Path tmp = database.resolveSibling(database.getFileName() + ".new");
            try {
                Files.createDirectories(database.toAbsolutePath().getParent());
                Files.deleteIfExists(tmp);
                try (Connection c = open(tmp)) {
                    try (Statement s = c.createStatement()) {
                        for (String part : SCHEMA.split(";")) {
                            if (!part.isBlank()) {
                                s.executeUpdate(part);
                            }
                        }
                    }
                    byte[] salt = new byte[16];
                    random.nextBytes(salt);
                    try (PreparedStatement p = c.prepareStatement("INSERT INTO bank(name, value) VALUES ('salt', ?)")) {
                        p.setBytes(1, salt);
                        p.executeUpdate();
                    }
                    for (Question q : start) {
                        write(c, q);
                    }
                    c.commit();
                }
                Files.move(tmp, database, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                throw new UncheckedIOException("Couldn't make the question database", e);
            } catch (SQLException e) {
                throw new IllegalStateException("Couldn't make the question database", e);
            }
        }
    }

    @Override
    public List<Question> findAll() {
        synchronized (LOCK) {
            createIfMissing();
            try (Connection c = open(database)) {
                return readAll(c);
            } catch (SQLException e) {
                throw new IllegalStateException("The question database is damaged", e);
            }
        }
    }

    @Override
    public Question save(Question question) {
        synchronized (LOCK) {
            createIfMissing();
            try (Connection c = open(database)) {
                QuestionRules.check(readAll(c), question);
                Question saved;
                if (question.id() <= 0) {
                    try (Statement s = c.createStatement();
                         ResultSet r = s.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM questions")) {
                        saved = question.withId(r.getInt(1));
                    }
                } else {
                    if (!exists(c, question.id())) {
                        throw new IllegalArgumentException("There is no question #" + question.id());
                    }
                    saved = question;
                }
                write(c, saved);
                c.commit();
                return saved;
            } catch (SQLException e) {
                throw new IllegalStateException("Couldn't save the question", e);
            }
        }
    }

    @Override
    public void delete(int id) {
        synchronized (LOCK) {
            createIfMissing();
            try (Connection c = open(database)) {
                List<Question> all = readAll(c);
                if (all.stream().noneMatch(q -> q.id() == id)) {
                    throw new IllegalArgumentException("There is no question #" + id);
                }
                String problem = QuestionRepository.deleteProblem(all, id);
                if (problem != null) {
                    throw new IllegalStateException(problem);
                }
                try (PreparedStatement p = c.prepareStatement("DELETE FROM questions WHERE id = ?")) {
                    p.setInt(1, id);
                    p.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                throw new IllegalStateException("Couldn't delete the question", e);
            }
        }
    }

    private static Connection open(Path file) throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        c.setAutoCommit(false);
        return c;
    }

    private static boolean exists(Connection c, int id) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM questions WHERE id = ?")) {
            p.setInt(1, id);
            try (ResultSet r = p.executeQuery()) {
                return r.next();
            }
        }
    }

    private List<Question> readAll(Connection c) throws SQLException {
        SecretKey k = key(c);
        List<Question> list = new ArrayList<>();
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id, level, topic, " + String.join(", ", CELLS)
                     + " FROM questions ORDER BY id")) {
            while (r.next()) {
                int id = r.getInt("id");
                String[] cells = new String[CELLS.length];
                for (int i = 0; i < CELLS.length; i++) {
                    cells[i] = decrypt(k, r.getBytes(CELLS[i]), id, CELLS[i]);
                }
                try {
                    list.add(new Question(id, QuestionLevel.valueOf(String.valueOf(r.getString("level"))), String.valueOf(r.getString("topic")),
                            cells[0], List.of(cells[1], cells[2], cells[3], cells[4]), parseCorrect(cells[5])));
                } catch (IllegalArgumentException e) {
                    // the level or the topic was changed outside the game
                    throw new IllegalStateException("The question database is damaged", e);
                }
            }
        }
        return List.copyOf(list);
    }

    /** Adds the question, or replaces the row with its id. */
    private void write(Connection c, Question q) throws SQLException {
        SecretKey k = key(c);
        String[] cells = {q.text(), q.answers().get(0), q.answers().get(1), q.answers().get(2),
            q.answers().get(3), Integer.toString(q.correctIndex())};
        try (PreparedStatement p = c.prepareStatement("INSERT OR REPLACE INTO questions(id, level, topic, "
                + String.join(", ", CELLS) + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            p.setInt(1, q.id());
            p.setString(2, q.level().name());
            p.setString(3, q.topic());
            for (int i = 0; i < CELLS.length; i++) {
                p.setBytes(4 + i, encrypt(k, cells[i], q.id(), CELLS[i]));
            }
            p.executeUpdate();
        }
    }

    private SecretKey key(Connection c) throws SQLException {
        byte[] salt;
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT value FROM bank WHERE name = 'salt'")) {
            if (!r.next()) {
                throw new IllegalStateException("The question database is damaged");
            }
            salt = r.getBytes(1);
        }
        if (key == null || !java.util.Arrays.equals(salt, keySalt)) {
            try {
                key = QuestionCipher.key(salt);
                keySalt = salt;
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("Couldn't open the question database", e);
            }
        }
        return key;
    }

    /** What a cell is tied to: its row and column. */
    private static byte[] place(int id, String column) {
        return ("LQB2:" + id + ':' + column).getBytes(StandardCharsets.US_ASCII);
    }

    private byte[] encrypt(SecretKey k, String text, int id, String column) {
        try {
            byte[] iv = new byte[IV];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, k, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(place(id, column));
            byte[] data = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[IV + data.length];
            System.arraycopy(iv, 0, out, 0, IV);
            System.arraycopy(data, 0, out, IV, data.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Couldn't encrypt the question", e);
        }
    }

    /** @throws IllegalStateException if the cell was changed or moved outside the game */
    private static String decrypt(SecretKey k, byte[] cell, int id, String column) {
        if (cell == null || cell.length < IV + TAG_BITS / 8) {
            throw new IllegalStateException("The question database is damaged");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(TAG_BITS, cell, 0, IV));
            cipher.updateAAD(place(id, column));
            return new String(cipher.doFinal(cell, IV, cell.length - IV), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The question database was changed outside the game", e);
        }
    }

    private static int parseCorrect(String cell) {
        try {
            int i = Integer.parseInt(cell);
            if (i >= 0 && i < Question.ANSWERS) {
                return i;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        throw new IllegalStateException("The question database is damaged");
    }
}
