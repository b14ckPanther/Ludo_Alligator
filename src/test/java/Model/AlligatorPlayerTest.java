package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Hunt when a player is the alligator. */
class AlligatorPlayerTest {
    private static final int RIGHT = 0;
    private static final int WRONG = 1;
    private final List<String> seen = new ArrayList<>();

    private Hunt hunt(int team, int seed) {
        Random random = new Random(seed);
        List<GameConfig.Seat> seats = new ArrayList<>();
        for (int i = 0; i < team; i++) {
            seats.add(new GameConfig.Seat("P" + i, PlayerColor.values()[i], true));
        }
        List<Question> bank = new ArrayList<>();
        for (QuestionLevel level : QuestionLevel.values()) {
            bank.add(new Question(level.ordinal() + 1, level, "Testing", "?", List.of("a", "b", "c", "d"), RIGHT));
        }
        Hunt hunt = new Hunt(seats, new QuestionDeck(() -> bank, random), random);
        hunt.playedBy(new Alligator("Sleeman", false));
        hunt.addListener(new HuntListener() {
            @Override
            public void alligatorTurn(Alligator alligator, int choices) {
                seen.add(alligator.name() + " " + choices);
            }

            @Override
            public void walked(int from, int sides) {
                seen.add("walked " + sides);
            }

            @Override
            public void dived() {
                seen.add("dived");
            }

            @Override
            public void surfaced(int side) {
                seen.add("up " + side);
            }

            @Override
            public void eaten(Piece piece, int square) {
                seen.add("eaten");
            }
        });
        hunt.start();
        return hunt;
    }

    /** Plays one round; everybody gives this answer. */
    private static void round(Hunt hunt, int answer) {
        while (hunt.phase() != HuntPhase.ALLIGATOR && hunt.phase() != HuntPhase.OVER) {
            switch (hunt.phase()) {
                case ROLL -> hunt.roll();
                case MOVE -> hunt.move(hunt.movable().get(0));
                default -> hunt.answer(answer);
            }
        }
    }

    /** Goes to a side where it can bite. */
    private static void findPrey(Hunt hunt) {
        for (int i = 0; i < Hunt.SIDES && hunt.biteable().isEmpty(); i++) {
            hunt.walkOneSide(true);
        }
    }

    @Test
    void afterEveryRoundItHasOneChoiceAndOneMoreForEveryWrongAnswer() {
        Hunt hunt = hunt(3, 1);
        round(hunt, RIGHT);
        assertEquals(List.of("Sleeman 1"), seen, "a hit doesn't make it walk away");
        hunt.stay();
        assertFalse(hunt.isAlligatorsTurn());
        assertEquals("P0", hunt.currentPlayer().name());
        round(hunt, WRONG);
        assertEquals(List.of("Sleeman 1", "Sleeman 4"), seen, "a wrong answer makes no bite by itself");
        assertEquals(4, hunt.choices());
        hunt.stay();
        round(hunt, RIGHT);
        assertEquals(1, hunt.choices(), "old wrong answers are forgotten");
    }

    @Test
    void itWalksOnAndBack() {
        Hunt hunt = hunt(2, 2);
        round(hunt, WRONG);
        int side = hunt.side();
        hunt.walkOneSide(true);
        assertEquals((side + 1) % Hunt.SIDES, hunt.side());
        hunt.walkOneSide(false);
        assertEquals(side, hunt.side());
        assertEquals(1, hunt.choices());
        assertEquals(List.of("Sleeman 3", "walked 1", "walked -1"), seen);
        hunt.walkOneSide(false);
        assertSame(HuntPhase.ROLL, hunt.phase(), "the last choice ends its turn");
    }

