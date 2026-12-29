package Model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Things that must be true after every single action, checked in random games of every level. */
class GameInvariantsTest {
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void everyActionLeavesALegalGame(Difficulty difficulty) {
        for (int seed = 0; seed < 40; seed++) {
            Random random = new Random(seed);
            GameConfig.Builder setup = GameConfig.builder().difficulty(difficulty);
            for (int p = 0; p < 2 + seed % 3; p++) {
                setup.seat("Player " + (p + 1), PlayerColor.values()[p]);
            }
            Game game = new Game(setup.build(), BoardFactory.create(difficulty, random), random);
            game.useQuestions(new QuestionDeck(DefaultQuestions::all, random));
            game.addListener(new GameListener() {
                @Override
                public void pieceMoved(Piece piece, int from, int to) {
                    assertEquals(to, piece.position(), "the screen is told where the piece really is");
                    assertTrue(from != to, "no move without moving");
                }

                @Override
                public void captured(Piece attacker, Piece victim) {
                    assertTrue(victim.inCastle(), "a captured piece is in its castle");
                    assertTrue(attacker.color() != victim.color(), "nobody captures their own piece");
                }
            });
            game.start();
            for (int step = 0; step < 100_000 && game.phase() != TurnPhase.GAME_OVER; step++) {
                switch (game.phase()) {
                    case ROLL -> game.roll();
                    case CHOOSE_MOVE -> game.play(game.legalMoves().get(random.nextInt(game.legalMoves().size())));
                    case ANSWER_QUESTION -> game.answer(random.nextInt(5) - 1);
                    case CHOOSE_PUSH_TARGET -> game.pushBack(game.pushTargets().get(random.nextInt(game.pushTargets().size())));
                    default -> { }
                }
                check(game, difficulty + " seed " + seed + " step " + step);
            }
            assertEquals(TurnPhase.GAME_OVER, game.phase());
        }
    }

    private static void check(Game game, String where) {
        int finish = game.board().finishIndex();
        Set<Integer> ranks = new HashSet<>();
        for (Player player : game.players()) {
            assertEquals(Player.PIECES, player.pieces().size(), where);
            for (Piece piece : player.pieces()) {
                assertTrue(piece.position() == Piece.IN_CASTLE || piece.position() >= 0 && piece.position() <= finish,
                        where + ": " + piece + " at " + piece.position());
            }
            if (player.rank() > 0) {
                assertTrue(ranks.add(player.rank()), where + ": two players in place " + player.rank());
            }
        }
        if (game.phase() == TurnPhase.CHOOSE_MOVE) {
            assertFalse(game.legalMoves().isEmpty(), where + ": nothing to choose");
            for (Move move : game.legalMoves()) {
                assertEquals(game.currentPlayer().color(), move.piece().color(), where);
            }
        }
    }
}
