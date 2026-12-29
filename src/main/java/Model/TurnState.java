package Model;

import java.util.List;

/** Where a {@link Game} stands: whose turn it is, what the game waits for and what the last roll still gives. */
final class TurnState {
    /** The place of the current player in the turn order. */
    int current;
    TurnPhase phase = TurnPhase.ROLL;
    /** The last roll of this turn, or null before the first one. */
    DiceRoll lastRoll;
    boolean lastRollWasBonus;
    List<Move> legalMoves = List.of();
    List<Piece> pushTargets = List.of();
    /** The current player rolls again after this move. */
    boolean extraRoll;
    /** Sixes the current player rolled one after another this turn (P-DIC-6). */
    int sixesInRow;
    /** Surprise extra rolls the current player still has (P-SUR-1 f). */
    int bonusRolls;
    /** The open question and the piece it is about, or null. */
    Question question;
    Piece questionPiece;

    /** The turn goes to somebody else: nothing is left of the rolls before. */
    void clearRolls() {
        extraRoll = false;
        sixesInRow = 0;
        bonusRolls = 0;
        legalMoves = List.of();
        lastRoll = null;
    }
}
