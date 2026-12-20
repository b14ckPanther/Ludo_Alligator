package View.screens;

import Model.GameRecord;
import Model.PlayerColor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers on top of the game history, for the games that are shown:
 * how many, their average length, who won the most of them (with the color
 * of that player's last win) and the shortest game.
 *
 * @param games       number of games
 * @param average     average length in seconds, 0 without games
 * @param topWinner   the name with the most wins, null without games
 * @param topWins     how many games that player won
 * @param winnerColor the color of the top winner's latest win, null for old rows without colors
 * @param fastest     the shortest game in seconds, -1 without games
 */
record HistoryStats(int games, long average, String topWinner, int topWins, PlayerColor winnerColor, long fastest) {

    static final HistoryStats NONE = new HistoryStats(0, 0, null, 0, null, -1);

    /**
     * @param records the shown games, newest first; on a tie in wins the
     *                player who reached that number first stays on top
     */
    static HistoryStats of(List<GameRecord> records) {
        if (records.isEmpty()) {
            return NONE;
        }
        long total = 0;
        long fastest = Long.MAX_VALUE;
        Map<String, Integer> wins = new HashMap<>();
        Map<String, PlayerColor> color = new HashMap<>();
        String top = null;
        int topWins = 0;
        // oldest first, so a tie goes to who got there first, and the last color seen is the latest
        for (int i = records.size() - 1; i >= 0; i--) {
            GameRecord r = records.get(i);
            total += r.durationSeconds();
            fastest = Math.min(fastest, r.durationSeconds());
            String winner = r.places().get(0);
            int n = wins.merge(winner, 1, Integer::sum);
            if (r.colors().get(0) != null) {
                color.put(winner, r.colors().get(0));
            }
            if (n > topWins) {
                top = winner;
                topWins = n;
            }
        }
        return new HistoryStats(records.size(), total / records.size(), top, topWins, color.get(top), fastest);
    }
}
