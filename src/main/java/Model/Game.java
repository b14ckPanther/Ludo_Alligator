package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * A running game. It keeps the players, whose turn it is and what the game
 * is waiting for, and tells the listeners (the screens) when something
 * changes. No Swing code here.
 *
 * <p>Every action first checks the phase, so clicking twice or pressing
 * Space while a move is being chosen can't break the game.
 */
public final class Game {
    private final Difficulty difficulty;
    private final Board board;
    private final DiceStrategy dice;
    /** The surprise extra roll always uses the UltraBoost die (P-SUR-1 f). */
    private final DiceStrategy bonusDice = new UltraBoostDiceStrategy();
    /** A third six in a row is cancelled and the turn passes (P-DIC-6). */
    static final int MAX_SIXES = 3;

    private final Random random;
    private final GameClock clock = new GameClock();
    private boolean paused;
    private final List<Player> players = new ArrayList<>();
    private final List<GameListener> listeners = new CopyOnWriteArrayList<>();
    private final List<Player> ranking = new ArrayList<>();

    private int current;
    private TurnPhase phase = TurnPhase.ROLL;
    private DiceRoll lastRoll;
    private List<Move> legalMoves = List.of();
    private boolean extraRoll;
    /** Sixes the current player rolled one after another this turn (P-DIC-6). */
    private int sixesInRow;
    /** Surprise extra rolls the current player still has (P-SUR-1 f). */
    private int bonusRolls;
    private boolean lastRollWasBonus;
    private List<Piece> pushTargets = List.of();
    private boolean started;
    private QuestionDeck questions;
    private Piece questionPiece;
    private Question question;

    /**
     * Creates the players from the setup. They are sorted clockwise by castle
     * (Red, Green, Yellow, Blue), so the first color in play starts (P-SET-5)
     * unless {@link #startWith} names another player.
     */
    public Game(GameConfig config, Board board, Random random) {
        this.difficulty = config.difficulty();
        this.board = board;
        this.random = random;
        this.dice = difficulty.diceStrategy();
        config.seats().stream()
                .sorted(Comparator.comparingInt(seat -> seat.color().quadrant()))
                .forEach(seat -> players.add(new Player(seat.name(), seat.color(), seat.computer())));
    }

    public void addListener(GameListener listener) {
        listeners.add(listener);
    }

    public void removeListener(GameListener listener) {
        listeners.remove(listener);
    }

    /**
     * Turns on the question squares (P-QUE-1). Without a deck a piece that
     * lands on a question square just stays there.
     */
    public void useQuestions(QuestionDeck deck) {
        this.questions = deck;
    }

    // ------------------------------------------------------------------ state

    public Difficulty difficulty() {
        return difficulty;
    }

    public Board board() {
        return board;
    }

    public GameClock clock() {
        return clock;
    }

    /** The players in turn order. */
    public List<Player> players() {
        return Collections.unmodifiableList(players);
    }

    public Player currentPlayer() {
        return players.get(current);
    }

    public TurnPhase phase() {
        return phase;
    }

    /** The last roll of the current turn, or null before the first roll. */
    public DiceRoll lastRoll() {
        return lastRoll;
    }

    /** Players in finishing order (1st first). Complete once the game is over. */
    public List<Player> ranking() {
        return Collections.unmodifiableList(ranking);
    }

    /** The question the current player has to answer (only in ANSWER_QUESTION), or null. */
    public Question currentQuestion() {
        return question;
    }

    /** The moves the current player can choose from (only in CHOOSE_MOVE). */
    public List<Move> legalMoves() {
        return legalMoves;
    }

    /** True if the last roll was the surprise UltraBoost roll. */
    public boolean lastRollWasBonus() {
        return lastRollWasBonus;
    }

    /** True if the current player's next roll is the surprise UltraBoost roll. */
    public boolean nextRollIsBonus() {
        return bonusRolls > 0;
    }

    /** Opponent pieces the player can push back (only in CHOOSE_PUSH_TARGET). */
    public List<Piece> pushTargets() {
        return pushTargets;
    }

    /** How many sixes the current player rolled in a row this turn. */
    public int sixesInRow() {
        return sixesInRow;
    }

