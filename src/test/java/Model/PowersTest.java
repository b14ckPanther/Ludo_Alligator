package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The powers of the guardians. They are an extra: in a normal game nobody ever has one. */
class PowersTest {
    private Game game;
    private List<String> events;
    private Rolls rolls;

    /** A die that shows the numbers it is told. */
    private static final class Rolls extends Random {
        private final List<Integer> next = new ArrayList<>();

        @Override
        public int nextInt(int bound) {
            return bound == 6 && next != null && !next.isEmpty() ? next.remove(0) - 1 : super.nextInt(bound);
        }
    }

    @BeforeEach
    void setUp() {
        game = game(true, false, Difficulty.EASY);
    }

    private Game game(boolean powers, boolean computers, Difficulty difficulty) {
        rolls = new Rolls();
        rolls.setSeed(4);
        GameConfig.Builder config = GameConfig.builder().difficulty(difficulty).powers(powers);
        for (PlayerColor color : PlayerColor.values()) {
            config.seat("P" + color, color, computers);
        }
        Game made = new Game(config.build(), BoardFactory.create(difficulty, new Random(4)), rolls);
        events = new ArrayList<>();
        made.addListener(new GameListener() {
            @Override
            public void powerGained(Player player, Power power) {
                events.add("gained " + power);
            }

            @Override
            public void powerUsed(Player player, Power power, Piece piece) {
                events.add("used " + power + " " + piece);
            }

            @Override
            public void shieldEnded(Piece piece) {
                events.add("shield over " + piece);
            }

            @Override
            public void captured(Piece attacker, Piece victim) {
                events.add("captured " + victim);
            }
        });
        return made;
    }

    private Player player(PlayerColor color) {
        return game.playerOf(color);
    }

    private Piece piece(PlayerColor color, int number) {
        return player(color).pieces().get(number);
    }

    /** Where a piece of this color stands when it is on this square of Red's way. */
    private int at(PlayerColor color, int redIndex) {
        return game.board().route(color).indexOf(game.board().route(PlayerColor.RED).get(redIndex));
    }

    private void start(PlayerColor color, int... next) {
        game.startWith(player(color));
        rolls.next.addAll(Arrays.stream(next).boxed().toList());
        game.start();
    }

    private void ready(PlayerColor color) {
        game.powers().rolled(game, player(color), new DiceRoll(6));
    }

    private PowerUse use(Piece piece) {
        return game.powerUses().stream().filter(u -> u.piece() == piece).findFirst().orElseThrow();
    }

    @Test
    void aNormalGameHasNoPowers() {
        game = game(false, false, Difficulty.EASY);
        start(PlayerColor.GREEN, 6);
        game.roll();
        assertFalse(game.powers().areOn());
        assertTrue(game.powerUses().isEmpty());
        assertNull(game.powers().stateOf(PlayerColor.GREEN));
        assertNull(game.snapshot().powers());
        assertTrue(events.isEmpty());
    }

    @Test
    void theNormalGameIsWhatThePlayerGetsWithoutAsking() {
        assertFalse(GameConfig.builder().difficulty(Difficulty.EASY).seat("A", PlayerColor.RED).seat("B", PlayerColor.BLUE)
                .build().powers());
    }

    @Test
    void theFirstSixBringsThePowerOnce() {
        start(PlayerColor.GREEN, 6, 6);
        assertEquals(Powers.State.WAITING, game.powers().stateOf(PlayerColor.GREEN));
        game.roll();
        assertEquals(Powers.State.READY, game.powers().stateOf(PlayerColor.GREEN));
        game.play(game.legalMoves().get(0));
        game.roll();
        assertEquals(List.of("gained SHIELD"), events);
        assertEquals(Powers.State.WAITING, game.powers().stateOf(PlayerColor.RED));
    }

    @Test
    void anotherNumberBringsNothing() {
        start(PlayerColor.GREEN, 5);
        game.roll();
        assertTrue(events.isEmpty());
    }

