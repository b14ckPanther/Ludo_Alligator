package Model;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * What a computer player decides (US-19). Every legal move gets a score
 * from a few simple rules (finish, capture, safety, danger), and the best
 * one is played. A little randomness keeps two computers from always
 * playing the same way.
 *
 * <p>It only reads the game; the controller plays the chosen move, so the
 * same rules apply to people and computers.
 */
public final class ComputerPlayer {
    /** Chance to know the answer, by question level. */
    static final double KNOWS_EASY = 0.85;
    static final double KNOWS_MEDIUM = 0.65;
    static final double KNOWS_HARD = 0.45;

    private final Random random;

    public ComputerPlayer(Random random) {
        this.random = random;
    }

    /** The best of the legal moves. */
    public Move chooseMove(Game game, List<Move> moves) {
        if (moves.isEmpty()) {
            throw new IllegalArgumentException("There is no move to choose");
        }
        return moves.stream().max(Comparator.comparingDouble(m -> score(game, m))).orElseThrow();
    }

    /**
     * Higher is better: reaching the finish, capturing, leaving the castle,
     * landing on a safe or home square, getting away from danger.
     * Landing where an opponent can capture next turn counts against it.
     */
    double score(Game game, Move move) {
        Board board = game.board();
        List<Square> route = board.route(move.piece().color());
        Square target = route.get(move.to());
        double score = random.nextDouble() * 0.5;
        if (move.to() == board.finishIndex()) {
            score += 100;
        }
        if (move.isEnter()) {
            score += 40;
        }
        if (target.isProtected()) {
            score += 15;
        } else {
            long victims = game.piecesOn(target).stream()
                    .filter(p -> p.color() != move.piece().color()).count();
            score += victims == 1 ? 60 : 0;
        }
        if (target.type() == SquareType.HOME) {
            score += 20;
        }
        if (target.type() == SquareType.SURPRISE) {
            score += 8;
        }
        if (inDanger(game, move.piece().color(), target)) {
            score -= 30;
        }
        if (!move.isEnter() && inDanger(game, move.piece().color(), route.get(move.from()))) {
            score += 20;
        }
        return score + move.to() * 0.1;
    }

    /** True if an opponent piece is 1 to 6 squares behind this unprotected square. */
    boolean inDanger(Game game, PlayerColor me, Square square) {
        if (square.isProtected() || !square.isTrack()) {
            return false;
        }
        for (Player other : game.players()) {
            if (other.color() == me) {
                continue;
            }
            int at = game.board().route(other.color()).indexOf(square);
            for (Piece piece : other.pieces()) {
                if (at >= 0 && !piece.inCastle() && piece.position() < at && at - piece.position() <= 6) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The answer it gives: right with a chance that drops with the level, otherwise a wrong one. */
    public int answer(Question question) {
        double knows = switch (question.level()) {
            case EASY -> KNOWS_EASY;
            case MEDIUM -> KNOWS_MEDIUM;
            case HARD -> KNOWS_HARD;
        };
        if (random.nextDouble() < knows) {
            return question.correctIndex();
        }
        int wrong = random.nextInt(Question.ANSWERS - 1);
        return wrong >= question.correctIndex() ? wrong + 1 : wrong;
    }

    /** The piece it moves in The Hunt: to a safe square if it can, and else to the side with the biggest wound. */
    public Piece choosePiece(Hunt hunt) {
        return hunt.movable().stream().max(Comparator.comparingInt(piece -> {
            List<Integer> path = hunt.path(piece);
            int to = path.get(path.size() - 1);
            return (hunt.isSafe(to) ? 3 : 0) + hunt.levelAt(to).steps();
        })).orElseThrow();
    }

    /** What it does as the alligator: bite if it can, else go where the pieces are. Hurt, it dives now and then. */
    public AlligatorMove chooseAlligatorMove(Hunt hunt) {
        Set<AlligatorMove> moves = hunt.alligatorMoves();
        if (moves.contains(AlligatorMove.BITE)) {
            return AlligatorMove.BITE;
        }
        int on = hunt.preyOn(Math.floorMod(hunt.side() + 1, Hunt.SIDES));
        int back = hunt.preyOn(Math.floorMod(hunt.side() - 1, Hunt.SIDES));
        if (hunt.choices() == 1 && hunt.stage() != HuntStage.CALM && moves.contains(AlligatorMove.DIVE)
                && random.nextInt(3) == 0) {
            return AlligatorMove.DIVE;
        }
        return on >= back ? AlligatorMove.WALK_ON : AlligatorMove.WALK_BACK;
    }

    /** The piece it bites as the alligator: from the player who has the most left. */
    public Piece chooseBite(Hunt hunt) {
        return hunt.biteable().stream().max(Comparator.comparingLong(piece ->
                Hunt.pieces(hunt.ownerOf(piece)).stream().filter(hunt::isAlive).count())).orElseThrow();
    }

    /** Where it comes up as the alligator: where the most pieces are. */
    public int chooseSide(Hunt hunt) {
        return IntStream.range(0, Hunt.SIDES).boxed().max(Comparator.comparingInt(hunt::preyOn)).orElseThrow();
    }

    /** For a push-back surprise: the opponent piece closest to its finish. */
    public Piece choosePushTarget(List<Piece> targets) {
        return targets.stream().max(Comparator.comparingInt(Piece::position)).orElseThrow();
    }
}
