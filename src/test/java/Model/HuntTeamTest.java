package Model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The team of a hunt, and how a computer player hunts. */
class HuntTeamTest {
    @Test
    void onlyATeamCanBeOnePlayer() {
        assertEquals(1, GameConfig.builder().team().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .build().seats().size());
        assertThrows(SetupException.class, () -> GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Aya", PlayerColor.RED).build());
        assertThrows(SetupException.class, () -> GameConfig.builder().team().difficulty(Difficulty.EASY).build());
    }

    @Test
    void theComputerPicksASafeSquareOrGoesNear() {
        Question question = new Question(1, QuestionLevel.EASY, "Testing", "?", List.of("a", "b", "c", "d"), 0);
        for (int seed = 0; seed < 100; seed++) {
            Random random = new Random(seed);
            Hunt hunt = new Hunt(List.of(new GameConfig.Seat("A", PlayerColor.RED, true)),
                    new QuestionDeck(() -> List.of(question), random), random);
            hunt.start();
            hunt.roll();
            Piece picked = new ComputerPlayer(random).choosePiece(hunt);
            int best = hunt.movable().stream().mapToInt(p -> worth(hunt, p)).max().orElseThrow();
            assertTrue(hunt.movable().contains(picked));
            assertEquals(best, worth(hunt, picked));
        }
    }

    private static int worth(Hunt hunt, Piece piece) {
        List<Integer> path = hunt.path(piece);
        int to = path.get(path.size() - 1);
        return (hunt.isSafe(to) ? 3 : 0) + hunt.levelAt(to).steps();
    }
}
