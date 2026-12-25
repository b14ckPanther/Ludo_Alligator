package Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Everything the game tells the screens, in order and word by word: the log lines, the phases and the
 * events. A rule that works but is not told would leave the player in front of a screen that is wrong.
 */
class GameLogTest {
    /** Surprise tickets (0-99), one inside the share of each outcome. */
    private static final int TO_FINISH = 0;
    private static final int PUSH_BACK = 10;
    private static final int TO_CASTLE = 20;
    private static final int BACK_THREE = 30;
    private static final int LOSE_TURN = 60;
    private static final int ULTRA_ROLL = 90;

    private final Deque<Integer> dice = new ArrayDeque<>();
    private final List<String> told = new ArrayList<>();
    private Game game;
    private Board board;
    private Player red;
    private Player green;
    private Piece piece;

    private void play(Difficulty level) {
        GameConfig config = GameConfig.builder().difficulty(level)
                .seat("Aya", PlayerColor.GREEN).seat("Nour", PlayerColor.RED).build();
        board = BoardFactory.create(level, new Random(1));
        game = new Game(config, board, new Random() {
            @Override
            public int nextInt(int bound) {
                return dice.isEmpty() ? 0 : dice.poll();
            }
        });
        game.addListener(new GameListener() {
            @Override public void turnStarted(Player p) { told.add("turn " + p.name()); }
            @Override public void rolled(Player p, DiceRoll r) { told.add("rolled " + r.moveSteps()); }
            @Override public void pieceMoved(Piece p, int from, int to) { told.add(p + ": " + from + " to " + to); }
            @Override public void captured(Piece a, Piece v) { told.add(a + " captured " + v); }
            @Override public void playerFinished(Player p, int rank) { told.add(p.name() + " is " + rank); }
            @Override public void gameOver(List<Player> ranking) { told.add("over"); }
            @Override public void surpriseOpened(Player p, Piece x, Surprise s) { told.add("surprise " + s); }
            @Override public void pushBackRolled(Player p, Piece t, int die, int steps) { told.add("push " + die + " " + steps); }
            @Override public void turnSkipped(Player p) { told.add("skipped " + p.name()); }
            @Override public void noMove(Player p, String reason) { told.add("no move: " + reason); }
            @Override public void phaseChanged(TurnPhase phase) { told.add(phase.name()); }
            @Override public void log(String message) { told.add("- " + message); }
        });
        red = game.players().get(0);
        green = game.players().get(1);
        piece = red.pieces().get(0);
        game.start();
    }

    private DiceRoll roll(int... faces) {
        told.clear();
        for (int face : faces) {
            dice.add(face - 1);
        }
        return game.roll();
    }

    private void move(Piece which) {
        told.clear();
        game.play(game.legalMoves().stream().filter(m -> m.piece() == which).findFirst().orElseThrow());
    }

    private void isTold(String... expected) {
        assertEquals(List.of(expected), told);
    }

    /** The first square of this kind on Red's way, far enough from the start. */
    private int find(SquareType type) {
        List<Square> route = board.route(PlayerColor.RED);
        for (int i = 6; i < board.homeColumnStart(); i++) {
            if (route.get(i).type() == type) {
                return i;
            }
        }
        throw new AssertionError("no " + type + " on the way");
    }

    private int forGreen(int redPlace) {
        int place = board.route(PlayerColor.GREEN).indexOf(board.route(PlayerColor.RED).get(redPlace));
        assertTrue(place > 0, "Green passes there too");
        return place;
    }

    /** Red 1 moves 3 squares onto this kind of square; then the numbers are drawn. */
    private int land(SquareType type, int... then) {
        int at = find(type);
        piece.moveTo(at - 3);
        roll(3, 2); // 3 x (2 - 1)
        for (int next : then) {
            dice.add(next);
        }
        move(piece);
        return at;
    }

    // ---------------------------------------------------------------- turns

    @Test
    void thePlayersSitClockwiseAndTheClockRunsFromTheStart() throws Exception {
        play(Difficulty.EASY);
        assertEquals(Difficulty.EASY, game.difficulty());
        assertEquals(List.of("Nour", "Aya"), game.players().stream().map(Player::name).toList(), "not in the order of the setup");
        isTold("turn Nour", "ROLL");
        Thread.sleep(20);
        assertTrue(game.clock().elapsedMillis() > 0, "the clock runs");
        assertNull(game.lastRoll());
    }

