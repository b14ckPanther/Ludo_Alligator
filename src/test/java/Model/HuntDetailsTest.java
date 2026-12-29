package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Hunt: how the short hunts begin, what is refused at the wrong moment, and that luck decides who is bitten. */
class HuntDetailsTest {
    private static final int WRONG = 1;
    private static final PlayerColor[] COLORS = PlayerColor.values();
    private final List<String> heard = new ArrayList<>();
    private final HuntListener ear = new HuntListener() {
        @Override
        public void stageChanged(HuntStage stage, Set<Integer> squares) {
            heard.add(stage + " " + squares.size());
        }

        @Override
        public void walked(int from, int sides) {
            heard.add("walked " + sides);
        }

        @Override
        public void phaseChanged(HuntPhase phase) {
            heard.add(phase.name());
        }
    };

    private static List<GameConfig.Seat> team(int size) {
        return Arrays.stream(COLORS).limit(size).map(c -> new GameConfig.Seat(c.name(), c)).toList();
    }

    private static QuestionDeck deck(Random random) {
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        return new QuestionDeck(() -> bank, random);
    }

    private static Hunt hunt(int team, long seed) {
        Random random = new Random(seed);
        return new Hunt(team(team), deck(random), random);
    }

    /** Everybody answers wrong until the hunt waits for this. */
    private static void playTo(HuntPhase phase, Hunt hunt) {
        while (hunt.phase() != phase) {
            switch (hunt.phase()) {
                case ROLL -> hunt.roll();
                case MOVE -> hunt.move(hunt.movable().get(0));
                case ANSWER -> hunt.answer(WRONG);
                default -> throw new IllegalStateException("The hunt waits for " + hunt.phase());
            }
        }
    }

    @Test
    void aShortHuntBeginsWithWaterAndTellsIt() {
        Random random = new Random(3);
        Hunt hunt = Hunt.halfWay(team(2), deck(random), random);
        assertEquals(HuntStage.WOUNDED, hunt.stage());
        assertFalse(hunt.flooded().isEmpty());
        assertTrue(hunt.broken().isEmpty());
        hunt.addListener(ear);
        hunt.start();
        assertEquals(List.of("WOUNDED " + hunt.flooded().size(), "ROLL"), heard);
    }

    @Test
    void theFuryBeginsWithBrokenSquaresAndTellsIt() {
        Random random = new Random(3);
        Hunt hunt = Hunt.furious(team(2), deck(random), random);
        assertEquals(HuntStage.FURIOUS, hunt.stage());
        assertEquals(6, hunt.broken().size());
        hunt.addListener(ear);
        hunt.start();
        assertEquals(List.of("WOUNDED " + hunt.flooded().size(), "FURIOUS 6", "ROLL"), heard);
    }

    @Test
    void theHuntThatBeginsWithABiteThreatensTheNextPieceThatIsNotSafe() {
        for (long seed = 0; seed < 40; seed++) {
            for (PlayerColor color : COLORS) {
                Random random = new Random(seed);
                Hunt hunt = Hunt.biting(team(4), color, deck(random), random);
                Player player = hunt.players().get(color.ordinal());
                int expected = (Hunt.pieces(player).get(0).position() + 4) % hunt.ring().size();
                while (hunt.isSafe(expected)) {
                    expected = (expected + 1) % hunt.ring().size();
                }
                assertEquals(expected, hunt.threatened().position());
                assertTrue(hunt.isBetrayalAllowed());
                hunt.start();
                assertEquals(HuntPhase.BETRAY, hunt.phase());
            }
        }
    }

    @Test
    void whoPushedAFriendIsRemembered() {
        Random random = new Random(5);
        Hunt hunt = Hunt.biting(team(3), COLORS[1], deck(random), random);
        hunt.start();
        assertTrue(hunt.traitors().isEmpty());
        hunt.betray(hunt.betrayable().get(0));
        assertEquals(List.of(hunt.players().get(1)), hunt.traitors());
    }

    @Test
    void everyActionWaitsForItsMoment() {
        Hunt hunt = hunt(2, 1);
        hunt.start();
        Piece piece = Hunt.pieces(hunt.currentPlayer()).get(0);
        assertThrows(IllegalStateException.class, () -> hunt.move(piece), "no roll yet");
        assertThrows(IllegalStateException.class, () -> hunt.betray(piece), "nobody is bitten");
        assertThrows(IllegalStateException.class, hunt::takeBite, "nobody is bitten");
        String why = assertThrows(IllegalStateException.class, hunt::stay).getMessage();
        assertFalse(why.startsWith("It can't do that now"), "it is not the alligator's turn at all: " + why);
        assertEquals(HuntPhase.ROLL, hunt.phase());
    }

