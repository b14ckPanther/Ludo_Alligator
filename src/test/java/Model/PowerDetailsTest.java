package Model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The powers: what the log and the screen hear, the limits of the shark and the phoenix, and what a computer thinks. */
class PowerDetailsTest {
    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> heard = new ArrayList<>();
    private Game game;

    @BeforeEach
    void setUp() {
        game = game(Difficulty.EASY, 4);
    }

    private Game game(Difficulty difficulty, long seed) {
        Random random = new Random(seed) {
            @Override
            public int nextInt(int bound) {
                return bound == 6 && dice != null && !dice.isEmpty() ? dice.poll() - 1 : super.nextInt(bound);
            }
        };
        GameConfig.Builder config = GameConfig.builder().difficulty(difficulty).powers(true);
        for (PlayerColor color : PlayerColor.values()) {
            config.seat("P" + color, color);
        }
        Game made = new Game(config.build(), BoardFactory.create(difficulty, new Random(4)), random);
        made.addListener(new GameListener() {
            @Override
            public void pieceMoved(Piece piece, int from, int to) {
                heard.add(piece + " " + from + " to " + to);
            }

            @Override
            public void phaseChanged(TurnPhase phase) {
                heard.add(phase.name());
            }
        });
        return made;
    }

    private Piece put(PlayerColor color, int number, int position) {
        Piece piece = game.playerOf(color).pieces().get(number);
        piece.moveTo(position);
        return piece;
    }

    /** Where a piece of this color stands when it is on this square of Red's way. */
    private int at(PlayerColor color, int redIndex) {
        return game.board().route(color).indexOf(game.board().route(PlayerColor.RED).get(redIndex));
    }

    private void start(PlayerColor color, int... next) {
        game.powers().rolled(game, game.playerOf(color), new DiceRoll(6));
        game.startWith(game.playerOf(color));
        for (int face : next) {
            dice.add(face);
        }
        game.start();
    }

    private void assertLogged(String line) {
        assertTrue(game.recentLog().contains(line), line + " is not in " + game.recentLog());
    }

    private Optional<PowerUse> computer() {
        return new ComputerPlayer(new Random(1)).choosePower(game);
    }

    @Test
    void theShieldIsInTheLogAndTheScreenGoesOn() {
        Piece mine = put(PlayerColor.GREEN, 0, 5);
        start(PlayerColor.GREEN);
        assertLogged("PGREEN gets a power: " + Power.SHIELD.title());
        heard.clear();
        game.usePower(game.powerUses().get(0));
        assertLogged("PGREEN puts a shield around " + mine);
        assertEquals(List.of("ROLL"), heard, "the game still waits for the roll");
    }

    @Test
    void theTrickIsInTheLog() {
        put(PlayerColor.YELLOW, 0, 5);
        start(PlayerColor.YELLOW, 1, 5);
        game.roll();
        game.usePower(game.powerUses().get(0));
        assertLogged("PYELLOW tricks the dice and rolls again");
    }

    @Test
    void theBiteIsInTheLog() {
        put(PlayerColor.BLUE, 0, at(PlayerColor.BLUE, 10));
        Piece prey = put(PlayerColor.RED, 0, 14);
        start(PlayerColor.BLUE);
        game.usePower(game.powerUses().get(0));
        assertLogged("The shark of PBLUE bites " + prey);
    }

    @Test
    void theRescueIsInTheLogAndOnTheScreen() {
        Piece red = put(PlayerColor.RED, 0, 29);
        Piece green = put(PlayerColor.GREEN, 0, at(PlayerColor.GREEN, 29));
        start(PlayerColor.RED);
        heard.clear();
        game.captureAt(green);
        assertEquals(List.of(red + " 29 to 14"), heard);
        assertLogged("PRED captured " + red + ", the phoenix saves it");
    }

    @Test
    void thePhoenixCantHelpWhenTheWholeWayBackIsBlocked() {
        Piece red = put(PlayerColor.RED, 0, 2);
        Piece green = put(PlayerColor.GREEN, 0, at(PlayerColor.GREEN, 2));
        for (int number = 0; number < 2; number++) {
            put(PlayerColor.BLUE, number, at(PlayerColor.BLUE, 1));
            put(PlayerColor.YELLOW, number, at(PlayerColor.YELLOW, 0));
        }
        start(PlayerColor.RED);
        game.captureAt(green);
        assertTrue(red.inCastle());
        assertEquals(Powers.State.READY, game.powers().stateOf(PlayerColor.RED), "it is not used up");
    }

    @Test
    void theSharkNeedsAPieceInFrontNotOnTheSameSquare() {
        int safe = IntStream.range(8, 30).filter(i -> game.board().route(PlayerColor.RED).get(i).type() == SquareType.SAFE)
                .filter(i -> at(PlayerColor.BLUE, i) > 0).findFirst().orElseThrow();
        put(PlayerColor.BLUE, 0, at(PlayerColor.BLUE, safe));
        put(PlayerColor.RED, 0, safe);
        start(PlayerColor.BLUE);
        assertTrue(game.powerUses().isEmpty());
    }

