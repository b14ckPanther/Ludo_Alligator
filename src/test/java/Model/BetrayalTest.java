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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pushing a friend into the bite in The Hunt: who may do it, how often, and who can be pushed. */
class BetrayalTest {
    private static final int WRONG = 1;

    private static Hunt hunt(int team, int computers, long seed) {
        Random random = new Random(seed);
        List<Question> bank = Arrays.stream(QuestionLevel.values()).map(level -> new Question(level.ordinal() + 1,
                level, "Testing", "Which?", List.of("a", "b", "c", "d"), 0)).toList();
        List<GameConfig.Seat> seats = Arrays.stream(PlayerColor.values()).limit(team)
                .map(c -> new GameConfig.Seat(c.name(), c, c.ordinal() >= team - computers)).toList();
        return new Hunt(seats, new QuestionDeck(() -> bank, random), random);
    }

    private static void step(Hunt hunt, int answer) {
        switch (hunt.phase()) {
            case ROLL -> hunt.roll();
            case MOVE -> hunt.move(hunt.movable().get(0));
            case ANSWER -> hunt.answer(answer);
            default -> throw new IllegalStateException("Nobody plays now: " + hunt.phase());
        }
    }

    /** Answers wrong until somebody can betray a friend. */
    private static Hunt threatened(int team, long seed) {
        Hunt hunt = hunt(team, 0, seed);
        hunt.allowBetrayal();
        hunt.start();
        while (hunt.phase() != HuntPhase.BETRAY) {
            step(hunt, WRONG);
        }
        return hunt;
    }

    private static long alive(Hunt hunt) {
        return hunt.players().stream().flatMap(p -> Hunt.pieces(p).stream()).filter(hunt::isAlive).count();
    }

    @Test
    void theTwoPiecesChangePlacesAndTheFriendIsEaten() {
        for (long seed = 0; seed < 40; seed++) {
            Hunt hunt = threatened(3, seed);
            Piece saved = hunt.threatened();
            Piece friend = hunt.betrayable().get(0);
            int danger = saved.position();
            int safe = friend.position();
            long before = alive(hunt);
            List<String> heard = new ArrayList<>();
            hunt.addListener(new HuntListener() {
                @Override
                public void betrayed(Piece one, Piece other) {
                    assertSame(saved, one);
                    assertSame(friend, other);
                    assertEquals(danger, other.position());
                    heard.add("betrayed");
                }

                @Override
                public void eaten(Piece piece, int square) {
                    assertSame(friend, piece);
                    assertEquals(danger, square);
                    heard.add("eaten");
                }
            });
            hunt.betray(friend);
            assertEquals(List.of("betrayed", "eaten"), heard);
            assertEquals(safe, saved.position());
            assertFalse(hunt.isAlive(friend));
            assertEquals(before - 1, alive(hunt));
            assertNull(hunt.threatened());
            assertEquals(HuntPhase.ROLL, hunt.phase());
        }
    }

    @Test
    void whoBetraysNobodyIsBitten() {
        Hunt hunt = threatened(2, 5);
        Piece piece = hunt.threatened();
        hunt.takeBite();
        assertFalse(hunt.isAlive(piece));
        assertNull(hunt.threatened());
        assertEquals(HuntPhase.ROLL, hunt.phase());
    }

    @Test
    void onlyAFriendWhoIsNotSafeCanBePushed() {
        boolean safeFriend = false;
        for (long seed = 0; seed < 60; seed++) {
            Hunt hunt = threatened(4, seed);
            Piece own = hunt.threatened();
            assertFalse(hunt.betrayable().isEmpty());
            for (Player player : hunt.players()) {
                for (Piece piece : Hunt.pieces(player)) {
                    boolean can = piece.color() != own.color() && hunt.isAlive(piece) && !hunt.isSafe(piece.position());
                    assertEquals(can, hunt.betrayable().contains(piece));
                    if (!can) {
                        safeFriend |= piece.color() != own.color() && hunt.isAlive(piece);
                        assertThrows(IllegalArgumentException.class, () -> hunt.betray(piece));
                    }
                }
            }
        }
        assertTrue(safeFriend, "no friend was on a star in any of the hunts");
    }

