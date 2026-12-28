package Model;

import java.util.List;
import java.util.Optional;

/**
 * How one computer character thinks (Strategy pattern, like {@link DiceStrategy}). The computer player asks it for
 * every legal move and plays the one with the highest score.
 */
interface MoveStrategy {
    double score(Game game, Move move);

    /** How much a loss of the way must hurt before the shield is used, as a part of the whole way. */
    default double fear() {
        return 0.06;
    }

    /** How this character uses its power now, or empty to keep it for later. */
    default Optional<PowerUse> power(Game game, List<PowerUse> uses) {
        PowerSense sense = new PowerSense(game, this);
        return switch (uses.get(0).power()) {
            case SHIELD -> sense.shield(uses);
            case TRICK -> sense.trick(uses.get(0));
            case BITE -> sense.bite(uses);
            case REBIRTH -> Optional.empty();
        };
    }

    /** The chance to know the answer to a question of this level. */
    default double knows(QuestionLevel level) {
        return switch (level) {
            case EASY -> ComputerPlayer.KNOWS_EASY;
            case MEDIUM -> ComputerPlayer.KNOWS_MEDIUM;
            case HARD -> ComputerPlayer.KNOWS_HARD;
        };
    }
}
