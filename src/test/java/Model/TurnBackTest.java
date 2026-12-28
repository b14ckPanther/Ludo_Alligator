package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Turning back time in The Hunt: when it is possible, what it undoes, and that it happens only once. */
class TurnBackTest {
    private static final int WRONG = 1;

    private static Hunt hunt(int team, long seed) {
        Random random = new Random(seed);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        List<GameConfig.Seat> seats = Arrays.stream(PlayerColor.values()).limit(team)
                .map(c -> new GameConfig.Seat(c.name(), c, false)).toList();
        return new Hunt(seats, new QuestionDeck(() -> bank, random), random);
    }

    private static Hunt withClock(int team, long seed) {
        Hunt hunt = hunt(team, seed);
        hunt.allowTurningBack();
        hunt.start();
        return hunt;
    }

    private static void step(Hunt hunt, int answer) {
        switch (hunt.phase()) {
            case ROLL -> hunt.roll();
            case MOVE -> hunt.move(hunt.movable().get(0));
            case ANSWER -> hunt.answer(answer);
            case BETRAY -> hunt.takeBite();
            default -> throw new IllegalStateException("Nobody plays in " + hunt.phase());
        }
    }

    private static String look(Hunt hunt) {
        return hunt.players().stream().map(p -> Hunt.pieces(p).stream().map(Piece::position).toList()).toList()
                + " side " + hunt.side() + " " + hunt.currentPlayer().name() + " life " + hunt.life()
                + " " + hunt.flooded() + hunt.broken();
    }

    /** Plays wrong answers until time can be turned back, and returns how it was before that turn. */
    private static String untilBite(Hunt hunt) {
        String before = look(hunt);
        for (int i = 0; i < 400 && !hunt.canTurnBack(); i++) {
            if (hunt.phase() == HuntPhase.ROLL) {
                before = look(hunt);
            }
            step(hunt, WRONG);
        }
        assertTrue(hunt.canTurnBack());
        return before;
    }

    @Test
    void everythingIsAsBeforeTheTurnWithTheBite() {
        for (int seed = 0; seed < 40; seed++) {
            Hunt hunt = withClock(3, seed);
            String before = untilBite(hunt);
            assertFalse(before.equals(look(hunt)), "a bite changes something");

            hunt.turnBack();

            assertEquals(before, look(hunt));
            assertEquals(HuntPhase.ROLL, hunt.phase());
        }
    }

    @Test
    void thereIsNothingToUndoBeforeABite() {
        Hunt hunt = withClock(2, 1);
        assertTrue(hunt.hasClock());
        assertFalse(hunt.canTurnBack());
        assertThrows(IllegalStateException.class, hunt::turnBack);
        assertThrows(IllegalStateException.class, hunt::acceptLoss);
    }

    @Test
    void theNextRollIsTooLate() {
        Hunt hunt = withClock(3, 2);
        untilBite(hunt);
        hunt.roll();
        assertFalse(hunt.canTurnBack());
        assertThrows(IllegalStateException.class, hunt::turnBack);
        assertTrue(hunt.hasClock(), "it can still be used after another bite");
    }

    @Test
    void aTurnWithoutABiteCannotBeUndone() {
        for (int seed = 0; seed < 30; seed++) {
            Hunt hunt = withClock(3, seed);
            for (int i = 0; i < 9 && hunt.phase() != HuntPhase.OVER; i++) {
                step(hunt, 0);
                assertFalse(hunt.canTurnBack());
            }
        }
    }

    @Test
    void itWorksOnlyOnce() {
        Hunt hunt = withClock(3, 3);
        untilBite(hunt);
        hunt.turnBack();
        assertFalse(hunt.hasClock());
        while (hunt.phase() != HuntPhase.OVER) {
            step(hunt, WRONG);
            assertFalse(hunt.canTurnBack());
        }
    }

    @Test
    void withoutTheClockTheLastBiteEndsTheHunt() {
        Hunt hunt = hunt(1, 4);
        hunt.start();
        assertFalse(hunt.hasClock());
        while (hunt.phase() != HuntPhase.OVER) {
            step(hunt, WRONG);
            assertFalse(hunt.canTurnBack());
        }
    }

    /** A hunt in which only the last bite is left to undo. */
    private static Hunt lastBite(List<String> heard) {
        Hunt hunt = withClock(1, 5);
        hunt.addListener(new HuntListener() {
            @Override
            public void ended(boolean won, boolean perfect) {
                heard.add(won ? "won" : "lost");
            }

            @Override
            public void turnedBack() {
                heard.add("back");
            }

            @Override
            public void turnStarted(Player player) {
                heard.add("turn");
            }
        });
        while (hunt.phase() != HuntPhase.LAST_CHANCE) {
            step(hunt, WRONG);
        }
        heard.clear();
        return hunt;
    }

