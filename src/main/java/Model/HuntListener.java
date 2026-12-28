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

    /** The round is over and the player of the alligator has so many choices. */
    default void alligatorTurn(Alligator alligator, int choices) { }

    /** It went under water: nobody sees on which side it is. */
    default void dived() { }

    /** It came up again on this side. */
    default void surfaced(int side) { }

    /** It walked round the board from this side on: so many sides clockwise, or -1 for one side back. */
    default void walked(int from, int sides) { }

    /** A player pushed a friend into the bite: the two pieces changed places. The bite comes after it. */
    default void betrayed(Piece saved, Piece pushed) { }

    /** It bit this piece, which stood on this square. */
    default void eaten(Piece piece, int square) { }

    /** Time was turned back: the pieces and the alligator are where they were before the last turn. */
    default void turnedBack() { }

    /** It spat this piece out, back onto its start square. */
    default void rescued(Piece piece, int square) { }

    /** A new stage: these squares are under water, or broken, from now on. */
    default void stageChanged(HuntStage stage, Set<Integer> squares) { }

    /** @param perfect won without losing a single piece */
    default void ended(boolean won, boolean perfect) { }

    default void phaseChanged(HuntPhase phase) { }
}