    @Test
    void itBitesOnlyUnsafePiecesOnItsSide() {
        for (int seed = 0; seed < 40; seed++) {
            Hunt hunt = hunt(4, seed);
            round(hunt, WRONG);
            findPrey(hunt);
            if (hunt.phase() != HuntPhase.ALLIGATOR || hunt.biteable().isEmpty()) {
                continue;
            }
            for (Player player : hunt.players()) {
                for (Piece piece : Hunt.pieces(player)) {
                    boolean can = hunt.isAlive(piece) && hunt.sideOf(piece.position()) == hunt.side()
                            && !hunt.isSafe(piece.position());
                    assertEquals(can, hunt.biteable().contains(piece));
                    if (!can) {
                        assertThrows(IllegalArgumentException.class, () -> hunt.bitePiece(piece));
                    }
                }
            }
            int before = hunt.choices();
            Piece piece = hunt.biteable().get(0);
            hunt.bitePiece(piece);
            assertFalse(hunt.isAlive(piece));
            assertEquals(before - 1, hunt.choices());
        }
    }

    @Test
    void underWaterNobodyKnowsItsSide() {
        Hunt hunt = hunt(2, 3);
        round(hunt, WRONG);
        hunt.dive();
        assertTrue(hunt.isUnder());
        assertSame(HuntPhase.ROLL, hunt.phase(), "its turn is over");
        assertTrue(hunt.biteable().isEmpty());
        for (int square = 0; square < hunt.ring().size(); square++) {
            assertSame(QuestionLevel.EASY, hunt.levelAt(square));
        }
        round(hunt, WRONG);
        assertEquals(EnumSet.noneOf(AlligatorMove.class), hunt.alligatorMoves(), "first it has to come up");
        assertThrows(IllegalStateException.class, hunt::stay);
        assertThrows(IllegalArgumentException.class, () -> hunt.comeUp(4));
        assertThrows(IllegalArgumentException.class, () -> hunt.comeUp(-1));
        hunt.comeUp(2);
        assertEquals(2, hunt.side());
        assertEquals(3, hunt.choices(), "coming up costs nothing");
        assertFalse(hunt.isUnder());
        assertThrows(IllegalArgumentException.class, () -> hunt.comeUp(1), "it is up already");
    }

    @Test
    void itCantDiveTwiceInARow() {
        Hunt hunt = hunt(1, 4);
        round(hunt, RIGHT);
        hunt.dive();
        round(hunt, RIGHT);
        hunt.comeUp(0);
        assertThrows(IllegalStateException.class, hunt::dive);
        hunt.stay();
        round(hunt, RIGHT);
        if (hunt.phase() == HuntPhase.ALLIGATOR) {
            assertTrue(hunt.alligatorMoves().contains(AlligatorMove.DIVE));
        }
    }

    @Test
    void furiousItBitesTwo() {
        int twice = 0;
        for (int seed = 0; seed < 300 && twice == 0; seed++) {
            Hunt hunt = hunt(4, seed);
            while (hunt.stage() != HuntStage.FURIOUS && hunt.phase() != HuntPhase.OVER) {
                round(hunt, RIGHT);
                if (hunt.phase() == HuntPhase.ALLIGATOR && hunt.stage() != HuntStage.FURIOUS) {
                    hunt.stay();
                }
            }
            if (hunt.phase() == HuntPhase.ALLIGATOR && hunt.biteable().size() > 1) {
                seen.clear();
                hunt.bitePiece(hunt.biteable().get(0));
                assertEquals(List.of("eaten", "eaten"), seen);
                twice++;
            }
        }
        assertEquals(1, twice);
    }

    @Test
    void theAlligatorWinsWhenEveryPieceIsEaten() {
        Hunt hunt = hunt(1, 5);
        for (int i = 0; i < 40 && hunt.phase() != HuntPhase.OVER; i++) {
            round(hunt, WRONG);
            while (hunt.phase() == HuntPhase.ALLIGATOR) {
                if (hunt.biteable().isEmpty()) {
                    hunt.walkOneSide(true);
                } else {
                    hunt.bitePiece(hunt.biteable().get(0));
                }
            }
        }
        assertSame(HuntPhase.OVER, hunt.phase());
        assertTrue(hunt.life() > 0);
    }