    @Test
    void theScreenHearsEveryChoiceOfTheAlligator() {
        Hunt hunt = hunt(2, 1);
        hunt.playedBy(new Alligator("Sleeman", false));
        hunt.start();
        playTo(HuntPhase.ALLIGATOR, hunt);
        assertEquals(3, hunt.choices());
        hunt.addListener(ear);
        hunt.walkOneSide(true);
        hunt.walkOneSide(false);
        assertEquals(List.of("walked 1", "ALLIGATOR", "walked -1", "ALLIGATOR"), heard);
        hunt.dive();
        playTo(HuntPhase.ALLIGATOR, hunt);
        heard.clear();
        hunt.comeUp(2);
        assertEquals(List.of("ALLIGATOR"), heard, "it still has its choices");
    }

    /** Furious, it looks on every side. When everybody is safe it goes one side on, like always. */
    @Test
    void whenEverybodyIsSafeTheFuriousAlligatorWalksOneSide() {
        Random random = new Random(2);
        Hunt hunt = Hunt.furious(team(2), deck(random), random);
        hunt.start();
        playTo(HuntPhase.ANSWER, hunt);
        int safe = IntStream.range(0, hunt.ring().size()).filter(hunt::isSafe).findFirst().orElseThrow();
        hunt.players().forEach(p -> Hunt.pieces(p).forEach(piece -> piece.moveTo(safe)));
        hunt.addListener(ear);
        hunt.answer(WRONG);
        assertEquals("walked 1", heard.get(0));
        assertTrue(hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream()).allMatch(hunt::isAlive));
    }

    @Test
    void aPieceWalksForwardsAndJumpsOverBrokenSquares() {
        for (long seed = 0; seed < 20; seed++) {
            Random random = new Random(seed);
            Hunt hunt = Hunt.furious(team(2), deck(random), random);
            hunt.start();
            hunt.roll();
            for (Piece piece : hunt.movable()) {
                List<Integer> expected = new ArrayList<>(List.of(piece.position()));
                for (int next = piece.position() + 1; expected.size() <= hunt.die(); next++) {
                    int square = next % hunt.ring().size();
                    if (!hunt.broken().contains(square)) {
                        expected.add(square);
                    }
                }
                assertEquals(expected, hunt.path(piece));
            }
        }
    }

    @Test
    void luckDecidesWhoIsBitten() {
        Set<PlayerColor> bitten = new HashSet<>();
        for (long seed = 0; seed < 40; seed++) {
            Hunt hunt = hunt(2, seed);
            hunt.start();
            playTo(HuntPhase.ANSWER, hunt);
            int open = IntStream.range(0, hunt.ring().size())
                    .filter(i -> !hunt.isSafe(i) && hunt.sideOf(i) == hunt.side()).findFirst().orElseThrow();
            hunt.players().forEach(p -> Hunt.pieces(p).forEach(piece -> piece.moveTo(open)));
            hunt.addListener(new HuntListener() {
                @Override
                public void eaten(Piece piece, int square) {
                    bitten.add(piece.color());
                }
            });
            hunt.answer(WRONG);
        }
        assertEquals(Set.of(COLORS[0], COLORS[1]), bitten);
    }

    @Test
    void luckDecidesWhatTheWaterAndTheFuryTake() {
        Set<List<Integer>> stars = new HashSet<>();
        boolean farAway = false;
        for (long seed = 0; seed < 40; seed++) {
            Random random = new Random(seed);
            Hunt hunt = Hunt.furious(team(1), deck(random), random);
            List<Integer> all = IntStream.range(0, hunt.ring().size())
                    .filter(i -> hunt.ring().get(i).type() == SquareType.SAFE).boxed().toList();
            stars.add(IntStream.range(0, all.size()).filter(i -> hunt.flooded().contains(all.get(i))).boxed().toList());
            farAway |= hunt.broken().stream().anyMatch(square -> square > hunt.ring().size() * 3 / 4);
        }
        assertTrue(stars.size() > 1, "always the same stars: " + stars);
        assertTrue(farAway, "only the first squares break");
    }
}
