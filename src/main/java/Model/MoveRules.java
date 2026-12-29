package Model;

import java.util.ArrayList;
import java.util.List;

/**
 * The movement rules (P-MOV): which moves a roll allows, where a piece stops
 * before a Double Block and why nothing can move. It only looks at the board
 * and the pieces; {@link Game} is the one that moves them.
 */
final class MoveRules {
    /** Less than every place on the board. */
    private static final int NO_MOVE = -2;

    private final Board board;
    private final List<Player> players;
    private final Teams teams;

    /** @param players the players of the running game; their pieces are read at every call */
    MoveRules(Board board, List<Player> players, Teams teams) {
        this.board = board;
        this.players = players;
        this.teams = teams;
    }

    /** The square a piece stands on, or null while it is in the castle. */
    Square squareOf(Piece piece) {
        return piece.inCastle() ? null : board.route(piece.color()).get(piece.position());
    }

    boolean isFinished(Piece piece) {
        return piece.position() == board.finishIndex();
    }

    /** True if the piece is in its home column (between the arrow and the finish). */
    private boolean inHomeColumn(Piece piece) {
        return piece.position() >= board.homeColumnStart() && !isFinished(piece);
    }

    /** All pieces standing on this square right now (not in a castle, not finished). */
    List<Piece> piecesOn(Square square) {
        List<Piece> result = new ArrayList<>();
        for (Player p : players) {
            for (Piece piece : p.pieces()) {
                if (!isFinished(piece) && squareOf(piece) == square) {
                    result.add(piece);
                }
            }
        }
        return result;
    }

    /** True if two or more pieces of one other color, or of the other team, stand on this square (a block, P-MOV-6). */
    boolean hasOpponentBlock(Square square, PlayerColor mine) {
        if (square.type() == SquareType.FINISH) {
            return false;
        }
        for (Player p : players) {
            if (!teams.together(p.color(), mine)
                    && piecesOn(square).stream().filter(x -> teams.together(x.color(), p.color())).count() >= 2) {
                return true;
            }
        }
        return false;
    }

    /**
     * All moves the player can make with this roll.
     * <ul>
     *   <li>P-MOV-1: a piece leaves the castle only on a six, onto its start square.
     *       The player may also use the six for a piece that is already out.</li>
     *   <li>P-MOV-2: a piece on the track moves exactly the movement value.</li>
     *   <li>P-MOV-3: a piece in its home column moves by the step die only.</li>
     *   <li>P-MOV-4: a move that would go past the finish is not allowed.</li>
     *   <li>P-MOV-6: a piece may not land on or pass an opponent's Double Block.</li>
     *   <li>P-MOV-7: if that leaves no move at all, a blocked piece stops on the
     *       square before the block.</li>
     *   <li>P-MOV-8: no piece comes out while an opponent's block is on the start square.</li>
     * </ul>
     */
    List<Move> findLegalMoves(Player player, DiceRoll roll) {
        Trace.here();
        List<Move> moves = new ArrayList<>();
        boolean startBlocked = hasOpponentBlock(board.route(player.color()).get(0), player.color());
        for (Piece piece : player.pieces()) {
            if (piece.inCastle()) {
                if (roll.isSix() && !startBlocked) {
                    moves.add(new Move(piece, Piece.IN_CASTLE, 0));
                }
            } else {
                int target = piece.position() + stepsFor(piece, roll);
                if (furthestStop(piece, roll) == target) {
                    moves.add(new Move(piece, piece.position(), target));
                }
            }
        }
        return moves.isEmpty() ? movesUpToBlocks(player, roll) : moves;
    }

    /** P-MOV-7: every piece that is stopped by a block goes to the square before it. */
    private List<Move> movesUpToBlocks(Player player, DiceRoll roll) {
        List<Move> moves = new ArrayList<>();
        for (Piece piece : player.pieces()) {
            int stop = piece.inCastle() ? NO_MOVE : furthestStop(piece, roll);
            if (stop > piece.position()) {
                moves.add(new Move(piece, piece.position(), stop));
            }
        }
        return moves;
    }

    /** Where this roll brings a piece that is out, up to an opponent block, or {@link #NO_MOVE} if it can't be used. */
    private int furthestStop(Piece piece, DiceRoll roll) {
        int steps = stepsFor(piece, roll);
        if (isFinished(piece) || steps <= 0 || piece.position() + steps > board.finishIndex()) {
            return NO_MOVE;
        }
        return lastFreeIndex(piece, steps);
    }

    /** How far a roll moves this piece: in the home column only the step die counts (P-MOV-3). */
    private int stepsFor(Piece piece, DiceRoll roll) {
        return inHomeColumn(piece) ? roll.step() : roll.moveSteps();
    }

    /** The furthest route index up to {@code steps} ahead that is before any opponent block. */
    private int lastFreeIndex(Piece piece, int steps) {
        List<Square> route = board.route(piece.color());
        int reached = piece.position();
        for (int i = piece.position() + 1; i <= piece.position() + steps; i++) {
            if (hasOpponentBlock(route.get(i), piece.color())) {
                break;
            }
            reached = i;
        }
        return reached;
    }

    /**
     * Where a question move ends (P-QUE-6). It goes square by square and stops
     * before an opponent block, never goes back past the start square, and
     * doesn't happen at all if it would pass the finish.
     *
     * @param delta squares to move, positive forward, negative back
     * @return the new route index, or the old one if the piece can't move
     */
    int shiftTarget(Piece piece, int delta) {
        int from = piece.position();
        int target = from + delta;
        if (target > board.finishIndex()) {
            return from;
        }
        target = Math.max(0, target);
        int dir = Integer.signum(target - from);
        int at = from;
        while (at != target) {
            Square next = board.route(piece.color()).get(at + dir);
            if (hasOpponentBlock(next, piece.color())) {
                break;
            }
            at += dir;
        }
        return at;
    }

    /** Why this roll moves nothing, in words for the log (P-DIC-7). */
    String noMoveReason(Player player, DiceRoll roll) {
        return noMoveReason(player.name(), player, roll);
    }

    /** @param name who rolled: with teams it can be the partner of the player with these pieces */
    String noMoveReason(String name, Player player, DiceRoll roll) {
        boolean noneOnBoard = player.pieces().stream().allMatch(p -> p.inCastle() || isFinished(p));
        if (noneOnBoard && !roll.isSix()) {
            return name + " needs a six to leave the castle";
        }
        if (roll.hasMultiplier() && roll.moveSteps() == 0 && !roll.isSix()
                && player.pieces().stream().noneMatch(this::inHomeColumn)) {
            return name + " rolled a 1 on the " + roll.kind().label() + " die, so nothing moves (x0)";
        }
        boolean startBlocked = hasOpponentBlock(board.route(player.color()).get(0), player.color());
        if (noneOnBoard && startBlocked) {
            return name + " can't come out, a Double Block stands on the start square";
        }
        if (player.pieces().stream().anyMatch(p -> !p.inCastle() && !isFinished(p)
                && stepsFor(p, roll) > 0 && lastFreeIndex(p, 1) == p.position())) {
            return name + " can't move, a Double Block is right in front";
        }
        // the pieces that are out would all go past the finish
        return name + " can't move with " + roll + ", it would go past the finish";
    }
}