    @Test
    void everyColorHasItsOwnPower() {
        assertEquals(4, Arrays.stream(PlayerColor.values()).map(Power::of).distinct().count());
        assertThrows(IllegalArgumentException.class, () -> Power.of(null));
        for (Power power : Power.values()) {
            assertSame(power, Power.of(power.color()));
            assertFalse(power.title().isBlank() || power.text().isBlank());
        }
    }

    @Test
    void nobodyCapturesAShieldedPieceUntilTheNextTurn() {
        Piece mine = piece(PlayerColor.GREEN, 0);
        mine.moveTo(at(PlayerColor.GREEN, 29));
        Piece yellow = piece(PlayerColor.YELLOW, 0);
        yellow.moveTo(at(PlayerColor.YELLOW, 29) - 2);
        ready(PlayerColor.GREEN);
        start(PlayerColor.GREEN, 1, 2);
        piece(PlayerColor.GREEN, 1).moveTo(3);
        assertEquals(2, game.powerUses().size(), "the two pieces on the way");
        game.usePower(use(mine));
        assertSame(mine, game.powers().shielded());
        assertEquals(TurnPhase.ROLL, game.phase(), "the power doesn't take the turn");
        assertTrue(game.powerUses().isEmpty(), "only once");
        game.roll();
        game.play(game.legalMoves().stream().filter(m -> m.piece() != mine).findFirst().orElseThrow());
        assertSame(mine, game.powers().shielded(), "it still holds in the turn of the next player");
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(at(PlayerColor.GREEN, 29), mine.position(), "not captured");
        assertEquals(yellow.position(), at(PlayerColor.YELLOW, 29));
        assertFalse(events.contains("captured " + mine));
        while (game.currentPlayer().color() != PlayerColor.GREEN) {
            game.nextPlayer();
        }
        assertNull(game.powers().shielded());
        assertTrue(events.contains("shield over " + mine));
    }

    @Test
    void aShieldNeedsAPieceOnTheTrack() {
        ready(PlayerColor.GREEN);
        start(PlayerColor.GREEN);
        assertTrue(game.powerUses().isEmpty(), "all in the castle");
        piece(PlayerColor.GREEN, 0).moveTo(game.board().homeColumnStart());
        piece(PlayerColor.GREEN, 1).moveTo(game.board().finishIndex());
        assertTrue(game.powerUses().isEmpty(), "at home nobody can capture anyway");
        piece(PlayerColor.GREEN, 2).moveTo(4);
        assertEquals(List.of(new PowerUse(Power.SHIELD, piece(PlayerColor.GREEN, 2))), game.powerUses());
    }

    @Test
    void thePhoenixSavesHalfOfTheWay() {
        Piece red = piece(PlayerColor.RED, 0);
        red.moveTo(29);
        piece(PlayerColor.GREEN, 0).moveTo(at(PlayerColor.GREEN, 29) - 2);
        ready(PlayerColor.RED);
        start(PlayerColor.GREEN, 2);
        game.roll();
        game.play(game.legalMoves().get(0));
        assertEquals(14, red.position());
        assertEquals(List.of("gained REBIRTH", "used REBIRTH Red 1"), events);
        // the second time it goes to the castle like everybody
        piece(PlayerColor.GREEN, 0).moveTo(at(PlayerColor.GREEN, 14));
        game.captureAt(piece(PlayerColor.GREEN, 0));
        assertTrue(red.inCastle());
    }

    @Test
    void withoutAPowerRedGoesToTheCastle() {
        piece(PlayerColor.RED, 0).moveTo(29);
        piece(PlayerColor.GREEN, 0).moveTo(at(PlayerColor.GREEN, 29));
        game.captureAt(piece(PlayerColor.GREEN, 0));
        assertTrue(piece(PlayerColor.RED, 0).inCastle());
        assertEquals(List.of("captured Red 1"), events);
    }

