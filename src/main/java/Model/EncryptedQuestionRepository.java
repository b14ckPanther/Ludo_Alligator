package Model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The question bank in an encrypted file, questions.dat in the data folder
 * (DB-4, SEC-1). If the file is missing it is made with the 30 starting
 * questions (SRS 2.1.8).
 *
 * <p>Inside the encryption every question is one line, fields split by tabs:
 * id, level, topic, text, answers A-D, index of the right answer.
 */
public final class EncryptedQuestionRepository implements QuestionRepository {
    /** The bank never gets smaller than this (A-QM-6). */
    public static final int MIN_QUESTIONS = 30;
    private static final String HEADER = "# Ludo Alligator question bank 1";

    private final Path file;
    private final QuestionCipher cipher = new QuestionCipher();

    public EncryptedQuestionRepository(Path file) {
        this.file = file;
    }

    /** Makes the bank file with the starting questions if there is none yet. */
    public void createIfMissing() {
        if (!Files.exists(file)) {
            write(DefaultQuestions.all());
        }
    }

    @Override
    public synchronized List<Question> findAll() {
        createIfMissing();
        try {
            return parse(cipher.decrypt(Files.readAllBytes(file)));
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't read the question bank", e);
        }
    }

    @Override
    public synchronized Question save(Question question) {
        List<Question> all = new ArrayList<>(findAll());
        Question saved;
        if (question.id() <= 0) {
            int next = all.stream().mapToInt(Question::id).max().orElse(0) + 1;
            saved = question.withId(next);
            all.add(saved);
        } else {
            int i = indexOf(all, question.id());
            if (i < 0) {
                throw new IllegalArgumentException("There is no question #" + question.id());
            }
            saved = question;
            all.set(i, saved);
        }
        write(all);
        return saved;
    }

    @Override
    public synchronized void delete(int id) {
        List<Question> all = new ArrayList<>(findAll());
        int i = indexOf(all, id);
        if (i < 0) {
            throw new IllegalArgumentException("There is no question #" + id);
        }
        String problem = deleteProblem(all, id);
        if (problem != null) {
            throw new IllegalStateException(problem);
        }
        all.remove(i);
        write(all);
    }

    /**
     * Why question {@code id} can't be deleted from {@code questions}, or null
     * if it can (A-QM-6): the bank keeps at least {@link #MIN_QUESTIONS}
     * questions and at least one question of every level. The admin screen
     * asks this first, so it can explain before asking to confirm.
     */
    public static String deleteProblem(List<Question> questions, int id) {
        Question question = null;
        for (Question q : questions) {
            if (q.id() == id) {
                question = q;
            }
        }
        if (question == null) {
            return "There is no question #" + id + ".";
        }
        if (questions.size() <= MIN_QUESTIONS) {
            return "The bank needs at least " + MIN_QUESTIONS + " questions. Add a question before deleting one.";
        }
        if (countByLevel(questions).get(question.level()) <= 1) {
            return "This is the last " + question.level().displayName().toLowerCase()
                    + " question. A level can't be left empty.";
        }
        return null;
    }

    /** Number of questions of every level (A-QM-1). */
    public static Map<QuestionLevel, Integer> countByLevel(List<Question> questions) {
        Map<QuestionLevel, Integer> counts = new EnumMap<>(QuestionLevel.class);
        for (QuestionLevel level : QuestionLevel.values()) {
            counts.put(level, 0);
        }
        for (Question q : questions) {
            counts.merge(q.level(), 1, Integer::sum);
        }
        return counts;
    }

    private static int indexOf(List<Question> all, int id) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id() == id) {
                return i;
            }
        }
        return -1;
    }

    /** Writes to a temp file first and then replaces the bank, so a crash can't leave half a file. */
    private void write(List<Question> questions) {
        List<Question> sorted = new ArrayList<>(questions);
        sorted.sort(Comparator.comparingInt(Question::id));
        StringBuilder text = new StringBuilder(HEADER).append('\n');
        for (Question q : sorted) {
            text.append(q.id()).append('\t').append(q.level().name()).append('\t')
                    .append(escape(q.topic())).append('\t').append(escape(q.text()));
            for (String a : q.answers()) {
                text.append('\t').append(escape(a));
            }
            text.append('\t').append(q.correctIndex()).append('\n');
        }
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, cipher.encrypt(text.toString()));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't save the question bank", e);
        }
    }

    private static List<Question> parse(String text) {
        List<Question> list = new ArrayList<>();
        for (String line : text.split("\n")) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.split("\t", -1);
            if (f.length != 9) {
                throw new IllegalStateException("The question bank file is damaged");
            }
            List<String> answers = new ArrayList<>();
            for (int i = 4; i < 8; i++) {
                answers.add(unescape(f[i]));
            }
            list.add(new Question(Integer.parseInt(f[0]), QuestionLevel.valueOf(f[1]), unescape(f[2]),
                    unescape(f[3]), answers, Integer.parseInt(f[8])));
        }
        return List.copyOf(list);
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }

    private static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                out.append(next == 't' ? '\t' : next == 'n' ? '\n' : next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