    /** The square a piece stands on, or null while it is in the castle. */
    public Square squareOf(Piece piece) {
        return piece.inCastle() ? null : board.route(piece.color()).get(piece.position());
    }

    /** True if the piece reached the finish square. */
    public boolean isFinished(Piece piece) {
        return piece.position() == board.finishIndex();
    }

    /** True if the piece is in its home column (between the arrow and the finish). */
    public boolean inHomeColumn(Piece piece) {
        return piece.position() >= board.homeColumnStart() && !isFinished(piece);
    }

    /** How many of the player's pieces are at the finish. */
    public long finishedCount(Player player) {
        return player.pieces().stream().filter(this::isFinished).count();
    }

    // ------------------------------------------------------------------ actions

    /** Lets this player have the first turn. The others follow clockwise. Only before {@link #start()}. */
    public void startWith(Player player) {
        if (started) {
            throw new IllegalStateException("The game has already started");
        }
        int index = players.indexOf(player);
        if (index < 0) {
            throw new IllegalArgumentException("That player is not in this game");
        }
        current = index;
    }

    /** Starts the clock and announces the first player. Called once. */
    public void start() {
        if (started) {
            return;
        }
        started = true;
        clock.start();
        fire(l -> l.turnStarted(currentPlayer()));
        setPhase(TurnPhase.ROLL);
    }

    /**
     * Pauses the game (P-CTL-2): the clock stops, so paused time isn't
     * counted (P-CTL-1), and no roll, move or answer is accepted until
     * {@link #resume()}. Does nothing if the game is over or already paused.
     */
    public void pause() {
        if (!started || paused || phase == TurnPhase.GAME_OVER) {
            return;
        }
        paused = true;
        clock.pause();
        fire(l -> l.pauseChanged(true));
    }

    /** Goes on after {@link #pause()}: the clock runs again. */
    public void resume() {
        if (!paused) {
            return;
        }
        paused = false;
        clock.start();
        fire(l -> l.pauseChanged(false));
    }

    public boolean isPaused() {
        return paused;
    }

    /**
     * Rolls the dice for the current player (P-DIC-2). A six gives another
     * roll after the move (P-DIC-5), but a third six in a row is cancelled
     * and the turn passes (P-DIC-6). If no move is possible the reason is
     * logged and the turn passes on its own (P-DIC-7).
     *
     * @throws IllegalStateException if the game isn't waiting for a roll
     */
    public DiceRoll roll() {
        requirePhase(TurnPhase.ROLL);
        Player player = currentPlayer();
        boolean bonus = bonusRolls > 0;
        if (bonus) {
            bonusRolls--;
        }
        DiceRoll roll = (bonus ? bonusDice : dice).roll(random);
        lastRoll = roll;
        lastRollWasBonus = bonus;
        // a bonus roll keeps an extra roll already earned with a six
        extraRoll = roll.isSix() || (bonus && extraRoll);
        fire(l -> l.rolled(player, roll));

        // the surprise roll doesn't count toward three sixes (P-SUR-1 f)
        if (!bonus && roll.isSix() && ++sixesInRow == MAX_SIXES) {
            String reason = player.name() + " rolled a third six in a row, so the roll is cancelled";
            log(reason);
            fire(l -> l.noMove(player, reason));
            nextPlayer();
            return roll;
        }

        legalMoves = findLegalMoves(player, roll);
        if (legalMoves.isEmpty()) {
            String reason = noMoveReason(player, roll);
            log(reason);
            fire(l -> l.noMove(player, reason));
            endAction();
        } else {
            setPhase(TurnPhase.CHOOSE_MOVE);
        }
        return roll;
    }

