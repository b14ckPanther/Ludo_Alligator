package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules of The Hunt, one by one, and many whole hunts. */
class HuntTest {
    private static final int WRONG = 1;

    private static List<Question> bank() {
        return Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1, level, "Testing",
                "Which one?", List.of("a", "b", "c", "d"), 0)).toList();
    }

    private static Hunt hunt(int team, long seed) {
        Random random = new Random(seed);
        List<GameConfig.Seat> seats = new ArrayList<>();
        for (int i = 0; i < team; i++) {
            seats.add(new GameConfig.Seat("P" + i, PlayerColor.values()[i], false));
        }
        return new Hunt(seats, new QuestionDeck(HuntTest::bank, random), random);
    }

    /** Plays until the next question of the current player. */
    private static void toQuestion(Hunt hunt) {
        if (hunt.phase() == HuntPhase.ROLL) {
            hunt.roll();
        }
        if (hunt.phase() == HuntPhase.MOVE) {
            hunt.move(hunt.movable().get(0));
        }
    }

    private static List<Piece> living(Hunt hunt) {
        return hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream()).filter(hunt::isAlive).toList();
    }

    @Test
    void everybodyStartsWithTwoPiecesOnTheBoard() {
        for (int team = 1; team <= 4; team++) {
            Hunt hunt = hunt(team, team);
            assertEquals(team * 2, living(hunt).size());
            assertEquals(3 + 3 * team, hunt.life());
            assertEquals(HuntStage.CALM, hunt.stage());
            assertTrue(hunt.side() >= 0 && hunt.side() < Hunt.SIDES);
        }
    }

    @Test
    void aTeamHasOneToFourPlayersWithDifferentColors() {
        Random random = new Random(1);
        QuestionDeck deck = new QuestionDeck(HuntTest::bank, random);
        assertThrows(IllegalArgumentException.class, () -> new Hunt(List.of(), deck, random));
        GameConfig.Seat red = new GameConfig.Seat("A", PlayerColor.RED, false);
        assertThrows(IllegalArgumentException.class, () -> new Hunt(List.of(red, red), deck, random));
    }

    @Test
    void everySideHasAsManySquares() {
        Hunt hunt = hunt(4, 3);
        int[] squares = new int[Hunt.SIDES];
        for (int i = 0; i < hunt.ring().size(); i++) {
            squares[hunt.sideOf(i)]++;
        }
        for (int count : squares) {
            assertEquals(hunt.ring().size() / 4, count);
        }
    }

    @Test
    void theSideOfTheAlligatorIsHardAndTheFarSideEasy() {
        for (int seed = 0; seed < 20; seed++) {
            Hunt hunt = hunt(4, seed);
            for (int i = 0; i < hunt.ring().size(); i++) {
                int far = Math.abs(hunt.sideOf(i) - hunt.side());
                assertEquals(far == 0 ? QuestionLevel.HARD : far == 2 ? QuestionLevel.EASY : QuestionLevel.MEDIUM,
                        hunt.levelAt(i));
            }
        }
    }

    @Test
    void aRightAnswerWoundsItByTheLevelAndItWalksOn() {
        for (int seed = 0; seed < 40; seed++) {
            Hunt hunt = hunt(4, seed);
            hunt.start();
            toQuestion(hunt);
            int hits = hunt.question().level().steps();
            int before = hunt.side();
            hunt.answer(0);
            assertEquals(15 - hits, hunt.life());
            assertEquals((before + 1) % Hunt.SIDES, hunt.side());
            assertEquals(8, living(hunt).size(), "nobody is eaten after a right answer");
        }
    }

    @Test
    void afterAWrongAnswerItBitesOnItsSideOrWalksOn() {
        int eatenInAll = 0;
        for (int seed = 0; seed < 300; seed++) {
            Hunt hunt = hunt(2, seed);
            List<Integer> bitten = new ArrayList<>();
            hunt.addListener(new HuntListener() {
                @Override
                public void eaten(Piece piece, int square) {
                    bitten.add(square);
                    assertFalse(hunt.isAlive(piece));
                }
            });
            hunt.start();
            toQuestion(hunt);
            int before = hunt.side();
            boolean prey = living(hunt).stream()
                    .anyMatch(p -> hunt.sideOf(p.position()) == before && !hunt.isSafe(p.position()));
            hunt.answer(seed % 2 == 0 ? WRONG : -1);
            assertEquals(9, hunt.life(), "a wrong answer doesn't hurt it");
            assertEquals(prey ? 1 : 0, bitten.size());
            assertTrue(bitten.stream().noneMatch(hunt::isSafe));
            assertTrue(bitten.stream().allMatch(s -> hunt.sideOf(s) == before));
            assertEquals(prey ? before : (before + 1) % Hunt.SIDES, hunt.side());
            assertEquals(4 - bitten.size(), living(hunt).size());
            eatenInAll += bitten.size();
        }
        assertTrue(eatenInAll > 50, "it bites often enough: " + eatenInAll);
    }

    @Test
    void furiousItWalksUntilItFindsSomebody() {
        int walkedAndBit = 0;
        for (int seed = 0; seed < 200; seed++) {
            Hunt hunt = hunt(3, seed);
            int[] walked = {0};
            int[] bitten = {0};
            hunt.addListener(new HuntListener() {
                @Override
                public void walked(int from, int sides) {
                    assertTrue(sides > 0 && sides < Hunt.SIDES);
                    walked[0] = sides;
                }

                @Override
                public void eaten(Piece piece, int square) {
                    bitten[0]++;
                    assertEquals(hunt.side(), hunt.sideOf(square));
                }
            });
            hunt.start();
            while (hunt.stage() != HuntStage.FURIOUS) {
                toQuestion(hunt);
                hunt.answer(0);
            }
            toQuestion(hunt);
            boolean prey = living(hunt).stream().anyMatch(p -> !hunt.isSafe(p.position()));
            walked[0] = 0;
            bitten[0] = 0;
            hunt.answer(WRONG);
            assertEquals(prey, bitten[0] > 0);
            assertTrue(bitten[0] <= 2, "furious it bites two");
            assertTrue(prey || walked[0] == 1);
            walkedAndBit += prey && walked[0] > 0 ? 1 : 0;
        }
        assertTrue(walkedAndBit > 20);
    }

    @Test
    void aPieceGoesTheWholeNumberAndJumpsOverBrokenSquares() {
        for (int seed = 0; seed < 200; seed++) {
            Hunt hunt = hunt(3, seed);
            Random random = new Random(seed);
            hunt.start();
            while (hunt.phase() != HuntPhase.OVER) {
                switch (hunt.phase()) {
                    case ROLL -> hunt.roll();
                    case MOVE -> {
                        for (Piece piece : hunt.movable()) {
                            List<Integer> path = hunt.path(piece);
                            assertEquals(hunt.die() + 1, path.size());
                            assertTrue(path.stream().skip(1).noneMatch(hunt.broken()::contains));
                        }
                        hunt.move(hunt.movable().get(random.nextInt(hunt.movable().size())));
                    }
                    default -> hunt.answer(random.nextInt(3) == 0 ? WRONG : 0);
                }
            }
        }
    }

    @Test
    void theBoardChangesWithTheStages() {
        Hunt hunt = hunt(4, 5);
        List<HuntStage> stages = new ArrayList<>();
        hunt.addListener(new HuntListener() {
            @Override
            public void stageChanged(HuntStage stage, Set<Integer> squares) {
                stages.add(stage);
                assertFalse(squares.isEmpty());
            }
        });
        hunt.start();
        while (hunt.stage() != HuntStage.FURIOUS) {
            toQuestion(hunt);
            hunt.answer(0);
        }
        assertEquals(List.of(HuntStage.WOUNDED, HuntStage.FURIOUS), stages);
        assertTrue(hunt.flooded().stream().noneMatch(hunt::isSafe), "nobody is safe in the water");
        assertTrue(hunt.flooded().stream().anyMatch(i -> hunt.ring().get(i).type() == SquareType.SAFE));
        assertTrue(hunt.broken().stream().allMatch(i -> hunt.ring().get(i).type() == SquareType.NORMAL));
    }

    @Test
    void aHardHitBringsAnEatenPieceBack() {
        boolean seen = false;
        for (int seed = 0; seed < 200; seed++) {
            Hunt hunt = hunt(4, seed);
            List<Piece> back = new ArrayList<>();
            hunt.addListener(new HuntListener() {
                @Override
                public void rescued(Piece piece, int square) {
                    back.add(piece);
                    assertEquals(SquareType.START, hunt.ring().get(square).type());
                    assertEquals(square, piece.position());
                }
            });
            hunt.start();
            for (int i = 0; i < 6 && hunt.phase() != HuntPhase.OVER; i++) {
                toQuestion(hunt);
                boolean hard = hunt.question().level() == QuestionLevel.HARD;
                boolean somebodyInside = living(hunt).size() < 8;
                int before = back.size();
                int life = hunt.life();
                hunt.answer(i < 2 ? WRONG : 0);
                if (i >= 2 && life > 3) {
                    assertEquals(before + (hard && somebodyInside ? 1 : 0), back.size());
                    seen |= hard && somebodyInside;
                }
            }
        }
        assertTrue(seen);
    }

    @Test
    void onlyRightAnswersGiveThePerfectEnding() {
        String[] end = {""};
        Hunt hunt = hunt(4, 9);
        hunt.addListener(new HuntListener() {
            @Override
            public void ended(boolean won, boolean perfect) {
                end[0] += won + "/" + perfect;
            }
        });
        hunt.start();
        while (hunt.phase() != HuntPhase.OVER) {
            toQuestion(hunt);
            hunt.answer(0);
        }
        assertEquals("true/true", end[0]);
        assertThrows(IllegalStateException.class, hunt::roll);
    }

    @Test
    void onlyWrongAnswersLoseAndEveryHuntEnds() {
        for (int team = 1; team <= 4; team++) {
            for (int seed = 0; seed < 50; seed++) {
                Hunt hunt = hunt(team, seed);
                hunt.start();
                int turns = 0;
                while (hunt.phase() != HuntPhase.OVER) {
                    toQuestion(hunt);
                    hunt.answer(WRONG);
                    assertTrue(turns++ < 1000, "a hunt without an end");
                }
                assertEquals(0, living(hunt).size());
                assertEquals(hunt.fullLife(), hunt.life());
            }
        }
    }

    @Test
    void anEmptyBankOnlyPassesTheTurn() {
        Random random = new Random(1);
        Hunt hunt = new Hunt(List.of(new GameConfig.Seat("A", PlayerColor.RED, false),
                new GameConfig.Seat("B", PlayerColor.GREEN, false)), new QuestionDeck(List::of, random), random);
        hunt.start();
        toQuestion(hunt);
        assertEquals("B", hunt.currentPlayer().name());
        assertEquals(HuntPhase.ROLL, hunt.phase());
    }

    @Test
    void nothingCanBeDoneOutOfTurn() {
        Hunt hunt = hunt(2, 1);
        assertThrows(IllegalStateException.class, hunt::roll);
        hunt.start();
        assertThrows(IllegalStateException.class, () -> hunt.answer(0));
        hunt.roll();
        Piece other = Hunt.pieces(hunt.players().get(1)).get(0);
        assertThrows(IllegalArgumentException.class, () -> hunt.move(other));
    }
}
