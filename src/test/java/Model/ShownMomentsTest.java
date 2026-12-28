package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The prepared games of the show really bring what their line in the menu says. */
class ShownMomentsTest {
    private final QuestionDeck deck = new QuestionDeck(ShownMomentsTest::bank, new Random(4));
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

    private Game listen(Game game) {
        game.addListener(new GameListener() {
            @Override
            public void captured(Piece attacker, Piece victim) {
                seen.add(attacker.color() + " hits " + victim.color());
            }

            @Override
            public void powerUsed(Player player, Power power, Piece piece) {
                seen.add(power.name());
            }

            @Override
            public void surpriseOpened(Player player, Piece piece, Surprise surprise) {
                seen.add(surprise.name());
            }

            @Override
            public void duelStarted(Player left, Player right, Question question) {
                seen.add(left.color() + " against " + right.color());
            }
        });
        game.goOn();
        return game;
    }

    /** Whoever is right first gets a roll, and it moves the last piece. */
    @Test
    void bothPlayersCanWinTheDuel() {
        for (int winner = 0; winner < 2; winner++) {
            Game game = listen(ThreeMinutes.duel(deck));
            Player right = game.duel().players().get(winner);
            game.answerDuel(right, 1);
            assertEquals(right, game.currentPlayer());
            game.roll();
            assertEquals(1, game.legalMoves().size());
        }
        assertEquals(List.of("RED against GREEN", "RED against GREEN"), seen);
    }

    @ParameterizedTest
    @EnumSource(Power.class)
    void everyGuardianUsesItsPower(Power power) {
        Game game = listen(ThreeMinutes.power(deck, power));
        if (power == Power.TRICK || power == Power.REBIRTH) {
            game.roll();
        }
        if (power != Power.REBIRTH) {
            game.usePower(game.powerUses().get(0));
        }
        if (game.phase() == TurnPhase.ROLL) {
            game.roll();
        }
        assertEquals(1, game.legalMoves().size());
        game.play(game.legalMoves().get(0));
        assertEquals(power.name(), seen.get(0));
        if (power == Power.TRICK) {
            assertEquals("TO_FINISH", seen.get(1), "the second throw is worth it");
        }
        if (power == Power.BITE || power == Power.REBIRTH) {
            assertEquals(86, game.playerOf(PlayerColor.RED).pieces().get(0).position(), "half of 173");
        }
    }

    @Test
    void theTeamsPlayTwoAgainstTwo() {
        Game game = listen(ThreeMinutes.teams(deck));
        assertTrue(game.teams().areOn());
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(List.of("RED hits BLUE"), seen);
    }

    @Test
    void theBiteCanBeUndone() {
        Hunt hunt = ThreeMinutes.turningBack(deck);
        hunt.start();
        hunt.roll();
        hunt.move(new ComputerPlayer(new Random(2)).choosePiece(hunt));
        assertFalse(hunt.canTurnBack());
        hunt.answer(0);
        assertTrue(hunt.canTurnBack());
        hunt.turnBack();
        assertEquals(HuntPhase.ROLL, hunt.phase());
    }

    /** The page needs a game in which something happened. */
    @Test
    void thePlayedGameHasAStory() {
        ThreeMinutes.Played played = ThreeMinutes.played(deck);
        assertEquals(4, played.game().ranking().size());
        assertTrue(played.story().capture().isPresent());
        assertTrue(played.story().answer().isPresent());
        assertTrue(played.story().firstSix().isPresent());
        assertTrue(played.seconds() > 600, "a Hard game is long");
    }
}
