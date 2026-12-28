package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameStoryTest {
    private Game game;
    private GameStory story;
    private Player red;
    private Player blue;

    @BeforeEach
    void newGame() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED, false)
                .seat("Nour", PlayerColor.BLUE, false).build();
        game = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
        story = new GameStory(game, true);
        red = player(PlayerColor.RED);
        blue = player(PlayerColor.BLUE);
    }

    private Player player(PlayerColor color) {
        return game.players().stream().filter(p -> p.color() == color).findFirst().orElseThrow();
    }

    private void capture(Player by, Player of, int stepsLeft) {
        Piece victim = of.pieces().get(0);
        game.fire(l -> l.captured(by.pieces().get(0), victim));
        game.fire(l -> l.pieceMoved(victim, game.board().finishIndex() - stepsLeft, Piece.IN_CASTLE));
    }

    private void answer(Player player, QuestionLevel level, boolean correct) {
        Question question = new Question(1, level, "Topic", "Text?", List.of("a", "b", "c", "d"), 0);
        game.fire(l -> l.questionAnswered(player, question, correct ? 0 : 1, correct));
    }

    @Test
    void nothingHappenedYet() {
        assertTrue(story.firstSix().isEmpty());
        assertTrue(story.capture().isEmpty());
        assertTrue(story.answer().isEmpty());
        assertTrue(story.isWhole());
    }

    @Test
    void onlyTheFirstSixIsKept() {
        game.fire(l -> l.rolled(red, new DiceRoll(5)));
        assertTrue(story.firstSix().isEmpty());
        game.fire(l -> l.rolled(blue, new DiceRoll(6)));
        game.fire(l -> l.rolled(red, new DiceRoll(6)));
        assertEquals(new GameStory.FirstSix("Nour", PlayerColor.BLUE, 1), story.firstSix().orElseThrow());
    }

    @Test
    void theCaptureNearestToHomeIsKept() {
        capture(red, blue, 30);
        capture(blue, red, 4);
        capture(red, blue, 12);
        assertEquals(new GameStory.Capture("Nour", PlayerColor.BLUE, "Aya", PlayerColor.RED, 4),
                story.capture().orElseThrow());
        assertEquals(3, story.captures());
    }

    @Test
    void aMoveThatIsNoCaptureChangesNothing() {
        game.fire(l -> l.pieceMoved(red.pieces().get(0), 3, 9));
        game.fire(l -> l.pieceMoved(red.pieces().get(0), 9, Piece.IN_CASTLE));
        assertTrue(story.capture().isEmpty());
        assertEquals(0, story.captures());
    }

    @Test
    void theHardestRightAnswerIsKept() {
        answer(red, QuestionLevel.MEDIUM, true);
        answer(blue, QuestionLevel.HARD, false);
        answer(blue, QuestionLevel.HARD, true);
        answer(red, QuestionLevel.HARD, true);
        answer(red, QuestionLevel.EASY, true);
        assertEquals(new GameStory.Answer("Nour", PlayerColor.BLUE, QuestionLevel.HARD), story.answer().orElseThrow());
        assertEquals(5, story.asked());
        assertEquals(4, story.right());
    }

    @Test
    void aGameThatGoesOnDoesNotClaimTheFirstSix() {
        GameStory late = new GameStory(game, false);
        game.fire(l -> l.rolled(red, new DiceRoll(6)));
        assertTrue(late.firstSix().isEmpty());
        assertFalse(late.isWhole());
    }
}
