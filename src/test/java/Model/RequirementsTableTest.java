package Model;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Keeps docs/requirements-tests.md true: a renamed or deleted test has to be changed there too. */
class RequirementsTableTest {
    private static final Path TABLE = Path.of("docs", "requirements-tests.md");
    /** How many requirements of each kind the SRS has. */
    private static final Map<String, Integer> SRS = Map.ofEntries(
            Map.entry("P-SET", 5), Map.entry("P-BRD", 7), Map.entry("P-DIC", 8), Map.entry("P-MOV", 8),
            Map.entry("P-QUE", 7), Map.entry("P-SUR", 1), Map.entry("P-END", 5), Map.entry("P-HIS", 1),
            Map.entry("P-CTL", 3), Map.entry("A-AUT", 5), Map.entry("A-QM", 7), Map.entry("PER", 4),
            Map.entry("REL", 4), Map.entry("SEC", 3), Map.entry("MNT", 2), Map.entry("POR", 1),
            Map.entry("USE", 2), Map.entry("DB", 5));

    @Test
    void everyRequirementOfTheSrsIsThereOnce() throws Exception {
        List<String> ids = new ArrayList<>();
        for (String line : Files.readAllLines(TABLE)) {
            Matcher m = Pattern.compile("^\\| ([A-Z-]+-\\d+) \\|").matcher(line);
            if (m.find()) {
                ids.add(m.group(1));
            }
        }
        List<String> expected = new ArrayList<>();
        SRS.forEach((kind, count) -> {
            for (int i = 1; i <= count; i++) {
                expected.add(kind + "-" + i);
            }
        });
        assertEquals(expected.stream().sorted().toList(), ids.stream().sorted().toList());
    }

    @Test
    void everyTestNamedThereExists() throws Exception {
        Map<String, String> sources = new HashMap<>();
        try (Stream<Path> files = Files.walk(Path.of("src", "test", "java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith("Test.java")).toList()) {
                sources.put(file.getFileName().toString().replace(".java", ""), Files.readString(file));
            }
        }
        Matcher m = Pattern.compile("`(\\w+Test)\\.(\\w+)`").matcher(Files.readString(TABLE));
        int named = 0;
        while (m.find()) {
            named++;
            String source = sources.getOrDefault(m.group(1), "");
            assertTrue(source.contains("void " + m.group(2) + "("), "no test " + m.group());
        }
        assertTrue(named > 60, "tests named: " + named);
    }
}