    @Test
    void bothSidesCanWinWithEveryTeam() {
        for (int team = 1; team <= Hunt.MAX_PLAYERS; team++) {
            int won = 0;
            for (int seed = 0; seed < 300; seed++) {
                Hunt hunt = hunt(team, seed);
                ComputerPlayer computer = new ComputerPlayer(new Random(seed));
                while (hunt.phase() != HuntPhase.OVER) {
                    play(hunt, computer);
                }
                won += hunt.life() == 0 ? 1 : 0;
            }
            assertTrue(won > 75 && won < 225, "team of " + team + " wins " + won + " of 300");
        }
    }

    private static void play(Hunt hunt, ComputerPlayer computer) {
        switch (hunt.phase()) {
            case ROLL -> hunt.roll();
            case MOVE -> hunt.move(computer.choosePiece(hunt));
            case ANSWER -> hunt.answer(computer.answer(hunt.question()));
            case ALLIGATOR -> {
                if (hunt.isUnder()) {
                    hunt.comeUp(computer.chooseSide(hunt));
                    return;
                }
                AlligatorMove move = computer.chooseAlligatorMove(hunt);
                assertTrue(hunt.alligatorMoves().contains(move));
                switch (move) {
                    case BITE -> hunt.bitePiece(computer.chooseBite(hunt));
                    case WALK_ON -> hunt.walkOneSide(true);
                    case WALK_BACK -> hunt.walkOneSide(false);
                    case DIVE -> hunt.dive();
                    case STAY -> hunt.stay();
                }
            }
            default -> throw new IllegalStateException("Computers betray nobody");
        }
    }

    @Test
    void withoutAPlayerNothingChanges() {
        Random random = new Random(6);
        Hunt hunt = new Hunt(List.of(new GameConfig.Seat("A", PlayerColor.RED, true)),
                new QuestionDeck(List::of, random), random);
        assertNull(hunt.alligator());
        assertEquals(6, hunt.fullLife());
        assertTrue(hunt.alligatorMoves().isEmpty());
        hunt.start();
        assertThrows(IllegalStateException.class, () -> hunt.playedBy(new Alligator("B", true)));
    }

    @Test
    void anEmptyOrLongNameBecomesAlligator() {
        assertEquals("Lama", new Alligator("  Lama ", false).name());
        assertEquals("Alligator", new Alligator(" ", false).name());
        assertEquals("Alligator", new Alligator(null, true).name());
        assertEquals("Alligator", new Alligator("a".repeat(17), true).name());
    }

    /** The pieces on a side that stand in danger, counted without the hunt's own list. */
    private static int countOn(Hunt hunt, int side) {
        int count = 0;
        for (Player player : hunt.players()) {
            for (Piece piece : Hunt.pieces(player)) {
                if (hunt.isAlive(piece) && hunt.sideOf(piece.position()) == side && !hunt.isSafe(piece.position())) {
                    count++;
                }
            }
        }
        return count;
    }

    @Test
    void theComputerWalksToTheSideWithMorePieces() {
        int on = 0;
        int back = 0;
        for (int seed = 0; seed < 200; seed++) {
            Hunt hunt = hunt(3, seed);
            round(hunt, WRONG);
            if (!hunt.biteable().isEmpty()) {
                continue;
            }
            int ahead = countOn(hunt, (hunt.side() + 1) % Hunt.SIDES);
            int behind = countOn(hunt, (hunt.side() + 3) % Hunt.SIDES);
            assertEquals(ahead, hunt.preyOn((hunt.side() + 1) % Hunt.SIDES));
            AlligatorMove move = new ComputerPlayer(new Random(seed)).chooseAlligatorMove(hunt);
            assertSame(ahead >= behind ? AlligatorMove.WALK_ON : AlligatorMove.WALK_BACK, move);
            on += ahead > behind ? 1 : 0;
            back += ahead < behind ? 1 : 0;
        }
        assertTrue(on > 0 && back > 0, "both ways were seen");
    }

