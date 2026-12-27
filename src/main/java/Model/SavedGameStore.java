package Model;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Keeps the game that was left in the middle: one row in an SQLite database of its own, so a problem with it can
 * never touch the question bank. Every save is one transaction. If the computer goes off during a save, the save
 * before it is still there.
 */
public final class SavedGameStore {
    private static final int VERSION = 1;
    private final Path file;

    public SavedGameStore(Path file) {
        this.file = file;
    }

    public synchronized void save(SavedGame game) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            try (Connection c = open(); Statement s = c.createStatement()) {
                s.executeUpdate("CREATE TABLE IF NOT EXISTS saved_game (id INTEGER PRIMARY KEY CHECK (id = 1), "
                        + "version INTEGER NOT NULL, state TEXT NOT NULL)");
                try (PreparedStatement p = c.prepareStatement(
                        "INSERT OR REPLACE INTO saved_game(id, version, state) VALUES (1, ?, ?)")) {
                    p.setInt(1, VERSION);
                    p.setString(2, write(game));
                    p.executeUpdate();
                }
                c.commit();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't save the game", e);
        } catch (SQLException e) {
            throw new IllegalStateException("Couldn't save the game", e);
        }
    }

    /** The saved game, or empty if there is none or it can't be read. */
    public synchronized Optional<SavedGame> load() {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try (Connection c = open(); PreparedStatement p = c.prepareStatement(
                "SELECT state FROM saved_game WHERE id = 1 AND version = ?")) {
            p.setInt(1, VERSION);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? Optional.of(read(r.getString(1))) : Optional.empty();
            }
        } catch (SQLException | IOException | RuntimeException e) {
            return Optional.empty(); // a damaged save is like no save: the game itself still works
        }
    }

    /** The game was finished, so there is nothing to go on with. */
    public synchronized void delete() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't remove the saved game", e);
        }
    }

    private Connection open() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        c.setAutoCommit(false);
        return c;
    }

    static String write(SavedGame g) throws IOException {
        Properties p = new Properties();
        p.setProperty("difficulty", g.difficulty().name());
        p.setProperty("played", Long.toString(g.playedMillis()));
        p.setProperty("current", Integer.toString(g.current()));
        p.setProperty("phase", g.phase().name());
        p.setProperty("sixes", Integer.toString(g.sixesInRow()));
        p.setProperty("bonus", Integer.toString(g.bonusRolls()));
        p.setProperty("extra", Boolean.toString(g.extraRoll()));
        if (g.lastRoll() != null) {
            p.setProperty("roll", g.lastRoll().step() + " " + g.lastRoll().multiplier() + " " + g.lastRoll().kind());
        }
        p.setProperty("rollWasBonus", Boolean.toString(g.lastRollWasBonus()));
        p.setProperty("question", Integer.toString(g.question()));
        p.setProperty("questionBy", Integer.toString(g.questionBy()));
        p.setProperty("specials", g.specials().stream().map(s -> s.row() + " " + s.col() + " " + s.type()
                + (s.level() == null ? "" : " " + s.level())).collect(Collectors.joining(",")));
        g.asked().forEach((level, ids) -> p.setProperty("asked." + level, joined(ids.stream())));
        for (int i = 0; i < g.seats().size(); i++) {
            SavedGame.Seat s = g.seats().get(i);
            p.setProperty("player." + i + ".name", s.name());
            p.setProperty("player." + i, s.color() + " " + s.computer() + " " + s.rank() + " " + s.skipsTurn()
                    + (s.style() == BotStyle.NORMAL ? "" : " " + s.style()));
            p.setProperty("player." + i + ".pieces", joined(s.pieces().stream()));
        }
        for (int i = 0; i < g.log().size(); i++) {
            p.setProperty("log." + i, g.log().get(i));
        }
        if (g.powers() != null) {
            g.powers().states().forEach((color, state) -> p.setProperty("power." + color, state.name()));
            p.setProperty("shield", Integer.toString(g.powers().shielded()));
        }
        if (g.duel() != null) {
            p.setProperty("duel", g.duel().on() + " " + g.duel().over() + " " + g.duel().goesOn());
            p.setProperty("duel.out", g.duel().out().stream().map(Enum::name).collect(Collectors.joining(" ")));
        }
        if (g.teams()) {
            p.setProperty("teams", "true");
        }
        StringWriter out = new StringWriter();
        p.store(out, null);
        return out.toString();
    }

    static SavedGame read(String text) throws IOException {
        Properties p = new Properties();
        p.load(new StringReader(text));
        List<SavedGame.Seat> seats = new ArrayList<>();
        for (int i = 0; p.containsKey("player." + i); i++) {
            String[] s = need(p, "player." + i).split(" ");
            seats.add(new SavedGame.Seat(need(p, "player." + i + ".name"), PlayerColor.valueOf(s[0]),
                    Boolean.parseBoolean(s[1]), Integer.parseInt(s[2]), Boolean.parseBoolean(s[3]),
                    numbers(need(p, "player." + i + ".pieces")).toList(),
                    s.length > 4 ? BotStyle.valueOf(s[4]) : BotStyle.NORMAL));
        }
        List<SavedGame.Special> specials = new ArrayList<>();
        for (String one : need(p, "specials").split(",")) {
            String[] s = one.split(" ");
            specials.add(new SavedGame.Special(Integer.parseInt(s[0]), Integer.parseInt(s[1]),
                    SquareType.valueOf(s[2]), s.length > 3 ? QuestionLevel.valueOf(s[3]) : null));
        }
        Map<QuestionLevel, Set<Integer>> asked = new EnumMap<>(QuestionLevel.class);
        for (QuestionLevel level : QuestionLevel.values()) {
            asked.put(level, numbers(p.getProperty("asked." + level, "")).collect(Collectors.toSet()));
        }
        List<String> log = new ArrayList<>();
        for (int i = 0; p.containsKey("log." + i); i++) {
            log.add(need(p, "log." + i));
        }
        return new SavedGame(Difficulty.valueOf(need(p, "difficulty")), Long.parseLong(need(p, "played")), seats,
                specials, number(p, "current"), TurnPhase.valueOf(need(p, "phase")), number(p, "sixes"),
                number(p, "bonus"), Boolean.parseBoolean(need(p, "extra")), roll(p.getProperty("roll")),
                Boolean.parseBoolean(need(p, "rollWasBonus")), number(p, "question"), number(p, "questionBy"),
                asked, log, powers(p), duel(p),
                Boolean.parseBoolean(p.getProperty("teams")));
    }

    /** Only a game that can have a last duel has these lines. */
    private static SavedGame.Duel duel(Properties p) {
        if (!p.containsKey("duel")) {
            return null;
        }
        String[] s = need(p, "duel").split(" ");
        String out = p.getProperty("duel.out", "");
        return new SavedGame.Duel(Boolean.parseBoolean(s[0]), Boolean.parseBoolean(s[1]), out.isBlank() ? Set.of()
                : Stream.of(out.split(" ")).map(PlayerColor::valueOf).collect(Collectors.toSet()), Integer.parseInt(s[2]));
    }

    /** Only a game with powers has these lines. */
    private static SavedGame.Powers powers(Properties p) {
        if (!p.containsKey("shield")) {
            return null;
        }
        Map<PlayerColor, Powers.State> states = new EnumMap<>(PlayerColor.class);
        for (PlayerColor color : PlayerColor.values()) {
            if (p.containsKey("power." + color)) {
                states.put(color, Powers.State.valueOf(need(p, "power." + color)));
            }
        }
        return new SavedGame.Powers(states, number(p, "shield"));
    }

    private static DiceRoll roll(String text) {
        if (text == null) {
            return null;
        }
        String[] s = text.split(" ");
        return new DiceRoll(Integer.parseInt(s[0]), Integer.parseInt(s[1]), MultiplierDie.valueOf(s[2]));
    }

    private static String need(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("The saved game has no " + key);
        }
        return value;
    }

    private static int number(Properties p, String key) {
        return Integer.parseInt(need(p, key));
    }

    private static String joined(Stream<Integer> numbers) {
        return numbers.map(String::valueOf).collect(Collectors.joining(" "));
    }

    private static Stream<Integer> numbers(String text) {
        return text.isBlank() ? Stream.empty() : Stream.of(text.split(" ")).map(Integer::valueOf);
    }
}