    @Test
    void thePhoenixDoesNotHelpTheOthers() {
        ready(PlayerColor.RED);
        ready(PlayerColor.GREEN);
        Piece green = piece(PlayerColor.GREEN, 0);
        green.moveTo(at(PlayerColor.GREEN, 29));
        piece(PlayerColor.RED, 0).moveTo(29);
        game.captureAt(piece(PlayerColor.RED, 0));
        assertTrue(green.inCastle());
    }

    @Test
    void thePhoenixGoesRoundABlock() {
        ready(PlayerColor.RED);
        piece(PlayerColor.RED, 0).moveTo(29);
        piece(PlayerColor.GREEN, 0).moveTo(at(PlayerColor.GREEN, 29));
        piece(PlayerColor.BLUE, 0).moveTo(at(PlayerColor.BLUE, 14));
        piece(PlayerColor.BLUE, 1).moveTo(at(PlayerColor.BLUE, 14));
        game.captureAt(piece(PlayerColor.GREEN, 0));
        assertEquals(13, piece(PlayerColor.RED, 0).position());
    }

    @Test
    void theFoxRollsAgain() {
        piece(PlayerColor.YELLOW, 0).moveTo(5);
        ready(PlayerColor.YELLOW);
        start(PlayerColor.YELLOW, 1, 5);
        assertTrue(game.powerUses().isEmpty(), "there is no number yet");
        game.roll();
        game.usePower(new PowerUse(Power.TRICK, null));
        assertEquals(5, game.lastRoll().step());
        assertEquals(TurnPhase.CHOOSE_MOVE, game.phase());
        assertEquals(10, game.legalMoves().get(0).to());
        assertTrue(game.powerUses().isEmpty());
        assertTrue(events.contains("used TRICK null"));
    }

    @Test
    void aTrickedSixGivesNoSecondRoll() {
        piece(PlayerColor.YELLOW, 0).moveTo(5);
        start(PlayerColor.YELLOW, 6, 2);
        game.roll();
        assertEquals(1, game.sixesInRow());
        game.usePower(game.powerUses().get(0));
        assertEquals(0, game.sixesInRow());
        game.play(game.legalMoves().get(0));
        assertNotYellow();
    }

    private void assertNotYellow() {
        assertTrue(game.currentPlayer().color() != PlayerColor.YELLOW, "the turn passes");
    }

    @Test
    void aSixAfterTheTrickCounts() {
        piece(PlayerColor.YELLOW, 0).moveTo(5);
        ready(PlayerColor.YELLOW);
        start(PlayerColor.YELLOW, 3, 6);
        game.roll();
        game.usePower(game.powerUses().get(0));
        assertEquals(1, game.sixesInRow());
        game.play(game.legalMoves().get(0));
        assertSame(PlayerColor.YELLOW, game.currentPlayer().color());
    }

    @Test
    void theSharkTakesHalfOfTheWay() {
        Piece hunter = piece(PlayerColor.BLUE, 0);
        hunter.moveTo(at(PlayerColor.BLUE, 10));
        Piece prey = piece(PlayerColor.RED, 0);
        prey.moveTo(16);
        piece(PlayerColor.RED, 1).moveTo(17);
        piece(PlayerColor.RED, 2).moveTo(9);
        ready(PlayerColor.BLUE);
        start(PlayerColor.BLUE);
        assertEquals(List.of(new PowerUse(Power.BITE, prey)), game.powerUses(), "six in front, not seven, not behind");
        game.usePower(game.powerUses().get(0));
        assertEquals(8, prey.position());
        assertEquals(TurnPhase.ROLL, game.phase());
        assertEquals(Powers.State.USED, game.powers().stateOf(PlayerColor.BLUE));
    }

