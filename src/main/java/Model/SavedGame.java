package Model;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A game as it is kept on the disk: everything needed to go on from the same moment. It is plain data;
 * {@link Game#snapshot()} makes it and {@link Game#restore} builds the game again and checks every value.
 *
 * <p>The open question is kept only by its number, so no question or right answer is written outside the bank.
 *
 * @param specials   the random squares of this board (P-BRD-5)
 * @param current    index of the player whose turn it is
 * @param lastRoll   the roll the player still has to use, or null
 * @param question   number of the open question, or 0
 * @param questionBy number (0-3) of the piece that stands on the question square, or -1
 * @param asked      the questions this game already asked, by level
 * @param log        the last lines of the game log
 * @param powers     the powers of the guardians, or null in a normal game
 * @param duel       what is with the last duel, or null in a normal game
 */
public record SavedGame(Difficulty difficulty, long playedMillis, List<Seat> seats, List<Special> specials,
                        int current, TurnPhase phase, int sixesInRow, int bonusRolls, boolean extraRoll,
                        DiceRoll lastRoll, boolean lastRollWasBonus, int question, int questionBy,
                        Map<QuestionLevel, Set<Integer>> asked, List<String> log, Powers powers, Duel duel,
                        boolean teams) {

    /** A game in which everybody plays alone. */
    public SavedGame(Difficulty difficulty, long playedMillis, List<Seat> seats, List<Special> specials,
                     int current, TurnPhase phase, int sixesInRow, int bonusRolls, boolean extraRoll,
                     DiceRoll lastRoll, boolean lastRollWasBonus, int question, int questionBy,
                     Map<QuestionLevel, Set<Integer>> asked, List<String> log, Powers powers, Duel duel) {
        this(difficulty, playedMillis, seats, specials, current, phase, sixesInRow, bonusRolls, extraRoll, lastRoll,
                lastRollWasBonus, question, questionBy, asked, log, powers, duel, false);
    }

    /** A normal game, without powers and without a duel. */
    public SavedGame(Difficulty difficulty, long playedMillis, List<Seat> seats, List<Special> specials,
                     int current, TurnPhase phase, int sixesInRow, int bonusRolls, boolean extraRoll,
                     DiceRoll lastRoll, boolean lastRollWasBonus, int question, int questionBy,
                     Map<QuestionLevel, Set<Integer>> asked, List<String> log) {
        this(difficulty, playedMillis, seats, specials, current, phase, sixesInRow, bonusRolls, extraRoll, lastRoll,
                lastRollWasBonus, question, questionBy, asked, log, null, null);
    }

    /** A Blitz game has two pieces each, so nothing more has to be written down for it. */
    public boolean isBlitz() {
        return !seats.isEmpty() && seats.get(0).pieces().size() == Player.BLITZ_PIECES;
    }

    /** Who still has a power; {@code shielded} is the number (0-3) of the piece with the shield, or -1. */
    public record Powers(Map<PlayerColor, Model.Powers.State> states, int shielded) { }

    /** The last duel: {@code out} answered wrong in it, {@code goesOn} has the turn after the extra roll (or -1). */
    public record Duel(boolean on, boolean over, Set<PlayerColor> out, int goesOn) { }

    /** One player: {@code pieces} are the positions on the route (four, or two in Blitz), {@code rank} is 0 while still playing,
     * and {@code style} is the character of a computer. */
    public record Seat(String name, PlayerColor color, boolean computer, int rank, boolean skipsTurn,
                       List<Integer> pieces, BotStyle style) {
        public Seat(String name, PlayerColor color, boolean computer, int rank, boolean skipsTurn,
                    List<Integer> pieces) {
            this(name, color, computer, rank, skipsTurn, pieces, BotStyle.NORMAL);
        }
    }

    /** A safe, question or surprise square; {@code level} only for a question. */
    public record Special(int row, int col, SquareType type, QuestionLevel level) { }
}
