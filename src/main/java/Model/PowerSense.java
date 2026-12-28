package Model;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** When a computer player uses its power. It only reads the game. */
final class PowerSense {
    /** The shark doesn't come for a piece that has walked less than this. */
    private static final double WORTH = 0.5;
    /** A roll below this part of a usual one is a bad one. */
    private static final double BAD = 0.8;

    private final Game game;
    private final MoveStrategy strategy;

    PowerSense(Game game, MoveStrategy strategy) {
        this.game = game;
        this.strategy = strategy;
    }

    /** After the roll: around the piece that would lose the most, if that is much. */
    Optional<PowerUse> shield(List<PowerUse> uses) {
        if (game.phase() != TurnPhase.CHOOSE_MOVE) {
            return Optional.empty();
        }
        BoardSight sight = new BoardSight(game, best());
        return uses.stream().filter(u -> loss(sight, u.piece()) > strategy.fear())
                .max(Comparator.comparingDouble(u -> loss(sight, u.piece())));
    }

    private static double loss(BoardSight sight, Piece piece) {
        return sight.riskAfter(piece) * sight.progressOf(piece);
    }

    /** Again after a small number that doesn't help. */
    Optional<PowerUse> trick(PowerUse again) {
        DiceRoll roll = game.lastRoll();
        BoardSight sight = new BoardSight(game, best());
        boolean good = roll.isSix() || sight.victim() != null || sight.finishes()
                || roll.moveSteps() >= BAD * usual();
        return good ? Optional.empty() : Optional.of(again);
    }

    /** What the dice of this level give in the middle. */
    private double usual() {
        int faces = game.difficulty().diceStrategy().multiplier().faces();
        return 3.5 * (faces == 0 ? 1 : (faces - 1) / 2.0);
    }

    /** The piece that is closest to its finish, if it has walked enough. */
    Optional<PowerUse> bite(List<PowerUse> uses) {
        return uses.stream().filter(u -> u.piece().position() > WORTH * game.board().finishIndex())
                .max(Comparator.comparingInt(u -> u.piece().position()));
    }

    /** The move this character would play. */
    private Move best() {
        return game.legalMoves().stream().max(Comparator.comparingDouble(m -> strategy.score(game, m))).orElseThrow();
    }
}