    @Test
    void theSharkHasNoPreyInTheCastleOrOnTheStartOrBehindAShield() {
        piece(PlayerColor.BLUE, 0).moveTo(at(PlayerColor.BLUE, 10));
        Piece green = piece(PlayerColor.GREEN, 0);
        green.moveTo(0);
        assertEquals(13, game.board().route(PlayerColor.RED).indexOf(game.squareOf(green)));
        ready(PlayerColor.BLUE);
        ready(PlayerColor.GREEN);
        start(PlayerColor.BLUE);
        assertTrue(game.powerUses().isEmpty(), "on its start square it has nothing to lose");
        green.moveTo(3);
        assertEquals(1, game.powerUses().size());
        game.powers().fill(game, new SavedGame.Powers(states(Powers.State.READY), 0));
        assertTrue(game.powerUses().isEmpty(), "the dragon is there");
    }

    private static Map<PlayerColor, Powers.State> states(Powers.State state) {
        return Map.of(PlayerColor.RED, state, PlayerColor.GREEN, state, PlayerColor.YELLOW, state, PlayerColor.BLUE, state);
    }

    @Test
    void aPowerWaitsForItsMoment() {
        piece(PlayerColor.BLUE, 0).moveTo(at(PlayerColor.BLUE, 10));
        piece(PlayerColor.RED, 0).moveTo(14);
        ready(PlayerColor.BLUE);
        assertTrue(game.powerUses().isEmpty(), "the game didn't start");
        start(PlayerColor.BLUE, 3);
        PowerUse bite = game.powerUses().get(0);
        game.pause();
        assertThrows(IllegalArgumentException.class, () -> game.usePower(bite));
        game.resume();
        game.roll();
        assertThrows(IllegalArgumentException.class, () -> game.usePower(bite), "the shark comes before the roll");
        assertEquals(Powers.State.READY, game.powers().stateOf(PlayerColor.BLUE));
        assertThrows(IllegalArgumentException.class, () -> game.powers().use(game, new PowerUse(Power.REBIRTH, null)));
    }

    @Test
    void aSavedGameKeepsThePowers() throws Exception {
        piece(PlayerColor.GREEN, 2).moveTo(9);
        ready(PlayerColor.GREEN);
        ready(PlayerColor.RED);
        start(PlayerColor.GREEN);
        game.usePower(game.powerUses().get(0));
        SavedGame saved = SavedGameStore.read(SavedGameStore.write(game.snapshot()));
        assertEquals(game.snapshot().powers(), saved.powers());
        Game again = Game.restore(saved, null, new Random(1));
        assertEquals("Green 3", again.powers().shielded().toString());
        assertEquals(Powers.State.USED, again.powers().stateOf(PlayerColor.GREEN));
        assertEquals(Powers.State.READY, again.powers().stateOf(PlayerColor.RED));
        assertEquals(Powers.State.WAITING, again.powers().stateOf(PlayerColor.BLUE));
    }

    @Test
    void aNormalGameIsSavedAsBefore() throws Exception {
        game = game(false, false, Difficulty.EASY);
        start(PlayerColor.RED);
        String text = SavedGameStore.write(game.snapshot());
        assertFalse(text.contains("power") || text.contains("shield"));
        assertFalse(Game.restore(SavedGameStore.read(text), null, new Random(1)).powers().areOn());
    }

    @Test
    void mixedUpPowersAreNotLoaded() {
        SavedGame.Powers wrong = new SavedGame.Powers(Map.of(PlayerColor.RED, Powers.State.READY), -1);
        assertThrows(IllegalArgumentException.class, () -> game.powers().fill(game, wrong));
    }

    // ------------------------------------------------------------------ the computer

    private Optional<PowerUse> computer() {
        return new ComputerPlayer(new Random(1)).choosePower(game);
    }

    @Test
    void theComputerKeepsAPowerItDoesNotNeed() {
        assertTrue(computer().isEmpty());
        piece(PlayerColor.GREEN, 0).moveTo(20);
        ready(PlayerColor.GREEN);
        start(PlayerColor.GREEN, 2);
        assertTrue(computer().isEmpty(), "it looks at the roll first");
        game.roll();
        assertTrue(computer().isEmpty(), "nobody is near");
    }