    @Test
    void theFirstPlayerCanAlsoBeTheOneWhoStarts() {
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY)
                .seat("Nour", PlayerColor.RED).seat("Aya", PlayerColor.GREEN).build();
        Game fresh = new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
        fresh.startWith(fresh.players().get(1));
        fresh.startWith(fresh.players().get(0));
        assertEquals("Nour", fresh.currentPlayer().name());
    }

    @Test
    void aSixBringsAPieceOutAndGivesAnotherRoll() {
        play(Difficulty.EASY);
        DiceRoll six = roll(6);
        isTold("rolled 6", "CHOOSE_MOVE");
        assertSame(six, game.lastRoll());
        assertFalse(game.lastRollWasBonus());
        move(piece);
        isTold("Red 1: -1 to 0", "- Nour brings Red 1 out of the castle", "- Nour rolled a six and rolls again", "ROLL");
    }

    @Test
    void aRollWithoutAMoveSaysWhy() {
        play(Difficulty.EASY);
        String why = "Nour needs a six to leave the castle";
        roll(4);
        isTold("rolled 4", "- " + why, "no move: " + why, "turn Aya", "ROLL");
    }

    @Test
    void aThirdSixIsCancelledAndSaysWhy() {
        play(Difficulty.EASY);
        roll(6);
        move(piece);
        roll(6);
        move(red.pieces().get(1));
        String why = "Nour rolled a third six in a row, so the roll is cancelled";
        assertTrue(roll(6).isSix(), "the cancelled roll is still shown");
        isTold("rolled 6", "- " + why, "no move: " + why, "turn Aya", "ROLL");
    }

    @Test
    void aBlockedPieceThatCannotUseTheRollIsNotBlamedOnTheBlock() {
        play(Difficulty.MEDIUM);
        int at = 20;
        green.pieces().get(0).moveTo(forGreen(at + 1));
        green.pieces().get(1).moveTo(forGreen(at + 1));
        piece.moveTo(at);
        red.pieces().get(1).moveTo(board.finishIndex() - 2); // at home, where only the step die counts
        roll(5, 1); // 5 x (1 - 1): the piece on the track has no steps
        assertTrue(told.get(1).endsWith("it would go past the finish"), told.toString());
    }

    @Test
    void aMoveToTheFinishStopsBeforeABlockOnTheWay() {
        play(Difficulty.MEDIUM);
        int from = allHomeButOne() - 12;
        int block = from + 2;
        assertTrue(block < board.homeColumnStart(), "the block is on the track");
        green.pieces().get(0).moveTo(forGreen(block));
        green.pieces().get(1).moveTo(forGreen(block));
        piece.moveTo(from);
        List<Move> moves = game.rules().findLegalMoves(red, new DiceRoll(6, 3, MultiplierDie.BOOST)); // 6 x (3 - 1) = 12
        assertEquals(List.of(new Move(piece, from, block - 1)), moves);
    }

    // ------------------------------------------------ captures and the finish

    @Test
    void aCaptureIsTold() {
        play(Difficulty.EASY);
        int at = find(SquareType.NORMAL);
        Piece victim = green.pieces().get(2);
        int there = forGreen(at);
        victim.moveTo(there);
        piece.moveTo(at - 2);
        roll(2);
        move(piece);
        isTold("Red 1: " + (at - 2) + " to " + at, "Red 1 captured Green 3", "Green 3: " + there + " to -1",
                "- Nour captured Green 3, it goes back to the castle", "turn Aya", "ROLL");
    }

    @Test
    void aPieceAtTheFinishIsCounted() {
        play(Difficulty.EASY);
        int finish = board.finishIndex();
        piece.moveTo(finish - 2);
        roll(2);
        move(piece);
        isTold("Red 1: " + (finish - 2) + " to " + finish, "- Red 1 reached the finish (1/4)", "turn Aya", "ROLL");
    }

    @Test
    void theEndIsToldAndTheClockStops() throws Exception {
        play(Difficulty.EASY);
        int finish = allHomeButOne();
        piece.moveTo(finish - 2);
        roll(2);
        move(piece);
        isTold("Red 1: " + (finish - 2) + " to " + finish, "- Red 1 reached the finish (4/4)", "Nour is 1",
                "- Nour brought all four pieces home and is #1", "GAME_OVER", "over");
        long end = game.clock().elapsedMillis();
        Thread.sleep(20);
        assertEquals(end, game.clock().elapsedMillis(), "the clock stands still");
    }

    private int allHomeButOne() {
        for (int i = 1; i < Player.PIECES; i++) {
            red.pieces().get(i).moveTo(board.finishIndex());
        }
        return board.finishIndex();
    }

    // ------------------------------------------------------------- questions

    private Question asked() {
        game.useQuestions(new QuestionDeck(DefaultQuestions::all, new Random(3)));
        land(SquareType.QUESTION);
        assertEquals(TurnPhase.ANSWER_QUESTION, game.phase());
        return game.currentQuestion();
    }

    @Test
    void aQuestionSquareIsTold() {
        play(Difficulty.MEDIUM);
        Question q = asked();
        assertEquals(List.of("- Nour landed on a " + q.level().displayName().toLowerCase() + " question square",
                "ANSWER_QUESTION"), told.subList(1, 3));
    }

    @Test
    void theAnswerAndItsMoveAreTold() {
        for (int kind = 0; kind < 3; kind++) {
            play(Difficulty.MEDIUM);
            Question q = asked();
            int at = piece.position();
            int steps = q.level().steps();
            told.clear();
            game.answer(kind == 0 ? q.correctIndex() : kind == 1 ? (q.correctIndex() + 1) % Question.ANSWERS : -1);
            int to = kind == 0 ? at + steps : at - steps;
            String result = new String[]{"answered right: Red 1 moves forward ", "answered wrong: Red 1 moves back ",
                    "ran out of time: Red 1 moves back "}[kind];
            isTold("Red 1: " + at + " to " + to, "- Nour " + result + steps, "turn Aya", "ROLL");
        }
    }

    @Test
    void theFirstAnswerIsAnAnswerAndNotATimeout() {
        play(Difficulty.MEDIUM);
        game.useQuestions(new QuestionDeck(() -> Arrays.stream(QuestionLevel.values())
                .map(level -> new Question(level.ordinal() + 1, level, "Topic", "Text?", List.of("a", "b", "c", "d"), 0))
                .toList(), new Random(3)));
        land(SquareType.QUESTION);
        told.clear();
        game.answer(0);
        assertTrue(told.get(1).startsWith("- Nour answered right"), told.toString());
    }

    @Test
    void anAnswerWithNoRoomSaysThatThePieceStays() {
        play(Difficulty.MEDIUM);
        Question q = asked();
        int steps = q.level().steps();
        piece.moveTo(board.finishIndex() - steps + 1); // one square too near for a right answer
        int at = piece.position();
        told.clear();
        game.answer(q.correctIndex());
        assertEquals(at, piece.position());
        isTold("- Nour answered right, but Red 1 can't move " + steps + " forward", "turn Aya", "ROLL");
    }

    @Test
    void aWrongAnswerOnTheStartSquareSaysThatThePieceStays() {
        play(Difficulty.MEDIUM);
        Question q = asked();
        piece.moveTo(0);
        told.clear();
        game.answer((q.correctIndex() + 1) % Question.ANSWERS);
        isTold("- Nour answered wrong, but Red 1 can't move " + q.level().steps() + " back", "turn Aya", "ROLL");
    }

    @Test
    void aRightAnswerCanBringTheLastPieceHome() {
        play(Difficulty.MEDIUM);
        Question q = asked();
        int finish = allHomeButOne();
        int steps = q.level().steps();
        piece.moveTo(finish - steps);
        told.clear();
        game.answer(q.correctIndex());
        isTold("Red 1: " + (finish - steps) + " to " + finish, "- Nour answered right: Red 1 moves forward " + steps,
                "- Red 1 reached the finish (4/4)", "Nour is 1", "- Nour brought all four pieces home and is #1",
                "GAME_OVER", "over");
    }

    @Test
    void withoutAQuestionTheGameSaysSoAndGoesOn() {
        play(Difficulty.MEDIUM);
        game.useQuestions(new QuestionDeck(List::of, new Random(3)));
        int at = land(SquareType.QUESTION);
        String level = board.route(PlayerColor.RED).get(at).questionLevel().displayName().toLowerCase();
        isTold("Red 1: " + (at - 3) + " to " + at, "- There are no " + level + " questions in the bank", "turn Aya", "ROLL");
    }

    @Test
    void aBankThatCannotBeReadDoesNotStopTheGame() {
        play(Difficulty.MEDIUM);
        game.useQuestions(new QuestionDeck(() -> {
            throw new IllegalStateException("damaged");
        }, new Random(3)));
        int at = land(SquareType.QUESTION);
        isTold("Red 1: " + (at - 3) + " to " + at, "- The question bank can't be read, so no question this time", "turn Aya", "ROLL");
    }

    // ------------------------------------------------------------- surprises

    @Test
    void straightToTheFinishIsToldAndCanEndTheGame() {
        play(Difficulty.MEDIUM);
        int finish = allHomeButOne();
        int at = land(SquareType.SURPRISE, TO_FINISH);
        isTold("Red 1: " + (at - 3) + " to " + at, "- Nour opened a surprise: Straight to the finish", "surprise TO_FINISH",
                "Red 1: " + at + " to " + finish, "- Red 1 reached the finish (4/4)", "Nour is 1",
                "- Nour brought all four pieces home and is #1", "GAME_OVER", "over");
    }

    @Test
    void backToTheCastleIsTold() {
        play(Difficulty.MEDIUM);
        int at = land(SquareType.SURPRISE, TO_CASTLE);
        isTold("Red 1: " + (at - 3) + " to " + at, "- Nour opened a surprise: Back to the castle", "surprise TO_CASTLE",
                "Red 1: " + at + " to -1", "turn Aya", "ROLL");
    }

    @Test
    void threeSquaresBackIsToldAndCanCapture() {
        play(Difficulty.MEDIUM);
        int at = find(SquareType.SURPRISE);
        int there = forGreen(at - 3);
        assertFalse(board.route(PlayerColor.RED).get(at - 3).isProtected());
        piece.moveTo(at - 3);
        roll(3, 2);
        green.pieces().get(0).moveTo(there);
        dice.add(BACK_THREE);
        move(piece);
        assertEquals(List.of("surprise BACK_THREE", "Red 1: " + at + " to " + (at - 3), "Red 1 captured Green 1",
                "Green 1: " + there + " to -1", "- Nour captured Green 1, it goes back to the castle", "turn Aya", "ROLL"),
                told.subList(2, told.size()));
    }

    @Test
    void aBlockRightBehindHoldsThePiece() {
        play(Difficulty.MEDIUM);
        int at = find(SquareType.SURPRISE);
        piece.moveTo(at - 3);
        roll(3, 2);
        green.pieces().get(0).moveTo(forGreen(at - 1)); // it came there after the roll
        green.pieces().get(1).moveTo(forGreen(at - 1));
        dice.add(BACK_THREE);
        move(piece);
        assertEquals(at, piece.position());
        assertEquals(List.of("surprise BACK_THREE", "- Red 1 can't move there, so it stays", "turn Aya", "ROLL"),
                told.subList(2, told.size()));
    }

    @Test
    void aLostTurnIsToldWhenItIsSkipped() {
        play(Difficulty.MEDIUM);
        land(SquareType.SURPRISE, LOSE_TURN);
        roll(1, 1);
        assertEquals(List.of("- Nour misses this turn (surprise)", "skipped Nour", "turn Aya", "ROLL"),
                told.subList(told.size() - 4, told.size()));
    }

    @Test
    void theUltraBoostRollIsTold() {
        play(Difficulty.MEDIUM);
        land(SquareType.SURPRISE, ULTRA_ROLL);
        assertEquals(List.of("surprise ULTRA_ROLL", "- Nour gets an UltraBoost roll", "ROLL"), told.subList(2, told.size()));
    }

    @Test
    void aPushBackIsTold() {
        play(Difficulty.MEDIUM);
        Piece target = green.pieces().get(1);
        green.pieces().get(0).moveTo(0); // on its start square: it can't go back
        target.moveTo(10);
        land(SquareType.SURPRISE, PUSH_BACK);
        assertEquals(List.of("surprise PUSH_BACK", "CHOOSE_PUSH_TARGET"), told.subList(2, told.size()));
        assertEquals(List.of(target), game.pushTargets());
        assertThrows(IllegalArgumentException.class, () -> game.pushBack(piece));
        told.clear();
        dice.add(4);
        game.pushBack(target);
        isTold("push 5 3", "- Nour rolled 5, so Green 2 goes back 3", "Green 2: 10 to 7", "turn Aya", "ROLL");
    }

    @Test
    void aPushBackWithNobodyThereSaysSo() {
        play(Difficulty.MEDIUM);
        land(SquareType.SURPRISE, PUSH_BACK);
        assertEquals(List.of("surprise PUSH_BACK", "- No opponent piece is on the board, so nothing happens", "turn Aya", "ROLL"),
                told.subList(2, told.size()));
    }

    // ----------------------------------------------------------- wrong moment

    @Test
    void anActionAtTheWrongMomentIsRefusedAndNothingIsTold() {
        play(Difficulty.MEDIUM);
        told.clear();
        Move move = new Move(piece, Piece.IN_CASTLE, 0);
        assertThrows(IllegalStateException.class, () -> game.play(move));
        assertThrows(IllegalStateException.class, () -> game.answer(0));
        assertThrows(IllegalStateException.class, () -> game.pushBack(green.pieces().get(0)));
        isTold();
    }
}
