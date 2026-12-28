package Model;

import java.util.List;
import java.util.Set;

/** Observer for The Hunt, like {@link GameListener} for the normal game. A path has every square, the first one included. */
public interface HuntListener {
    default void turnStarted(Player player) { }

    default void rolled(Player player, int die) { }

    default void pieceMoved(Piece piece, List<Integer> path) { }

    default void questionAsked(Player player, Question question) { }

    default void answered(Player player, Question question, int chosen, boolean correct) { }

    /** A right answer hurt the alligator. */
    default void wounded(Player player, int hits, int lifeLeft) { }

    /** It walked round the board, clockwise, from this side on. */
    default void walked(int from, int sides) { }

    /** A player pushed a friend into the bite: the two pieces changed places. The bite comes after it. */
    default void betrayed(Piece saved, Piece pushed) { }

    /** It bit this piece, which stood on this square. */
    default void eaten(Piece piece, int square) { }

    /** It spat this piece out, back onto its start square. */
    default void rescued(Piece piece, int square) { }

    /** A new stage: these squares are under water, or broken, from now on. */
    default void stageChanged(HuntStage stage, Set<Integer> squares) { }

    /** @param perfect won without losing a single piece */
    default void ended(boolean won, boolean perfect) { }

    default void phaseChanged(HuntPhase phase) { }
}