    @Test
    void theComputerShieldsThePieceInDanger() {
        Piece mine = piece(PlayerColor.GREEN, 0);
        mine.moveTo(at(PlayerColor.GREEN, 41));
        piece(PlayerColor.YELLOW, 0).moveTo(at(PlayerColor.YELLOW, 41) - 3);
        piece(PlayerColor.GREEN, 1).moveTo(mine.position() + 6);
        piece(PlayerColor.GREEN, 2).moveTo(2);
        ready(PlayerColor.GREEN);
        start(PlayerColor.GREEN, 1);
        game.roll();
        BoardSight sight = new BoardSight(game, game.legalMoves().get(2));
        assertEquals(1 / 6.0, sight.riskAfter(mine), 1e-9);
        Optional<PowerUse> chosen = computer();
        assertTrue(chosen.isPresent());
        game.usePower(chosen.get());
        assertEquals(0, new BoardSight(game, game.legalMoves().get(2)).riskAfter(chosen.get().piece()));
        assertEquals(0, new BoardSight(game, game.legalMoves().get(2)).riskBefore(chosen.get().piece()));
    }

    @Test
    void theComputerTricksASmallNumberOnly() {
        piece(PlayerColor.YELLOW, 0).moveTo(5);
        ready(PlayerColor.YELLOW);
        start(PlayerColor.YELLOW, 2);
        game.roll();
        assertTrue(computer().isPresent(), "a two is little");
        game = game(true, false, Difficulty.EASY);
        piece(PlayerColor.YELLOW, 0).moveTo(5);
        ready(PlayerColor.YELLOW);
        start(PlayerColor.YELLOW, 3);
        game.roll();
        assertTrue(computer().isEmpty(), "a three is fine");
    }

    @Test
    void theComputerKeepsASmallNumberThatCaptures() {
        piece(PlayerColor.YELLOW, 0).moveTo(at(PlayerColor.YELLOW, 41) - 1);
        piece(PlayerColor.GREEN, 0).moveTo(at(PlayerColor.GREEN, 41));
        ready(PlayerColor.YELLOW);
        start(PlayerColor.YELLOW, 1);
        game.roll();
        assertTrue(computer().isEmpty());
    }

    @Test
    void theComputerBitesOnlyAPieceThatWalkedFar() {
        piece(PlayerColor.BLUE, 0).moveTo(at(PlayerColor.BLUE, 10));
        piece(PlayerColor.RED, 0).moveTo(14);
        ready(PlayerColor.BLUE);
        start(PlayerColor.BLUE);
        assertTrue(computer().isEmpty(), "a quarter of the way");
        piece(PlayerColor.YELLOW, 0).moveTo(at(PlayerColor.YELLOW, 12));
        piece(PlayerColor.YELLOW, 1).moveTo(at(PlayerColor.YELLOW, 15));
        assertSame(piece(PlayerColor.YELLOW, 1), computer().orElseThrow().piece());
    }

    @Test
    @Tag("many-games")
    void wholeGamesWithPowersEndAndNobodyIsMuchStronger() {
        for (Difficulty difficulty : Difficulty.values()) {
            int[] won = new int[4];
            int games = 300;
            for (int i = 0; i < games; i++) {
                game = game(true, true, difficulty);
                rolls.setSeed(i);
                game.startWith(game.players().get(i % 4));
                game.start();
                ComputerPlayer computer = new ComputerPlayer(rolls);
                for (int n = 0; game.ranking().isEmpty(); n++) {
                    assertTrue(n < 20_000, "the game doesn't end");
                    Optional<PowerUse> power = computer.choosePower(game);
                    if (power.isPresent()) {
                        game.usePower(power.get());
                    } else {
                        switch (game.phase()) {
                            case ROLL -> game.roll();
                            case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
                            default -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
                        }
                    }
                }
                won[game.ranking().get(0).color().ordinal()]++;
            }
            for (int wins : won) {
                assertTrue(wins > games * 15 / 100 && wins < games * 36 / 100, difficulty + Arrays.toString(won));
            }
        }
    }
}
