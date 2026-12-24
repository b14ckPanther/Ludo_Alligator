package Model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * "Who starts first": before the game every player rolls one die and the
 * highest number starts. If the highest number is tied, only the tied players
 * roll again, until one of them wins.
 *
 * <p>It is a step of its own before the game, so the rules of a turn
 * in {@link Game} don't know about it. A six gives nothing extra here.
 */
public final class StartRoll {
    private List<Player> rolling;
    private final Map<Player, Integer> rolls = new HashMap<>();
    private int next;

    /** The players, in the order they roll. */
    public StartRoll(List<Player> players) {
        this.rolling = List.copyOf(players);
    }

    /** Who rolls now, or null when everyone in this round has rolled. */
    public Player current() {
        return roundDone() ? null : rolling.get(next);
    }

    /** Rolls for the current player and returns the number. */
    public int roll(Random random) {
        if (roundDone()) {
            throw new IllegalStateException("Everyone has rolled in this round");
        }
        int number = DiceStrategy.stepDie(random);
        rolls.put(rolling.get(next++), number);
        return number;
    }

    public boolean roundDone() {
        return next == rolling.size();
    }

    /** The players with the highest number of this round. More than one means a tie. */
    public List<Player> leaders() {
        int best = rolling.stream().mapToInt(p -> rolls.getOrDefault(p, 0)).max().orElse(0);
        return best == 0 ? List.of() : rolling.stream().filter(p -> rolls.getOrDefault(p, 0) == best).toList();
    }

    /** The player who starts the game, or null if the round isn't over or ended in a tie. */
    public Player winner() {
        List<Player> leaders = leaders();
        return roundDone() && leaders.size() == 1 ? leaders.get(0) : null;
    }

    /** Starts a new round after a tie, with the tied players only. */
    public void rollAgain() {
        if (!roundDone() || winner() != null) {
            throw new IllegalStateException("There is no tie to break");
        }
        rolling = leaders();
        rolling.forEach(rolls::remove);
        next = 0;
    }

    /** True if the player can still win, false after losing a round. */
    public boolean isIn(Player player) {
        return rolling.contains(player);
    }

    /** The player's last number, or null if the player hasn't rolled in this round yet. */
    public Integer rollOf(Player player) {
        return rolls.get(player);
    }
}