    /**
     * Carries out one of the moves from {@link #legalMoves()} (Command pattern).
     * After the move the player rolls again if the roll was a six, otherwise
     * the turn passes.
     *
     * @throws IllegalStateException    if the game isn't waiting for a move
     * @throws IllegalArgumentException if the move is not one of the legal moves
     */
    public void play(Move move) {
        requirePhase(TurnPhase.CHOOSE_MOVE);
        if (!legalMoves.contains(move)) {
            throw new IllegalArgumentException("That move is not allowed right now");
        }
        legalMoves = List.of();
        Piece piece = move.piece();
        Player player = currentPlayer();
        piece.moveTo(move.to());
        fire(l -> l.pieceMoved(piece, move.from(), move.to()));

        if (move.isEnter()) {
            log(player.name() + " brings " + piece + " out of the castle");
        } else if (!isFinished(piece)) {
            captureAt(piece);
            if (askQuestion(player, piece) || openSurprise(player, piece)) {
                return;    // the turn goes on after the answer or the chosen piece
            }
        } else {
            log(piece + " reached the finish (" + finishedCount(player) + "/" + Player.PIECES + ")");
            checkPlayerDone(player);
        }
        endAction();
    }

    /**
     * P-QUE-1: a dice move that ends on a question square draws a question of
     * the square's level. Returns false if there is no question to ask.
     */
    private boolean askQuestion(Player player, Piece piece) {
        Square square = squareOf(piece);
        if (questions == null || square == null || square.type() != SquareType.QUESTION) {
            return false;
        }
        QuestionLevel level = square.questionLevel();
        Question drawn;
        try {
            drawn = questions.draw(level).orElse(null);
        } catch (RuntimeException e) {
            log("The question bank can't be read, so no question this time");
            return false;
        }
        if (drawn == null) {
            log("There are no " + level.displayName().toLowerCase() + " questions in the bank");
            return false;
        }
        questionPiece = piece;
        question = drawn;
        log(player.name() + " landed on a " + level.displayName().toLowerCase() + " question square");
        setPhase(TurnPhase.ANSWER_QUESTION);
        fire(l -> l.questionAsked(player, piece, drawn));
        return true;
    }

    /**
     * P-SUR-1: a dice move that ends on a surprise square draws one outcome
     * and applies it. Returns true if the game now waits for the player to
     * pick an opponent piece. Moves made by a surprise follow P-QUE-6 and
     * P-QUE-7: they may capture but never open another question or surprise.
     */
    private boolean openSurprise(Player player, Piece piece) {
        Square square = squareOf(piece);
        if (square == null || square.type() != SquareType.SURPRISE) {
            return false;
        }
        Surprise surprise = Surprise.draw(random);
        log(player.name() + " opened a surprise: " + surprise.title());
        fire(l -> l.surpriseOpened(player, piece, surprise));
        switch (surprise) {
            case TO_FINISH -> {
                int from = piece.position();
                piece.moveTo(board.finishIndex());
                fire(l -> l.pieceMoved(piece, from, board.finishIndex()));
                log(piece + " reached the finish (" + finishedCount(player) + "/" + Player.PIECES + ")");
                checkPlayerDone(player);
            }
            case PUSH_BACK -> {
                List<Piece> targets = new ArrayList<>();
                for (Player other : players) {
                    if (other != player) {
                        other.pieces().stream()
                                .filter(p -> p.position() > 0 && !isFinished(p))
                                .forEach(targets::add);
                    }
                }
                if (targets.isEmpty()) {
                    log("No opponent piece is on the board, so nothing happens");
                } else {
                    pushTargets = List.copyOf(targets);
                    setPhase(TurnPhase.CHOOSE_PUSH_TARGET);
                    return true;
                }
            }
            case TO_CASTLE -> {
                int from = piece.position();
                piece.moveTo(Piece.IN_CASTLE);
                fire(l -> l.pieceMoved(piece, from, Piece.IN_CASTLE));
            }
            case BACK_THREE -> shift(piece, -Surprise.BACK_STEPS);
            case LOSE_TURN -> player.loseNextTurn();
            case ULTRA_ROLL -> bonusRolls++;
        }
        return false;
    }

    /**
     * P-SUR-1 b: the player picked an opponent piece. The step die is rolled
     * and that piece goes back half the roll, rounded up.
     *
     * @throws IllegalStateException    if the game isn't waiting for a piece
     * @throws IllegalArgumentException if that piece can't be pushed back
     */
    public void pushBack(Piece target) {
        requirePhase(TurnPhase.CHOOSE_PUSH_TARGET);
        if (!pushTargets.contains(target)) {
            throw new IllegalArgumentException("Pick one of the opponent pieces on the board");
        }
        pushTargets = List.of();
        Player player = currentPlayer();
        int die = DiceStrategy.stepDie(random);
        int steps = (die + 1) / 2;
        fire(l -> l.pushBackRolled(player, target, die, steps));
        log(player.name() + " rolled " + die + ", so " + target + " goes back " + steps);
        shift(target, -steps);
        endAction();
    }

