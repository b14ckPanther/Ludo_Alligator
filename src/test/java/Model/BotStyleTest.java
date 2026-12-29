package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The four computer characters: each one plays in its own way, and nobody is useless. */
class BotStyleTest {
    private Game game;
    private Player red;
    private Player green;

    @BeforeEach
    void setUp() {
        table(BotStyle.NORMAL, Difficulty.EASY);
    }

    private void table(BotStyle style, Difficulty difficulty) {
        Random random = new Random(4);
        GameConfig config = GameConfig.builder().difficulty(difficulty).seat("Aya", PlayerColor.RED, true, style)
                .seat("Lama", PlayerColor.GREEN).build();
        game = new Game(config, BoardFactory.create(difficulty, random), random);
        red = game.players().get(0);
        green = game.players().get(1);
    }

    /** The move a character makes with its four pieces here and this roll. */
    private Move choice(BotStyle style, int roll, int[] mine, int... others) {
        table(style, Difficulty.EASY);
        place(red, mine);
        place(green, others);
        return new ComputerPlayer(new Random(1)).chooseMove(game, game.rules().findLegalMoves(red, new DiceRoll(roll)));
    }

    private static void place(Player player, int[] at) {
        for (int i = 0; i < at.length; i++) {
            player.pieces().get(i).moveTo(at[i]);
        }
    }

    /** Where Green stands when it is on this square of Red's way. */
    private int greenAt(int redIndex) {
        return game.board().route(PlayerColor.GREEN).indexOf(game.board().route(PlayerColor.RED).get(redIndex));
    }

    /** The first plain square of Red's way from here on that Green can reach too, with this many plain ones behind. */
    private int plainFrom(int from) {
        for (int i = from; i < game.board().homeColumnStart(); i++) {
            if (!game.board().route(PlayerColor.RED).get(i).isProtected() && greenAt(i) > 6
                    && greenAt(i) < game.board().homeColumnStart()) {
                return i;
            }
        }
        throw new IllegalStateException("No such square");
    }

    @Test
    void onTheSameBoardTheyMakeDifferentMoves() {
        int captured = plainFrom(20);
        int front = captured + 12;
        int[] mine = {captured - 3, front, 1, Piece.IN_CASTLE};
        int[] others = {greenAt(captured), greenAt(captured) - 2};
        assertEquals(captured, choice(BotStyle.ATTACKER, 3, mine, others).to(), "a capture, though Green stands behind it");
        assertEquals(front + 3, choice(BotStyle.RUNNER, 3, mine, others).to(), "the piece in front");
    }

