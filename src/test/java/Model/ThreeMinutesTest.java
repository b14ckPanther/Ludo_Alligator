package Model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThreeMinutesTest {
    private final QuestionDeck deck = new QuestionDeck(ThreeMinutesTest::bank, new Random(4));
    private final List<String> seen = new ArrayList<>();

    private static List<Question> bank() {
        List<Question> bank = new ArrayList<>();
        for (QuestionLevel level : QuestionLevel.values()) {
            for (int i = 0; i < 5; i++) {
                bank.add(new Question(bank.size() + 1, level, "Testing", "?", List.of("a", "b", "c", "d"), 1));
            }
        }
        return bank;
    }

    /** Whoever plays has only one move, so the moments come in order whether the answer is right or wrong. */
    @ParameterizedTest
    @ValueSource(ints = {1, 0, -1})
    void aHitAQuestionAndASurpriseComeOneAfterTheOther(int answer) {
        Game game = ThreeMinutes.game(deck);
        game.addListener(new GameListener() {
            @Override
            public void captured(Piece attacker, Piece victim) {
                seen.add(attacker.color() + " hits " + victim.color());
            }

            @Override
            public void questionAsked(Player player, Piece piece, Question question) {
                seen.add(player.color() + " " + question.level());
            }

            @Override
            public void surpriseOpened(Player player, Piece piece, Surprise surprise) {
                seen.add(player.color() + " " + surprise);
            }

            @Override
            public void playerFinished(Player player, int rank) {
                seen.add(player.color() + " is " + rank);
            }
        });
        game.goOn();
        for (int turn = 0; turn < 3; turn++) {
            game.roll();
            assertEquals(1, game.legalMoves().size());
            game.play(game.legalMoves().get(0));
            if (game.phase() == TurnPhase.ANSWER_QUESTION) {
                game.answer(answer);
            }
        }
        assertEquals(List.of("RED hits BLUE", "GREEN HARD", "YELLOW TO_FINISH", "YELLOW is 1"), seen);
    }

    @Test
    void theShortHuntShowsABiteTheFuryAndTheEnd() {
        Hunt hunt = ThreeMinutes.hunt(deck);
        ComputerPlayer computer = new ComputerPlayer(new Random(2));
        hunt.addListener(new HuntListener() {
            @Override
            public void stageChanged(HuntStage stage, java.util.Set<Integer> squares) {
                seen.add(stage.name());
            }

            @Override
            public void eaten(Piece piece, int square) {
                seen.add("bite");
            }

            @Override
            public void ended(boolean won, boolean perfect) {
                seen.add(won ? "won" : "lost");
            }
        });
        hunt.start();
        for (int turn = 0; turn < 3; turn++) {
            hunt.roll();
            hunt.move(computer.choosePiece(hunt));
            hunt.answer(turn == 0 ? 0 : 1);
        }
        assertEquals(List.of("WOUNDED", "bite", "FURIOUS", "won"), seen);
    }

    /** People may answer as they like: the first right answer always makes it furious. */
    @Test
    void oneRightAnswerMakesItFurious() {
        Hunt hunt = ThreeMinutes.hunt(deck);
        assertEquals(HuntStage.WOUNDED, hunt.stage());
        assertTrue(hunt.life() <= QuestionLevel.HARD.steps() * 2);
        hunt.start();
        hunt.roll();
        hunt.move(hunt.movable().get(1));
        hunt.answer(1);
        assertEquals(HuntStage.FURIOUS, hunt.stage());
    }

    /** The moments of the talk begin with the right player and the same dice as in the tour. */
    @ParameterizedTest
    @ValueSource(strings = {"RED", "GREEN", "YELLOW"})
    void everyMomentBeginsWithItsPlayer(String color) {
        Game game = ThreeMinutes.game(deck, PlayerColor.valueOf(color));
        game.addListener(new GameListener() {
            @Override
            public void captured(Piece attacker, Piece victim) {
                seen.add("RED");
            }

            @Override
            public void questionAsked(Player player, Piece piece, Question question) {
                seen.add("GREEN");
            }

            @Override
            public void surpriseOpened(Player player, Piece piece, Surprise surprise) {
                assertEquals(Surprise.TO_FINISH, surprise);
                seen.add("YELLOW");
            }
        });
        game.goOn();
        assertEquals(PlayerColor.valueOf(color), game.currentPlayer().color());
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(List.of(color), seen);
    }

    @Test
    void theFuryComesAtOnce() {
        Hunt hunt = ThreeMinutes.fury(deck);
        hunt.addListener(new HuntListener() {
            @Override
            public void stageChanged(HuntStage stage, java.util.Set<Integer> squares) {
                assertTrue(!squares.isEmpty());
                seen.add(stage.name());
            }
        });
        hunt.start();
        assertEquals(List.of("WOUNDED", "FURIOUS"), seen);
        assertEquals(HuntStage.FURIOUS, hunt.stage());
        assertTrue(hunt.life() > QuestionLevel.HARD.steps(), "one answer doesn't end it yet");
    }
}