    @Test
    void theComputerDivesOnlyWoundedAndWithItsLastChoice() {
        int dived = 0;
        for (int seed = 0; seed < 60; seed++) {
            Hunt hunt = hunt(2, seed);
            for (int i = 0; i < 30 && hunt.phase() != HuntPhase.OVER; i++) {
                round(hunt, RIGHT);
                if (hunt.phase() != HuntPhase.ALLIGATOR) {
                    break;
                }
                AlligatorMove move = new ComputerPlayer(new Random(seed + i)).chooseAlligatorMove(hunt);
                if (move == AlligatorMove.DIVE) {
                    dived++;
                    assertTrue(hunt.stage() != HuntStage.CALM && hunt.biteable().isEmpty());
                }
                hunt.stay();
            }
            Hunt fresh = hunt(2, seed);
            round(fresh, WRONG);
            assertTrue(new ComputerPlayer(new Random(seed)).chooseAlligatorMove(fresh) != AlligatorMove.DIVE);
        }
        assertTrue(dived > 0);
    }

    @Test
    void theComputerComesUpWhereMostPiecesAreAndBitesTheStrongestPlayer() {
        for (int seed = 0; seed < 60; seed++) {
            Hunt hunt = hunt(4, seed);
            round(hunt, WRONG);
            ComputerPlayer computer = new ComputerPlayer(new Random(seed));
            int best = 0;
            for (int side = 0; side < Hunt.SIDES; side++) {
                best = Math.max(best, countOn(hunt, side));
            }
            assertEquals(best, countOn(hunt, computer.chooseSide(hunt)));
            while (hunt.phase() == HuntPhase.ALLIGATOR) {
                findSomebody(hunt);
                if (hunt.phase() != HuntPhase.ALLIGATOR || hunt.biteable().isEmpty()) {
                    break;
                }
                Piece bitten = computer.chooseBite(hunt);
                long most = hunt.biteable().stream().mapToLong(p -> left(hunt, p)).max().orElseThrow();
                assertEquals(most, left(hunt, bitten));
                hunt.bitePiece(bitten);
            }
        }
    }

    private static void findSomebody(Hunt hunt) {
        while (hunt.phase() == HuntPhase.ALLIGATOR && hunt.biteable().isEmpty()) {
            hunt.walkOneSide(true);
        }
    }

    private static long left(Hunt hunt, Piece piece) {
        return Hunt.pieces(hunt.ownerOf(piece)).stream().filter(hunt::isAlive).count();
    }

    @Test
    void theScreenHearsOfTheDiveAndOfTheSide() {
        Hunt hunt = hunt(2, 3);
        round(hunt, RIGHT);
        hunt.dive();
        round(hunt, RIGHT);
        hunt.comeUp(3);
        assertEquals(List.of("Sleeman 1", "dived", "Sleeman 1", "up 3"), seen);
    }

    @Test
    void nothingIsPossibleInTheTurnOfThePlayers() {
        Hunt hunt = hunt(2, 7);
        Piece piece = Hunt.pieces(hunt.players().get(0)).get(0);
        assertFalse(hunt.isAlligatorsTurn());
        assertEquals("Sleeman", hunt.alligator().name());
        assertThrows(IllegalStateException.class, () -> hunt.walkOneSide(true));
        assertThrows(IllegalStateException.class, () -> hunt.walkOneSide(false));
        assertThrows(IllegalStateException.class, () -> hunt.comeUp(1));
        assertThrows(IllegalStateException.class, () -> hunt.bitePiece(piece));
        assertThrows(IllegalStateException.class, hunt::stay);
        round(hunt, RIGHT);
        assertTrue(hunt.isAlligatorsTurn());
    }

    @Test
    void aNameOfSixteenLettersIsKept() {
        assertEquals("a".repeat(16), new Alligator("a".repeat(16), true).name());
    }
}
