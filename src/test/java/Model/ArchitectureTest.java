package Model;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The MVC rules of the project, checked on the source code itself, so a class
 * that breaks them fails the build:
 * <ul>
 *   <li>Model knows nothing of the screens or of the Controller, and uses no Swing or AWT:
 *       the game rules work, and are tested, without a window.</li>
 *   <li>View never calls the Controller directly: it only tells listeners what the user did.</li>
 *   <li>Every class is in Model, View or Controller.</li>
 * </ul>
 */
class ArchitectureTest {
    private static final Path SOURCES = Path.of("src", "main", "java");
    /** Every source file, by its path under {@link #SOURCES}, with comments and texts taken out. */
    private static final Map<String, String> CODE = new LinkedHashMap<>();

    @BeforeAll
    static void readSources() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            files.filter(f -> f.toString().endsWith(".java")).sorted().forEach(f -> {
                try {
                    CODE.put(SOURCES.relativize(f).toString().replace('\\', '/'), codeOnly(Files.readString(f)));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        assertTrue(CODE.size() > 50, "the sources were found (run from the project folder)");
    }

    @Test
    void modelDoesNotUseViewOrController() {
        assertEquals(List.of(), uses("Model/", "\\b(View|Controller)\\s*\\."));
    }

    @Test
    void modelUsesNoSwingOrAwt() {
        assertEquals(List.of(), uses("Model/", "\\b(javax\\.swing|java\\.awt)\\b"));
    }

    @Test
    void viewDoesNotCallTheController() {
        assertEquals(List.of(), uses("View/", "\\bController\\s*\\."));
    }

    /** The game gets one question at a time; only the admin side and the start of the program see the bank (SEC-3). */
    @Test
    void theGameScreensDoNotKnowTheQuestionBank() {
        String bank = "\\b(\\w*QuestionRepository|QuestionDeck|DataFiles)\\b";
        assertEquals(List.of(), uses("View/game/", bank));
        assertEquals(List.of(), uses("Controller/GameController", bank));
    }

    @Test
    void everyClassIsInModelViewOrController() {
        List<String> wrong = new ArrayList<>();
        Pattern pkg = Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;", Pattern.MULTILINE);
        CODE.forEach((file, code) -> {
            Matcher m = pkg.matcher(code);
            String name = m.find() ? m.group(1) : "";
            String folder = file.substring(0, file.lastIndexOf('/')).replace('/', '.');
            boolean layer = name.equals("Model") || name.equals("Controller")
                    || name.equals("View") || name.startsWith("View.");
            if (!layer || !name.equals(folder)) {
                wrong.add(file + " (package " + name + ")");
            }
        });
        assertEquals(List.of(), wrong);
    }

    @Test
    void theCheckFindsAUseAndIgnoresCommentsAndTexts() {
        String code = codeOnly("""
                package Model;
                import View.ui.Theme; // a real use
                /* View.ui.Theme in a comment */
                class A { String s = "Controller.Main in a text"; }
                """);
        assertTrue(Pattern.compile("\\bView\\s*\\.").matcher(code).find());
        assertFalse(code.contains("Controller"), "texts are taken out");
        assertEquals(1, code.split("View", -1).length - 1, "comments are taken out");
    }

    /** The files under {@code folder} whose code matches {@code regex}, with the first match. */
    private static List<String> uses(String folder, String regex) {
        Pattern p = Pattern.compile(regex);
        List<String> found = new ArrayList<>();
        CODE.forEach((file, code) -> {
            if (file.startsWith(folder)) {
                Matcher m = p.matcher(code);
                if (m.find()) {
                    found.add(file + ": " + m.group());
                }
            }
        });
        return found;
    }

    /** The code without comments, texts and single characters, so only real uses are found. */
    static String codeOnly(String source) {
        StringBuilder out = new StringBuilder(source.length());
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : 0;
            if (c == '/' && next == '/') {
                while (i < source.length() && source.charAt(i) != '\n') {
                    i++;
                }
            } else if (c == '/' && next == '*') {
                int end = source.indexOf("*/", i + 2);
                i = end < 0 ? source.length() : end + 2;
                out.append(' ');
            } else if (source.startsWith("\"\"\"", i)) {
                int end = source.indexOf("\"\"\"", i + 3);
                i = end < 0 ? source.length() : end + 3;
                out.append("\"\"");
            } else if (c == '"' || c == '\'') {
                i++;
                while (i < source.length() && source.charAt(i) != c && source.charAt(i) != '\n') {
                    i += source.charAt(i) == '\\' ? 2 : 1;
                }
                i++;
                out.append(c).append(c);
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

}
