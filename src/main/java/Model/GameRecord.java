package Model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One finished game, as it is saved in the history file (DB-1, DB-2).
 *
 * @param id              game number, 1, 2, 3 ... (0 until it is saved)
 * @param endedAt         date and time the game ended
 * @param difficulty      the level that was played
 * @param durationSeconds game time without pauses
 * @param places          player names in finishing order (1st first)
 * @param colors          the color of each place, or null entries for old rows without colors (DB-2)
 * @param computers       true for each place played by the computer (DB-2); false for old rows
 */
public record GameRecord(int id, LocalDateTime endedAt, Difficulty difficulty, long durationSeconds,
                         List<String> places, List<PlayerColor> colors, List<Boolean> computers) {

    public GameRecord {
        places = List.copyOf(places);
        if (places.size() < GameConfig.MIN_PLAYERS || places.size() > GameConfig.MAX_PLAYERS) {
            throw new IllegalArgumentException("A game has 2 to 4 players");
        }
        colors = Collections.unmodifiableList(new ArrayList<>(colors == null ? nulls(places.size()) : colors));
        computers = List.copyOf(computers == null ? Collections.nCopies(places.size(), false) : computers);
        if (colors.size() != places.size() || computers.size() != places.size()) {
            throw new IllegalArgumentException("Every place needs a color and a computer flag");
        }
    }

    /** A record without the extra columns, like the rows of the course template. */
    public GameRecord(int id, LocalDateTime endedAt, Difficulty difficulty, long durationSeconds, List<String> places) {
        this(id, endedAt, difficulty, durationSeconds, places, null, null);
    }

    private static List<PlayerColor> nulls(int n) {
        return Collections.nCopies(n, null);
    }

    /** The record of a game that just ended. It gets its number when it is saved. */
    public static GameRecord of(Game game, LocalDateTime endedAt) {
        List<Player> ranking = game.ranking();
        return new GameRecord(0, endedAt, game.difficulty(), game.clock().elapsedMillis() / 1000,
                ranking.stream().map(Player::name).toList(),
                ranking.stream().map(Player::color).toList(),
                ranking.stream().map(Player::isComputer).toList());
    }

    /** True if the row has the player colors (rows saved before DB-2 don't). */
    public boolean hasColors() {
        return colors.stream().allMatch(c -> c != null);
    }

    /** Same record with a game number. */
    public GameRecord withId(int newId) {
        return new GameRecord(newId, endedAt, difficulty, durationSeconds, places, colors, computers);
    }
}