    @Test
    void theAttackerCapturesWheneverItCan() {
        Random random = new Random(8);
        int captures = 0;
        for (int i = 0; i < 400; i++) {
            table(BotStyle.ATTACKER, Difficulty.EASY);
            for (Player player : game.players()) {
                player.pieces().forEach(p -> p.moveTo(random.nextInt(50) - 1));
            }
            List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(random.nextInt(6) + 1));
            if (moves.stream().noneMatch(m -> new BoardSight(game, m).victim() != null)) {
                continue;
            }
            captures++;
            assertNotNull(new BoardSight(game, new ComputerPlayer(random).chooseMove(game, moves)).victim());
        }
        assertTrue(captures > 20, "seen " + captures);
    }

    @Test
    void theAttackerTakesThePieceThatWalkedFurthest() {
        int near = plainFrom(18);
        int far = plainFrom(near + 8);
        int[] mine = {near - 2, far - 2};
        int better = greenAt(near) > greenAt(far) ? near : far;
        assertEquals(better, choice(BotStyle.ATTACKER, 2, mine, greenAt(near), greenAt(far)).to());
    }

    @Test
    void theCarefulOneLeavesTheDangerFirst() {
        int hunted = plainFrom(20);
        Move move = choice(BotStyle.CAREFUL, 6, new int[]{hunted, hunted + 14, Piece.IN_CASTLE, Piece.IN_CASTLE},
                greenAt(hunted) - 1);
        assertTrue(move.from() == hunted || move.isEnter(), "it doesn't move the quiet piece");
    }

    @Test
    void theCarefulOneDoesNotStepInFrontOfAnOpponent() {
        int bad = plainFrom(20);
        int quiet = 2;
        Move move = choice(BotStyle.CAREFUL, 1, new int[]{bad - 1, quiet}, greenAt(bad) - 6);
        assertEquals(quiet, move.from());
        assertEquals(bad - 1, choice(BotStyle.RUNNER, 1, new int[]{bad - 1, quiet}, greenAt(bad) - 6).from());
    }

    @Test
    void theRunnerBringsThreeOutAndThenRuns() {
        assertTrue(choice(BotStyle.RUNNER, 6, new int[]{10, 20}).isEnter());
        Move move = choice(BotStyle.RUNNER, 6, new int[]{10, 20, 30});
        assertEquals(30, move.from());
        int finish = game.board().finishIndex();
        assertTrue(choice(BotStyle.RUNNER, 6, new int[]{10, 20, finish}).isEnter(), "a finished piece doesn't run");
    }

    @Test
    void theCleverOneMakesAWallOfTwo() {
        int wall = plainFrom(22);
        int[] mine = {wall, wall - 4, 3, Piece.IN_CASTLE};
        Move move = choice(BotStyle.CLEVER, 4, mine, greenAt(wall) - 5);
        assertEquals(wall, move.to());
        assertTrue(new BoardSight(game, move).isSafeAfter());
    }

    @Test
    void theCleverOneSavesThePieceThatHasMoreToLose() {
        int far = plainFrom(30);
        Move move = choice(BotStyle.CLEVER, 5, new int[]{far, 9}, greenAt(far) - 3);
        assertEquals(far, move.from());
    }

    @Test
    void theCleverOneKnowsMoreAnswers() {
        Question hard = new Question(2, QuestionLevel.HARD, "T", "Q?", List.of("a", "b", "c", "d"), 2);
        ComputerPlayer computer = new ComputerPlayer(new Random(3));
        int clever = 0;
        int normal = 0;
        for (int i = 0; i < 2000; i++) {
            clever += computer.answer(hard, BotStyle.CLEVER) == 2 ? 1 : 0;
            normal += computer.answer(hard, BotStyle.RUNNER) == 2 ? 1 : 0;
        }
        assertTrue(clever > 1100 && clever < 1300, "clever " + clever);
        assertTrue(normal > 800 && normal < 1000, "normal " + normal);
        for (QuestionLevel level : QuestionLevel.values()) {
            assertTrue(BotStyle.CLEVER.strategy().knows(level) <= 1);
        }
    }

    @Test
    void theChanceOfAHitFollowsTheDiceOfTheLevel() {
        Map<Difficulty, BoardSight> sights = new EnumMap<>(Difficulty.class);
        for (Difficulty level : Difficulty.values()) {
            table(BotStyle.CLEVER, level);
            sights.put(level, new BoardSight(game, new Move(red.pieces().get(0), 3, 5)));
        }
        assertEquals(1 / 6.0, sights.get(Difficulty.EASY).chanceOf(6), 1e-9);
        assertEquals(1 / 6.0, sights.get(Difficulty.EASY).chanceOf(1), 1e-9);
        assertEquals(0, sights.get(Difficulty.EASY).chanceOf(7));
        assertEquals(0, sights.get(Difficulty.EASY).chanceOf(0));
        assertEquals(2 / 18.0, sights.get(Difficulty.MEDIUM).chanceOf(4), 1e-9, "4 x 1 and 2 x 2");
        assertEquals(1 / 18.0, sights.get(Difficulty.MEDIUM).chanceOf(12), 1e-9);
        assertEquals(1 / 36.0, sights.get(Difficulty.HARD).chanceOf(30), 1e-9);
        assertEquals(0, sights.get(Difficulty.HARD).chanceOf(29));
    }

    @Test
    void riskIsTheChanceToBeCaptured() {
        int at = plainFrom(20);
        place(red, new int[]{at - 2, 5});
        place(green, new int[]{greenAt(at) - 3});
        Piece moved = red.pieces().get(0);
        BoardSight sight = new BoardSight(game, new Move(moved, at - 2, at));
        assertEquals(1 / 6.0, sight.riskAfter(moved), 1e-9);
        assertEquals(0, sight.riskAfter(red.pieces().get(2)), "in the castle nobody can take it");
        green.pieces().get(1).moveTo(greenAt(at) - 4);
        assertEquals(1 - 25 / 36.0, sight.riskAfter(moved), 1e-9, "two hunters");
        red.pieces().get(1).moveTo(at);
        assertEquals(0, sight.riskAfter(moved), "two together are a wall");
        assertEquals(0, sight.riskAfter(red.pieces().get(1)));
        assertEquals(1 - 25 / 36.0, sight.riskBefore(red.pieces().get(1)), 1e-9, "before the move it was alone");
    }

    @Test
    void aCapturedPieceIsNoDangerAnyMore() {
        int at = plainFrom(20);
        place(red, new int[]{at - 2, at + 3});
        place(green, new int[]{greenAt(at)});
        Piece other = red.pieces().get(1);
        BoardSight sight = new BoardSight(game, new Move(red.pieces().get(0), at - 2, at));
        assertSame(green.pieces().get(0), sight.victim());
        assertEquals(0, sight.riskAfter(other));
        assertNull(new BoardSight(game, new Move(red.pieces().get(0), at - 2, at - 1)).victim());
    }

    @Test
    @Tag("many-games")
    void everyCharacterWinsItsShare() {
        BotStyle[] four = {BotStyle.ATTACKER, BotStyle.CAREFUL, BotStyle.RUNNER, BotStyle.CLEVER};
        Map<BotStyle, Integer> won = new EnumMap<>(BotStyle.class);
        int games = 400;
        for (int i = 0; i < games; i++) {
            Random random = new Random(i);
            GameConfig.Builder config = GameConfig.builder().difficulty(Difficulty.EASY);
            for (int seat = 0; seat < 4; seat++) {
                config.seat("P" + (char) ('a' + seat), PlayerColor.values()[seat], true, four[(seat + i) % 4]);
            }
            Game played = new Game(config.build(), BoardFactory.create(Difficulty.EASY, random), random);
            ComputerPlayer computer = new ComputerPlayer(random);
            played.start();
            while (played.ranking().isEmpty()) {
                if (played.phase() == TurnPhase.ROLL) {
                    played.roll();
                } else {
                    played.play(computer.chooseMove(played, played.legalMoves()));
                }
            }
            won.merge(played.ranking().get(0).style(), 1, Integer::sum);
        }
        for (BotStyle style : four) {
            assertTrue(won.get(style) > games / 10 && won.get(style) < games * 45 / 100, won.toString());
        }
    }

    @Test
    void aSavedGameKeepsTheCharacters() throws Exception {
        table(BotStyle.CLEVER, Difficulty.HARD);
        game.start();
        SavedGame saved = SavedGameStore.read(SavedGameStore.write(game.snapshot()));
        assertEquals(BotStyle.CLEVER, saved.seats().get(0).style());
        assertEquals(BotStyle.NORMAL, saved.seats().get(1).style());
        assertSame(BotStyle.CLEVER, Game.restore(saved, null, new Random(1)).players().get(0).style());
    }

    @Test
    void aNormalGameIsWrittenAsBefore() throws Exception {
        game.start();
        String text = SavedGameStore.write(game.snapshot());
        assertTrue(Arrays.stream(text.split("\\R")).anyMatch("player.0=RED true 0 false"::equals), text);
    }

    @Test
    void aPersonHasNoCharacter() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED, false, BotStyle.CLEVER)
                .seat("Lama", PlayerColor.GREEN).build();
        assertSame(BotStyle.NORMAL, config.seats().get(0).style());
    }

    @Test
    void theListGoesRound() {
        List<BotStyle> seen = new ArrayList<>();
        BotStyle style = BotStyle.NORMAL;
        do {
            seen.add(style);
            style = style.next(1);
        } while (style != BotStyle.NORMAL);
        assertEquals(List.of(BotStyle.values()), seen);
        assertSame(BotStyle.CLEVER, BotStyle.NORMAL.next(-1));
        assertEquals(5, Arrays.stream(BotStyle.values()).map(BotStyle::displayName).distinct().count());
        assertTrue(Arrays.stream(BotStyle.values()).noneMatch(s -> s.description().isBlank()));
    }

    private double points(BotStyle style, int piece, int to) {
        Piece moved = red.pieces().get(piece);
        return style.strategy().score(game, new Move(moved, moved.position(), to));
    }

    /** The first safe square on Red's track after this one. */
    private int safeFrom(int from) {
        for (int i = from; i < game.board().homeColumnStart(); i++) {
            Square square = game.board().route(PlayerColor.RED).get(i);
            if (square.isProtected() && square.isTrack()) {
                return i;
            }
        }
        throw new IllegalStateException("No such square");
    }

    @Test
    void thePointsOfTheAttacker() {
        int finish = game.board().finishIndex();
        int at = plainFrom(20);
        place(red, new int[]{at - 2, finish - 2});
        assertEquals(at * 0.1, points(BotStyle.ATTACKER, 0, at), 1e-9, "nobody is near");
        assertEquals(90 + finish * 0.1, points(BotStyle.ATTACKER, 1, finish), 1e-9);
        assertEquals(60, points(BotStyle.ATTACKER, 2, 0), 1e-9);
        int prey = plainFrom(at + 1);
        place(green, new int[]{greenAt(prey)});
        double worth = 0.5 + greenAt(prey) / (double) finish;
        assertEquals(at * 0.1 + 120 * worth / 6, points(BotStyle.ATTACKER, 0, at), 1e-9, "it can hit next turn");
        green.pieces().get(0).moveTo(greenAt(at));
        assertEquals(200 + 100.0 * greenAt(at) / finish, points(BotStyle.ATTACKER, 0, at), 1e-9);
    }

    @Test
    void thePointsOfTheCarefulOne() {
        int finish = game.board().finishIndex();
        int at = plainFrom(20);
        int safe = safeFrom(10);
        place(red, new int[]{at - 1, finish - 2, safe, safe - 1});
        boolean leavesPlain = !game.board().route(PlayerColor.RED).get(at - 1).isProtected();
        assertEquals((leavesPlain ? 0 : -25) + at * 0.1, points(BotStyle.CAREFUL, 0, at), 1e-9);
        assertEquals(120 + 60 - 25 + finish * 0.1, points(BotStyle.CAREFUL, 1, finish), 1e-9);
        assertEquals(60 + safe * 0.1, points(BotStyle.CAREFUL, 3, safe), 1e-9, "from a plain square to a safe one");
        double leaves = points(BotStyle.CAREFUL, 2, safe + 1);
        assertEquals(-25 + (safe + 1) * 0.1, leaves, 1e-9, "a safe square is left behind");
        green.pieces().get(0).moveTo(greenAt(at) - 3);
        assertEquals((leavesPlain ? 50 : -25) - 90 + at * 0.1, points(BotStyle.CAREFUL, 0, at), 1e-9, "out of danger into danger");
        green.pieces().get(0).moveTo(greenAt(at));
        assertEquals((leavesPlain ? 45 : 20) + at * 0.1, points(BotStyle.CAREFUL, 0, at), 1e-9, "a quiet capture");
    }

    @Test
    void theCarefulOneKeepsItsWall() {
        int at = plainFrom(20);
        place(red, new int[]{at, at, 3});
        BoardSight sight = new BoardSight(game, new Move(red.pieces().get(0), at, at + 1));
        assertTrue(sight.isSafeAt(at), "a friend stands there");
        assertFalse(sight.isSafeAt(plainFrom(at + 1)), "a plain square alone");
        assertTrue(sight.isSafeAt(game.board().homeColumnStart()));
        assertTrue(sight.isSafeAt(safeFrom(10)));
    }

    @Test
    void thePointsOfTheCleverOne() {
        double finish = game.board().finishIndex();
        int at = plainFrom(20);
        int home = game.board().homeColumnStart();
        place(red, new int[]{at - 2, (int) finish - 2, home - 1});
        assertEquals(100 * 2 / finish, points(BotStyle.CLEVER, 0, at), 1e-9, "only the way");
        assertEquals(100 * (2 / finish + 0.35), points(BotStyle.CLEVER, 1, (int) finish), 1e-9);
        assertEquals(120, points(BotStyle.CLEVER, 3, 0), 1e-9);
        assertEquals(100 * (2 / finish + 0.1), points(BotStyle.CLEVER, 2, home + 1), 1e-9);
        green.pieces().get(0).moveTo(greenAt(at));
        assertEquals(100 * (2 / finish + 0.15 + greenAt(at) / finish), points(BotStyle.CLEVER, 0, at), 1e-9, "a capture");
    }

    @Test
    void theCleverOneCountsWhatItCanLose() {
        double finish = game.board().finishIndex();
        int at = plainFrom(20);
        int home = game.board().homeColumnStart();
        place(red, new int[]{at, home + 1});
        place(green, new int[]{greenAt(at) - 3});
        double stays = points(BotStyle.CLEVER, 1, home + 2);
        assertEquals(100 * (1 / finish + 0.1), stays, 1e-9, "the other piece stays in the same danger");
        int next = plainFrom(at + 1);
        double chance = greenAt(next) - greenAt(at) + 3 <= 6 ? 1 / 6.0 : 0;
        double saved = 1.8 * ((0.15 + at / finish) / 6 - chance * (0.15 + next / finish));
        assertEquals(100 * ((next - at) / finish + saved), points(BotStyle.CLEVER, 0, next), 1e-9);
        assertEquals((next - at) / finish, new BoardSight(game, new Move(red.pieces().get(0), at, next)).steps(), 1e-9);
    }

    @Test
    void aThreatNeedsAPieceThatStandsAlone() {
        int prey = plainFrom(24);
        place(red, new int[]{prey - 5});
        BoardSight sight = new BoardSight(game, new Move(red.pieces().get(0), prey - 5, prey - 4));
        assertEquals(0, sight.threatAfter());
        green.pieces().get(0).moveTo(greenAt(prey));
        double alone = (0.5 + sight.progress(greenAt(prey))) / 6;
        assertEquals(alone, sight.threatAfter(), 1e-9);
        red.pieces().get(1).moveTo(prey + 3);
        assertEquals(alone, sight.threatAfter(), 1e-9, "its own pieces are no prey");
        green.pieces().get(1).moveTo(greenAt(prey));
        assertEquals(0, sight.threatAfter(), "a wall can't be captured");
        int safe = safeFrom(20);
        green.pieces().get(1).moveTo(Piece.IN_CASTLE);
        green.pieces().get(0).moveTo(greenAt(safe));
        assertEquals(0, new BoardSight(game, new Move(red.pieces().get(0), safe - 3, safe - 2)).threatAfter());
        green.pieces().get(0).moveTo(game.board().finishIndex());
        assertEquals(0, sight.threatAfter(), "it has finished");
    }
}
