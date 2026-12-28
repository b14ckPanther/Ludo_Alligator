package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What The Hunt tells the screen, and what its stages do to the board. */
class HuntEventsTest {
    private static Hunt hunt(int team, long seed) {
        Random random = new Random(seed);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        List<GameConfig.Seat> seats = Arrays.stream(PlayerColor.values()).limit(team)
                .map(c -> new GameConfig.Seat(c.name(), c)).toList();
        return new Hunt(seats, new QuestionDeck(() -> bank, random), random);
    }

    private static void play(Hunt hunt, int answer) {
        if (hunt.phase() == HuntPhase.ROLL) {
            hunt.roll();
        }
        if (hunt.phase() == HuntPhase.MOVE) {
            hunt.move(hunt.movable().get(0));
        }
        hunt.answer(answer);
    }

    /** Writes down everything it hears. */
    private static final class Notes implements HuntListener {
        final List<String> all = new ArrayList<>();

        @Override
        public void turnStarted(Player player) {
            all.add("turn " + player.name());
        }

        @Override
        public void rolled(Player player, int die) {
            all.add("rolled " + player.name() + " " + die);
        }

        @Override
        public void pieceMoved(Piece piece, List<Integer> path) {
            all.add("moved " + (path.size() - 1) + " " + (path.get(path.size() - 1) == piece.position()));
        }

        @Override
        public void questionAsked(Player player, Question question) {
            all.add("asked " + player.name());
        }

        @Override
        public void answered(Player player, Question question, int chosen, boolean correct) {
            all.add("answered " + chosen + " " + correct);
        }

        @Override
        public void wounded(Player player, int hits, int lifeLeft) {
            all.add("wounded " + (hits + lifeLeft));
        }

        @Override
        public void phaseChanged(HuntPhase phase) {
            all.add(phase.name());
        }
    }

    @Test
    void aTurnIsToldInItsOrder() {
        Hunt hunt = hunt(2, 4);
        Notes notes = new Notes();
        hunt.addListener(notes);
        assertFalse(hunt.isStarted());
        hunt.start();
        hunt.start();
        assertTrue(hunt.isStarted());
        play(hunt, 0);
        String first = PlayerColor.values()[0].name();
        assertEquals(List.of("turn " + first, "ROLL", "rolled " + first + " " + hunt.die(), "MOVE",
                "moved " + hunt.die() + " true", "asked " + first, "ANSWER", "answered 0 true", "wounded 9",
                "turn " + PlayerColor.values()[1].name(), "ROLL"), notes.all);
        hunt.removeListener(notes);
        int heard = notes.all.size();
        play(hunt, 1);
        assertEquals(heard, notes.all.size());
    }

    @Test
    void theStagesBeginAtTwoThirdsAndOneThird() {
        assertEquals(HuntStage.CALM, HuntStage.of(11, 15));
        assertEquals(HuntStage.WOUNDED, HuntStage.of(10, 15));
        assertEquals(HuntStage.WOUNDED, HuntStage.of(6, 15));
        assertEquals(HuntStage.FURIOUS, HuntStage.of(5, 15));
    }

    @Test
    void theSecondPieceStartsFourSquaresAhead() {
        Hunt hunt = hunt(4, 2);
        for (Player player : hunt.players()) {
            int first = Hunt.pieces(player).get(0).position();
            assertEquals(SquareType.START, hunt.ring().get(first).type());
            assertEquals((first + 4) % hunt.ring().size(), Hunt.pieces(player).get(1).position());
        }
        assertEquals(15, hunt.board().size());
    }

    @Test
    void waterCoversTwoStarsWithTheirNeighborsAndNobodyIsSafeInIt() {
        for (int seed = 0; seed < 30; seed++) {
            Hunt hunt = hunt(4, seed);
            List<Set<Integer>> told = new ArrayList<>();
            hunt.addListener(new HuntListener() {
                @Override
                public void stageChanged(HuntStage stage, Set<Integer> squares) {
                    told.add(squares);
                }
            });
            hunt.start();
            assertTrue(hunt.flooded().isEmpty());
            while (hunt.stage() == HuntStage.CALM) {
                play(hunt, 0);
            }
            int size = hunt.ring().size();
            List<Integer> stars = hunt.flooded().stream()
                    .filter(i -> hunt.ring().get(i).type() == SquareType.SAFE).toList();
            assertEquals(2, stars.size());
            Set<Integer> expected = new HashSet<>(stars);
            for (int star : stars) {
                expected.add((star + 1) % size);
                expected.add((star + size - 1) % size);
            }
            assertEquals(expected, hunt.flooded());
            for (int i = 0; i < size; i++) {
                assertEquals(hunt.ring().get(i).isProtected() && !hunt.flooded().contains(i), hunt.isSafe(i));
            }
            assertEquals(hunt.flooded(), told.get(0));
            assertTrue(hunt.broken().isEmpty());
        }
    }

    @Test
    void sixPlainSquaresBreakButNeverTwoInARowOrUnderAPiece() {
        for (int seed = 0; seed < 200; seed++) {
            Hunt hunt = hunt(4, seed);
            hunt.start();
            boolean[] checked = {false};
            hunt.addListener(new HuntListener() {
                @Override
                public void stageChanged(HuntStage stage, Set<Integer> squares) {
                    if (stage == HuntStage.FURIOUS) {
                        checked[0] = true;
                        assertEquals(6, squares.size());
                        assertEquals(hunt.broken(), squares);
                        for (int i : squares) {
                            assertFalse(squares.contains((i + 1) % hunt.ring().size()));
                            assertFalse(hunt.flooded().contains(i));
                            assertEquals(SquareType.NORMAL, hunt.ring().get(i).type());
                            assertTrue(hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream())
                                    .noneMatch(p -> p.position() == i));
                        }
                    }
                }
            });
            while (!checked[0]) {
                play(hunt, 0);
            }
        }
    }

    @Test
    void aRescuedPieceIsOneOfTheRescuerIfThereIsOne() {
        int own = 0;
        for (int seed = 0; seed < 400; seed++) {
            Hunt hunt = hunt(4, seed);
            List<Piece> inside = new ArrayList<>();
            int[] mine = {0};
            hunt.addListener(new HuntListener() {
                @Override
                public void eaten(Piece piece, int square) {
                    inside.add(piece);
                }

                @Override
                public void rescued(Piece piece, int square) {
                    PlayerColor rescuer = hunt.currentPlayer().color();
                    boolean hasOne = inside.stream().anyMatch(p -> p.color() == rescuer);
                    assertEquals(hasOne ? rescuer : inside.get(0).color(), piece.color());
                    mine[0] += hasOne ? 1 : 0;
                    inside.remove(piece);
                }
            });
            hunt.start();
            for (int i = 0; i < 12 && hunt.phase() != HuntPhase.OVER; i++) {
                play(hunt, i < 5 ? 1 : 0);
            }
            own += mine[0];
        }
        assertTrue(own > 10, "seen " + own);
    }
}
