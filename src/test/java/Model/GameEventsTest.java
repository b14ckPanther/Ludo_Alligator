package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the screens are told, and in which order (Observer): a missing event would leave a wrong picture. */
class GameEventsTest {
    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> events = new ArrayList<>();
    private Game game;
    private Player red;
    private Player green;

    @BeforeEach
    void setUp() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Nour", PlayerColor.RED).seat("Aya", PlayerColor.GREEN).build();
        game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random() {
            @Override
            public int nextInt(int bound) {
                return dice.isEmpty() ? 0 : dice.poll();
            }
        });
        game.addListener(new GameListener() {
            @Override public void turnStarted(Player p) { events.add("turn " + p.name()); }
            @Override public void rolled(Player p, DiceRoll r) { events.add("rolled " + r.step()); }
            @Override public void pieceMoved(Piece p, int from, int to) { events.add("moved " + from + ">" + to); }
            @Override public void captured(Piece a, Piece v) { events.add(a.color() + " captured " + v.color()); }
            @Override public void playerFinished(Player p, int rank) { events.add(p.name() + " place " + rank); }
            @Override public void gameOver(List<Player> ranking) { events.add("over " + ranking.get(0).name()); }
            @Override public void noMove(Player p, String reason) { events.add("no move"); }
        });
        red = game.players().get(0);
        green = game.players().get(1);
    }

    @Test
    void aRollWithoutAMoveIsToldBeforeTheNextTurn() {
        game.start();
        dice.add(2);
        game.roll();
        assertEquals(List.of("turn Nour", "rolled 3", "no move", "turn Aya"), events);
    }

    @Test
    void aCaptureIsToldAfterTheMoveAndThenThePieceGoesHome() {
        List<Square> route = game.board().route(PlayerColor.RED);
        int at = 0;
        int there = -1;
        for (int i = 5; i < game.board().homeColumnStart() && there < 1; i++) {
            if (route.get(i).type() == SquareType.NORMAL) {
                at = i;
                there = game.board().route(PlayerColor.GREEN).indexOf(route.get(i));
            }
        }
        assertTrue(there > 0);
        red.pieces().get(0).moveTo(at - 2);
        green.pieces().get(0).moveTo(there);
        game.start();
        dice.add(1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(List.of("turn Nour", "rolled 2", "moved " + (at - 2) + ">" + at, "RED captured GREEN",
                "moved " + there + ">" + Piece.IN_CASTLE, "turn Aya"), events);
        assertTrue(green.pieces().get(0).inCastle());
    }

    @Test
    void theLastPieceHomeEndsAGameOfTwo() {
        int finish = game.board().finishIndex();
        for (int i = 0; i < 3; i++) {
            red.pieces().get(i).moveTo(finish);
        }
        red.pieces().get(3).moveTo(finish - 2);
        game.start();
        dice.add(1);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(TurnPhase.GAME_OVER, game.phase());
        assertEquals(List.of("Nour place 1", "over Nour"), events.stream().filter(e -> e.startsWith("Nour") || e.startsWith("over")).toList());
        assertEquals(List.of(red, green), game.ranking());
        assertEquals(2, green.rank());
    }
}