    @Test
    void everybodyBetraysOnceAtMostAndComputersNever() {
        int betrayals = 0;
        for (long seed = 0; seed < 150; seed++) {
            Hunt hunt = hunt(4, 2, seed);
            hunt.allowBetrayal();
            Set<PlayerColor> traitors = new HashSet<>();
            hunt.start();
            Random answers = new Random(seed);
            while (hunt.phase() != HuntPhase.OVER) {
                if (hunt.phase() == HuntPhase.BETRAY) {
                    Player owner = hunt.ownerOf(hunt.threatened());
                    assertFalse(owner.isComputer());
                    assertTrue(traitors.add(owner.color()), "twice: " + owner.name());
                    hunt.betray(hunt.betrayable().get(0));
                    betrayals++;
                } else {
                    step(hunt, answers.nextInt(3) == 0 ? 0 : WRONG);
                }
            }
        }
        assertTrue(betrayals > 100);
    }

    @Test
    void aFuriousAlligatorAsksForEachOfItsTwoBites() {
        boolean two = false;
        for (long seed = 0; seed < 300 && !two; seed++) {
            Random random = new Random(seed);
            Hunt old = hunt(4, 0, seed);
            Hunt hunt = Hunt.furious(old.players().stream().map(p -> new GameConfig.Seat(p.name(), p.color())).toList(),
                    new QuestionDeck(() -> List.of(new Question(1, QuestionLevel.EASY, "Testing", "?",
                            List.of("a", "b", "c", "d"), 0)), random), random);
            hunt.allowBetrayal();
            hunt.start();
            while (hunt.phase() != HuntPhase.BETRAY && hunt.phase() != HuntPhase.OVER) {
                step(hunt, WRONG);
            }
            if (hunt.phase() == HuntPhase.OVER) {
                continue;
            }
            long before = alive(hunt);
            Piece first = hunt.threatened();
            hunt.takeBite();
            if (hunt.phase() == HuntPhase.BETRAY) {
                two = true;
                assertFalse(hunt.isAlive(first));
                assertTrue(hunt.isAlive(hunt.threatened()));
                hunt.takeBite();
                assertEquals(before - 2, alive(hunt));
            }
        }
        assertTrue(two, "it never bit two pieces of people");
    }

    @Test
    void nobodyIsAskedAloneOrWhenItIsNotAllowed() {
        for (int team : new int[]{1, 4}) {
            Hunt hunt = hunt(team, 0, 8);
            if (team == 1) {
                hunt.allowBetrayal();
            }
            assertEquals(team == 1, hunt.isBetrayalAllowed());
            hunt.start();
            while (hunt.phase() != HuntPhase.OVER) {
                step(hunt, WRONG);
            }
            assertEquals(List.of(), hunt.betrayable());
        }
    }

    /** The moment of the show menu: whoever is chosen can betray somebody at once, and the hunt goes on after it. */
    @Test
    void theShownMomentBeginsWithTheBite() {
        QuestionDeck deck = new QuestionDeck(() -> List.of(), new Random(1));
        for (PlayerColor traitor : PlayerColor.values()) {
            Hunt hunt = ThreeMinutes.betrayal(deck, traitor);
            hunt.start();
            assertEquals(HuntPhase.BETRAY, hunt.phase());
            assertEquals(traitor, hunt.threatened().color());
            assertEquals(traitor, hunt.currentPlayer().color());
            assertEquals(hunt.side(), hunt.sideOf(hunt.threatened().position()));
            assertFalse(hunt.isSafe(hunt.threatened().position()));
            Piece friend = hunt.betrayable().get(0);
            hunt.betray(friend);
            assertFalse(hunt.isAlive(friend));
            assertEquals(HuntPhase.ROLL, hunt.phase());
        }
    }

    /** Somebody who never betrays plays exactly the hunt there was before. */
    @Test
    void withoutABetrayalTheHuntIsTheSame() {
        for (long seed = 0; seed < 60; seed++) {
            assertEquals(told(seed, false), told(seed, true));
        }
    }

    private static List<String> told(long seed, boolean allowed) {
        Hunt hunt = hunt(4, 1, seed);
        if (allowed) {
            hunt.allowBetrayal();
        }
        List<String> all = new ArrayList<>();
        hunt.addListener(new HuntListener() {
            @Override
            public void rolled(Player player, int die) {
                all.add(player.name() + " " + die);
            }

            @Override
            public void walked(int from, int sides) {
                all.add("walked " + from + " " + sides);
            }

            @Override
            public void eaten(Piece piece, int square) {
                all.add("eaten " + piece.color() + " " + square);
            }

            @Override
            public void ended(boolean won, boolean perfect) {
                all.add("ended " + won + " " + perfect);
            }
        });
        hunt.start();
        Random answers = new Random(seed);
        while (hunt.phase() != HuntPhase.OVER) {
            if (hunt.phase() == HuntPhase.BETRAY) {
                hunt.takeBite();
            } else {
                step(hunt, answers.nextInt(2));
            }
        }
        return all;
    }
}