    @Test
    void theLastBiteCanBeUndoneToo() {
        List<String> heard = new ArrayList<>();
        Hunt hunt = lastBite(heard);
        assertTrue(hunt.canTurnBack());
        assertTrue(Hunt.pieces(hunt.currentPlayer()).stream().noneMatch(hunt::isAlive));

        hunt.turnBack();

        assertEquals(List.of("back", "turn"), heard);
        assertEquals(1, Hunt.pieces(hunt.currentPlayer()).stream().filter(hunt::isAlive).count());
        assertEquals(HuntPhase.ROLL, hunt.phase());
    }

    @Test
    void theTeamCanAcceptTheLoss() {
        List<String> heard = new ArrayList<>();
        Hunt hunt = lastBite(heard);
        hunt.acceptLoss();
        assertEquals(List.of("lost"), heard);
        assertEquals(HuntPhase.OVER, hunt.phase());
        assertFalse(hunt.canTurnBack());
    }

    @Test
    void aBiteThatNeverHappenedDoesNotCostThePerfectEnd() {
        Hunt hunt = withClock(3, 6);
        boolean[] perfect = {false};
        hunt.addListener(new HuntListener() {
            @Override
            public void ended(boolean won, boolean all) {
                perfect[0] = won && all;
            }
        });
        untilBite(hunt);
        hunt.turnBack();
        while (hunt.phase() != HuntPhase.OVER) {
            step(hunt, 0);
        }
        assertTrue(perfect[0]);
    }

    @Test
    void anUndonePieceIsNotRescuedAgain() {
        Hunt hunt = withClock(3, 7);
        List<Piece> rescued = new ArrayList<>();
        hunt.addListener(new HuntListener() {
            @Override
            public void rescued(Piece piece, int square) {
                rescued.add(piece);
            }
        });
        untilBite(hunt);
        hunt.turnBack();
        while (hunt.phase() != HuntPhase.OVER) {
            step(hunt, 0);
        }
        assertEquals(List.of(), rescued);
    }

    @Test
    void anUndoneBetrayalCanBeDoneAgain() {
        for (int seed = 0; seed < 200; seed++) {
            Hunt hunt = hunt(3, seed);
            hunt.allowTurningBack();
            hunt.allowBetrayal();
            hunt.start();
            while (hunt.phase() != HuntPhase.BETRAY && hunt.phase() != HuntPhase.OVER && !hunt.canTurnBack()) {
                step(hunt, WRONG);
            }
            if (hunt.phase() != HuntPhase.BETRAY) {
                continue;
            }
            assertFalse(hunt.canTurnBack(), "the bite is not over");
            Player traitor = hunt.ownerOf(hunt.threatened());
            hunt.betray(hunt.betrayable().get(0));
            hunt.turnBack();
            for (int i = 0; i < 300 && hunt.phase() != HuntPhase.OVER; i++) {
                if (hunt.phase() == HuntPhase.BETRAY && hunt.ownerOf(hunt.threatened()) == traitor) {
                    return;
                }
                step(hunt, WRONG);
            }
        }
        throw new AssertionError("The traitor was never asked again");
    }

    @Test
    void theSamePlayerRollsAgain() {
        Hunt hunt = withClock(4, 8);
        Player[] last = {null};
        while (!hunt.canTurnBack()) {
            last[0] = hunt.currentPlayer();
            step(hunt, WRONG);
        }
        hunt.turnBack();
        assertSame(last[0], hunt.currentPlayer());
    }

    @Test
    void thereIsNoClockWhenAPlayerIsTheAlligator() {
        Hunt hunt = hunt(2, 9);
        hunt.allowTurningBack();
        hunt.playedBy(new Alligator("Lama", false));
        hunt.start();
        assertFalse(hunt.hasClock());
        while (hunt.phase() != HuntPhase.OVER) {
            if (hunt.phase() == HuntPhase.ALLIGATOR) {
                if (hunt.biteable().isEmpty()) {
                    hunt.walkOneSide(true);
                } else {
                    hunt.bitePiece(hunt.biteable().get(0));
                }
            } else {
                step(hunt, WRONG);
            }
            assertFalse(hunt.canTurnBack());
        }
    }
}