    /**
     * Moves a piece by a question or surprise (P-QUE-6, P-QUE-7): it stops
     * before an opponent block, doesn't go behind the start square and is
     * cancelled if it would pass the finish. It may capture.
     */
    private void shift(Piece piece, int delta) {
        int from = piece.position();
        int to = questionMoveTarget(piece, delta);
        if (to == from) {
            log(piece + " can't move there, so it stays");
            return;
        }
        piece.moveTo(to);
        fire(l -> l.pieceMoved(piece, from, to));
        if (isFinished(piece)) {
            Player owner = players.stream().filter(p -> p.color() == piece.color()).findFirst().orElseThrow();
            log(piece + " reached the finish (" + finishedCount(owner) + "/" + Player.PIECES + ")");
            checkPlayerDone(owner);
        } else {
            captureAt(piece);
        }
    }

    /**
     * The answer to the current question: 0-3 for A-D, or -1 if the time ran
     * out, which counts as wrong (P-QUE-3). A right answer moves the piece
     * forward by the level's steps, a wrong one back (P-QUE-5). Then the turn
     * goes on as after any move.
     *
     * @throws IllegalStateException if the game isn't waiting for an answer
     */
    public void answer(int chosen) {
        requirePhase(TurnPhase.ANSWER_QUESTION);
        Player player = currentPlayer();
        Question q = question;
        Piece piece = questionPiece;
        question = null;
        questionPiece = null;
        boolean correct = q.isCorrect(chosen);
        fire(l -> l.questionAnswered(player, q, chosen, correct));

        int steps = q.level().steps();
        int from = piece.position();
        int to = questionMoveTarget(piece, correct ? steps : -steps);
        String result = chosen < 0 ? "ran out of time" : correct ? "answered right" : "answered wrong";
        if (to == from) {
            log(player.name() + " " + result + ", but " + piece + " can't move " + steps
                    + (correct ? " forward" : " back"));
        } else {
            piece.moveTo(to);
            fire(l -> l.pieceMoved(piece, from, to));
            log(player.name() + " " + result + ": " + piece + (correct ? " moves forward " : " moves back ")
                    + Math.abs(to - from));
            // P-QUE-7: this move may capture, but it doesn't ask another question
            if (isFinished(piece)) {
                log(piece + " reached the finish (" + finishedCount(player) + "/" + Player.PIECES + ")");
                checkPlayerDone(player);
            } else {
                captureAt(piece);
            }
        }
        endAction();
    }

    /**
     * Where a question move ends (P-QUE-6). It goes square by square and stops
     * before an opponent block, never goes back past the start square, and
     * doesn't happen at all if it would pass the finish.
     *
     * @param delta squares to move, positive forward, negative back
     * @return the new route index, or the old one if the piece can't move
     */
    int questionMoveTarget(Piece piece, int delta) {
        int from = piece.position();
        int target = from + delta;
        if (target > board.finishIndex()) {
            return from;
        }
        target = Math.max(0, target);
        int dir = Integer.signum(target - from);
        int at = from;
        while (at != target) {
            Square next = board.route(piece.color()).get(at + dir);
            if (hasOpponentBlock(next, piece.color())) {
                break;
            }
            at += dir;
        }
        return at;
    }