    // ------------------------------------------------------------------ the computer

    /** From here on the first place on Green's way where a piece is in the open, on this square and on the next. */
    private int open(int from) {
        List<Square> way = game.board().route(PlayerColor.GREEN);
        List<Square> yellow = game.board().route(PlayerColor.YELLOW);
        return IntStream.range(from, game.board().homeColumnStart() - 1)
                .filter(i -> !way.get(i).isProtected() && !way.get(i + 1).isProtected())
                .filter(i -> yellow.indexOf(way.get(i)) > 2).findFirst().orElseThrow();
    }

    private void yellowBehind(int number, int greenPlace) {
        put(PlayerColor.YELLOW, number,
                game.board().route(PlayerColor.YELLOW).indexOf(game.board().route(PlayerColor.GREEN).get(greenPlace)) - 2);
    }

    @Test
    void theComputerShieldsThePieceThatWalkedFurther() {
        int near = open(22);
        int far = open(near + 12);
        put(PlayerColor.GREEN, 0, near);
        Piece worth = put(PlayerColor.GREEN, 1, far);
        yellowBehind(0, near);
        yellowBehind(1, far);
        start(PlayerColor.GREEN, 1);
        game.roll();
        assertSame(worth, computer().orElseThrow().piece());
    }

    @Test
    void aSmallLossIsNotWorthTheShield() {
        // Red stands behind Green, who has only just begun
        int place = IntStream.range(1, 9).filter(i -> !game.board().route(PlayerColor.GREEN).get(i).isProtected()
                && !game.board().route(PlayerColor.GREEN).get(i + 1).isProtected()).findFirst().orElseThrow();
        put(PlayerColor.GREEN, 0, place);
        int red = game.board().route(PlayerColor.RED).indexOf(game.board().route(PlayerColor.GREEN).get(place));
        put(PlayerColor.RED, 0, red - 2);
        start(PlayerColor.GREEN, 1);
        game.roll();
        BoardSight sight = new BoardSight(game, game.legalMoves().get(0));
        assertTrue(sight.riskAfter(game.playerOf(PlayerColor.GREEN).pieces().get(0)) > 0, "there is a danger");
        assertTrue(computer().isEmpty());
    }

    @Test
    void theComputerLooksAtItsBestMoveBeforeATrick() {
        put(PlayerColor.YELLOW, 0, 5);
        put(PlayerColor.YELLOW, 1, at(PlayerColor.YELLOW, 41) - 1);
        put(PlayerColor.GREEN, 0, at(PlayerColor.GREEN, 41));
        start(PlayerColor.YELLOW, 1);
        game.roll();
        assertEquals(2, game.legalMoves().size());
        assertTrue(computer().isEmpty(), "the second piece captures");
    }

    /** A bad roll is less than 80% of the usual one, and the usual one depends on the dice of the level. */
    @ParameterizedTest
    @EnumSource(Difficulty.class)
    void whatIsABadRollDependsOnTheDice(Difficulty difficulty) {
        int faces = difficulty.diceStrategy().multiplier().faces();
        double usual = 3.5 * (faces == 0 ? 1 : IntStream.rangeClosed(1, faces).map(f -> f - 1).average().orElseThrow());
        int tricks = 0;
        int kept = 0;
        for (long seed = 0; seed < 150; seed++) {
            game = game(difficulty, seed);
            put(PlayerColor.YELLOW, 0, 5);
            start(PlayerColor.YELLOW);
            game.roll();
            if (game.powerUses().isEmpty() || game.lastRoll().isSix()) {
                continue;
            }
            boolean bad = game.lastRoll().moveSteps() < 0.8 * usual;
            assertEquals(bad, computer().isPresent(), game.lastRoll() + " on " + difficulty);
            tricks += bad ? 1 : 0;
            kept += bad ? 0 : 1;
        }
        assertTrue(tricks > 5 && kept > 5, tricks + " bad and " + kept + " good rolls");
    }

    @Test
    void halfOfTheWayIsNotFarEnoughForTheShark() {
        int half = game.board().finishIndex() / 2;
        assertEquals(game.board().finishIndex(), 2 * half);
        Piece prey = put(PlayerColor.YELLOW, 0, half);
        put(PlayerColor.BLUE, 0,
                game.board().route(PlayerColor.BLUE).indexOf(game.board().route(PlayerColor.YELLOW).get(half)) - 3);
        start(PlayerColor.BLUE);
        assertEquals(1, game.powerUses().size());
        assertTrue(computer().isEmpty());
        prey.moveTo(half + 1);
        assertSame(prey, computer().orElseThrow().piece());
    }
}