    /** True if two or more pieces of one other color stand on this square (a block, P-MOV-6). */
    private boolean hasOpponentBlock(Square square, PlayerColor mine) {
        if (square.type() == SquareType.FINISH) {
            return false;
        }
        for (Player p : players) {
            if (p.color() != mine && piecesOn(square).stream().filter(x -> x.color() == p.color()).count() >= 2) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ rules

    /** All pieces standing on this square right now (not in a castle, not finished). */
    public List<Piece> piecesOn(Square square) {
        List<Piece> result = new ArrayList<>();
        for (Player p : players) {
            for (Piece piece : p.pieces()) {
                if (!isFinished(piece) && squareOf(piece) == square) {
                    result.add(piece);
                }
            }
        }
        return result;
    }

    /**
     * P-MOV-5: a piece that ends its move on an unprotected square with one
     * opponent piece sends that piece back to its castle.
     *
     * <p>Start, safe and home squares are protected, so nothing is captured
     * there. Two pieces of the same opponent on one square are a Double Block
     * (P-MOV-6), so they are not captured either.
     */
    void captureAt(Piece mover) {
        Square square = squareOf(mover);
        if (square == null || square.isProtected()) {
            return;
        }
        List<Piece> here = piecesOn(square);
        for (Player owner : players) {
            if (owner.color() == mover.color()) {
                continue;
            }
            List<Piece> theirs = here.stream().filter(p -> p.color() == owner.color()).toList();
            if (theirs.size() == 1) {
                Piece victim = theirs.get(0);
                int from = victim.position();
                victim.moveTo(Piece.IN_CASTLE);
                fire(l -> l.captured(mover, victim));
                fire(l -> l.pieceMoved(victim, from, Piece.IN_CASTLE));
                log(currentPlayer().name() + " captured " + victim + ", it goes back to the castle");
            }
        }
    }

    /**
     * All moves the player can make with this roll.
     * <ul>
     *   <li>P-MOV-1: a piece leaves the castle only on a six, onto its start square.
     *       The player may also use the six for a piece that is already out.</li>
     *   <li>P-MOV-2: a piece on the track moves exactly the movement value.</li>
     *   <li>P-MOV-3: a piece in its home column moves by the step die only.</li>
     *   <li>P-MOV-4: a move that would go past the finish is not allowed.</li>
     *   <li>P-MOV-6: a piece may not land on or pass an opponent's Double Block.</li>
     *   <li>P-MOV-7: if that leaves no move at all, a blocked piece stops on the
     *       square before the block.</li>
     *   <li>P-MOV-8: no piece comes out while an opponent's block is on the start square.</li>
     * </ul>
     */
    List<Move> findLegalMoves(Player player, DiceRoll roll) {
        List<Move> moves = new ArrayList<>();
        boolean startBlocked = hasOpponentBlock(board.route(player.color()).get(0), player.color());
        for (Piece piece : player.pieces()) {
            if (piece.inCastle()) {
                if (roll.isSix() && !startBlocked) {
                    moves.add(new Move(piece, Piece.IN_CASTLE, 0));
                }
            } else if (!isFinished(piece)) {
                int steps = stepsFor(piece, roll);
                int target = piece.position() + steps;
                if (steps > 0 && target <= board.finishIndex() && lastFreeIndex(piece, steps) == target) {
                    moves.add(new Move(piece, piece.position(), target));
                }
            }
        }
        if (moves.isEmpty()) {
            for (Piece piece : player.pieces()) {
                if (piece.inCastle() || isFinished(piece)) {
                    continue;
                }
                int steps = stepsFor(piece, roll);
                if (steps > 0 && piece.position() + steps <= board.finishIndex()) {
                    int stop = lastFreeIndex(piece, steps);
                    if (stop > piece.position()) {
                        moves.add(new Move(piece, piece.position(), stop));
                    }
                }
            }
        }
        return moves;
    }

    private int stepsFor(Piece piece, DiceRoll roll) {
        return inHomeColumn(piece) ? roll.step() : roll.moveSteps();
    }

    /** The furthest route index up to {@code steps} ahead that is before any opponent block. */
    int lastFreeIndex(Piece piece, int steps) {
        List<Square> route = board.route(piece.color());
        int reached = piece.position();
        for (int i = piece.position() + 1; i <= piece.position() + steps; i++) {
            if (hasOpponentBlock(route.get(i), piece.color())) {
                break;
            }
            reached = i;
        }
        return reached;
    }

    /** True if an opponent has a Double Block on this square, so this color can't land on or pass it. */
    public boolean isBlockedFor(Square square, PlayerColor color) {
        return hasOpponentBlock(square, color);
    }

    private String noMoveReason(Player player, DiceRoll roll) {
        boolean noneOnBoard = player.pieces().stream().allMatch(p -> p.inCastle() || isFinished(p));
        if (noneOnBoard && !roll.isSix()) {
            return player.name() + " needs a six to leave the castle";
        }
        if (roll.hasMultiplier() && roll.moveSteps() == 0 && !roll.isSix()
                && player.pieces().stream().noneMatch(this::inHomeColumn)) {
            return player.name() + " rolled a 1 on the " + roll.kind().label() + " die, so nothing moves (x0)";
        }
        boolean startBlocked = hasOpponentBlock(board.route(player.color()).get(0), player.color());
        if (noneOnBoard && startBlocked) {
            return player.name() + " can't come out, a Double Block stands on the start square";
        }
        if (player.pieces().stream().anyMatch(p -> !p.inCastle() && !isFinished(p)
                && stepsFor(p, roll) > 0 && lastFreeIndex(p, 1) == p.position())) {
            return player.name() + " can't move, a Double Block is right in front";
        }
        // the pieces that are out would all go past the finish
        return player.name() + " can't move with " + roll + ", it would go past the finish";
    }

    /**
     * P-END-1: a player with all four pieces home takes the next place.
     * P-END-2: when only one player still has pieces on the board the game
     * ends, and that player is last.
     */
    private void checkPlayerDone(Player player) {
        if (player.hasFinished() || finishedCount(player) < Player.PIECES) {
            return;
        }
        ranking.add(player);
        player.setRank(ranking.size());
        fire(l -> l.playerFinished(player, player.rank()));
        log(player.name() + " brought all four pieces home and is #" + player.rank());

        List<Player> stillPlaying = players.stream().filter(p -> !p.hasFinished()).toList();
        if (stillPlaying.size() == 1) {
            Player last = stillPlaying.get(0);
            ranking.add(last);
            last.setRank(ranking.size());
            clock.pause();
            setPhase(TurnPhase.GAME_OVER);
            fire(l -> l.gameOver(List.copyOf(ranking)));
        }
    }

    /** Called after a roll or a move is finished: roll again after a six, else next player. */
    void endAction() {
        if (phase == TurnPhase.GAME_OVER) {
            return;
        }
        if (currentPlayer().hasFinished()) {
            // a finished player is skipped, even after a six (P-END-1)
            nextPlayer();
        } else if (bonusRolls > 0) {
            log(currentPlayer().name() + " gets an UltraBoost roll");
            setPhase(TurnPhase.ROLL);
        } else if (extraRoll) {
            extraRoll = false;
            log(currentPlayer().name() + " rolled a six and rolls again");
            setPhase(TurnPhase.ROLL);
        } else {
            nextPlayer();
        }
    }

    /** Gives the turn to the next player clockwise who is still playing. */
    void nextPlayer() {
        extraRoll = false;
        sixesInRow = 0;
        bonusRolls = 0;
        legalMoves = List.of();
        lastRoll = null;
        // a player who lost a turn to a surprise is skipped once (P-SUR-1 e)
        for (int i = 0; i < players.size() * 2; i++) {
            current = (current + 1) % players.size();
            Player next = currentPlayer();
            if (next.hasFinished()) {
                continue;
            }
            if (next.skipsTurn()) {
                next.turnSkipped();
                log(next.name() + " misses this turn (surprise)");
                fire(l -> l.turnSkipped(next));
                continue;
            }
            break;
        }
        fire(l -> l.turnStarted(currentPlayer()));
        setPhase(TurnPhase.ROLL);
    }

    void setPhase(TurnPhase next) {
        phase = next;
        fire(l -> l.phaseChanged(next));
    }

    private void requirePhase(TurnPhase expected) {
        if (paused) {
            throw new IllegalStateException("The game is paused");
        }
        if (phase != expected) {
            throw new IllegalStateException("The game is waiting for " + phase + ", not " + expected);
        }
    }

    void log(String message) {
        fire(l -> l.log(message));
    }

    void fire(Consumer<GameListener> event) {
        for (GameListener listener : listeners) {
            event.accept(listener);
        }
    }
}
