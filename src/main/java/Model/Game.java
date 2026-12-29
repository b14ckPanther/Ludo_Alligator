package Model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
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
    private final MoveRules rules;
    private final Powers powers;
    private final Teams teams;
    private final List<GameListener> listeners = new CopyOnWriteArrayList<>();
    private final TurnState turn = new TurnState();
    private final Places places = new Places(this);
    private final Landing landing = new Landing(this, places);
    private final GameSaver saver = new GameSaver(this, turn, places, landing);

    private boolean started;
    /** The last lines of the log: a saved game shows them again. */
    private final Deque<String> recentLog = new ArrayDeque<>();
    static final int RECENT_LINES = 5;
    private QuestionDeck questions;
    /** Only in a game with something extra; null in a normal game. */
    private LastDuel duel;

    /**
     * Creates the players from the setup. They are sorted clockwise by castle
     * (Red, Green, Yellow, Blue), so the first color in play starts (P-SET-5)
     * unless {@link #startWith} names another player.
     */
    public Game(GameConfig config, Board board, Random random) {
        this.difficulty = config.difficulty();
        this.board = board;
        this.teams = new Teams(config.teams());
        this.rules = new MoveRules(board, players, teams);
        this.random = random;
        this.dice = difficulty.diceStrategy();
        config.seats().stream()
                .sorted(Comparator.comparingInt(seat -> seat.color().quadrant()))
                .forEach(seat -> players.add(new Player(seat.name(), seat.color(), seat.computer(), seat.style(),
                        config.blitz() ? Player.BLITZ_PIECES : Player.PIECES)));
        this.powers = new Powers(config.powers() ? players.stream().map(Player::color).toList() : List.of());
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

    /** Turns on the last duel, with questions from this deck. Without this call the game never has one. */
    public void allowDuel(QuestionDeck deck) {
        this.duel = new LastDuel(deck);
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

    /** How many pieces every player has: four, or two in Blitz. */
    public int piecesEach() {
        return players.get(0).pieces().size();
    }

    /** The short game: two pieces each and little time for a turn. */
    public boolean isBlitz() {
        return piecesEach() == Player.BLITZ_PIECES;
    }

    /** The players in turn order. */
    public List<Player> players() {
        return Collections.unmodifiableList(players);
    }

    Player playerOf(PlayerColor color) {
        return players.stream().filter(p -> p.color() == color).findFirst().orElseThrow();
    }

    public Player currentPlayer() {
        return players.get(turn.current);
    }

    public TurnPhase phase() {
        return turn.phase;
    }

    /** The last roll of the current turn, or null before the first roll. */
    public DiceRoll lastRoll() {
        return turn.lastRoll;
    }

    /** Players in finishing order (1st first). Complete once the game is over. */
    public List<Player> ranking() {
        return places.ranking();
    }

    /** The question the current player has to answer (only in ANSWER_QUESTION), or null. */
    public Question currentQuestion() {
        return turn.question;
    }

    /** The moves the current player can choose from (only in CHOOSE_MOVE). */
    public List<Move> legalMoves() {
        return turn.legalMoves;
    }

    /** True if the last roll was the surprise UltraBoost roll. */
    public boolean lastRollWasBonus() {
        return turn.lastRollWasBonus;
    }

    /** True if the current player's next roll is the surprise UltraBoost roll. */
    public boolean nextRollIsBonus() {
        return turn.bonusRolls > 0;
    }

    /** Opponent pieces the player can push back (only in CHOOSE_PUSH_TARGET). */
    public List<Piece> pushTargets() {
        return turn.pushTargets;
    }

    /** How many sixes the current player rolled in a row this turn. */
    public int sixesInRow() {
        return turn.sixesInRow;
    }

    /** The powers of the guardians. In a normal game nobody has one. */
    public Powers powers() {
        return powers;
    }

    /** Who plays with whom. In a normal game everybody plays alone. */
    public Teams teams() {
        return teams;
    }

    /** The player who plays together with this one, or null in a normal game. */
    public Player partnerOf(Player player) {
        return teams.partnerOf(player, players);
    }

    /** True if this player has all pieces home and now rolls for the partner. Never in a normal game. */
    public boolean isHelping(Player player) {
        return teams.areOn() && finishedCount(player) == piecesEach();
    }

    /** Whose pieces this player moves: the own ones, or those of the partner while helping. */
    public Player movedBy(Player player) {
        return isHelping(player) ? partnerOf(player) : player;
    }

    /** The last duel, or null in a normal game. */
    public LastDuel duel() {
        return duel;
    }

    /** True while the last duel is on: two players answer, and it is nobody's turn. */
    public boolean inDuel() {
        return duel != null && duel.isOn();
    }

    /** What the current player can do with the power now. Empty in a normal game. */
    public List<PowerUse> powerUses() {
        return powers.uses(this);
    }

    /** The square a piece stands on, or null while it is in the castle. */
    public Square squareOf(Piece piece) {
        return rules.squareOf(piece);
    }

    /** True if the piece reached the finish square. */
    public boolean isFinished(Piece piece) {
        return rules.isFinished(piece);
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
        turn.current = index;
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
        if (!started || paused || turn.phase == TurnPhase.GAME_OVER) {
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

    public boolean isStarted() {
        return started;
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
        boolean bonus = turn.bonusRolls > 0;
        if (bonus) {
            turn.bonusRolls--;
        }
        DiceRoll roll = (bonus ? bonusDice : dice).roll(random);
        turn.lastRoll = roll;
        turn.lastRollWasBonus = bonus;
        // a bonus roll keeps an extra roll already earned with a six
        turn.extraRoll = roll.isSix() || (bonus && turn.extraRoll);
        fire(l -> l.rolled(player, roll));
        powers.rolled(this, player, roll);

        // the surprise roll doesn't count toward three sixes (P-SUR-1 f)
        if (!bonus && roll.isSix() && ++turn.sixesInRow == MAX_SIXES) {
            String reason = player.name() + " rolled a third six in a row, so the roll is cancelled";
            log(reason);
            fire(l -> l.noMove(player, reason));
            nextPlayer();
            return roll;
        }

        turn.legalMoves = rules.findLegalMoves(movedBy(player), roll);
        if (turn.legalMoves.isEmpty()) {
            String reason = rules.noMoveReason(player.name(), movedBy(player), roll);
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
        if (!turn.legalMoves.contains(move)) {
            throw new IllegalArgumentException("That move is not allowed right now");
        }
        turn.legalMoves = List.of();
        Piece piece = move.piece();
        Player player = currentPlayer();
        piece.moveTo(move.to());
        fire(l -> l.pieceMoved(piece, move.from(), move.to()));

        if (move.isEnter()) {
            log(player.name() + " brings " + piece + " out of the castle");
        } else if (!isFinished(piece)) {
            landing.capture(piece);
            if (askQuestion(player, piece) || openSurprise(player, piece)) {
                return;    // the turn goes on after the answer or the chosen piece
            }
        } else {
            landing.finish(piece);
        }
        endAction();
    }

    /**
     * The current player uses the power of the guardian. It doesn't take the turn.
     *
     * @throws IllegalArgumentException if it is not one of the {@link #powerUses()}
     */
    public void usePower(PowerUse use) {
        if (!powerUses().contains(use)) {
            throw new IllegalArgumentException("That power can't be used right now");
        }
        powers.use(this, use);
        if (use.power() == Power.TRICK) {
            // the roll before doesn't count any more, a six neither
            turn.sixesInRow -= turn.lastRoll.isSix() ? 1 : 0;
            turn.extraRoll = false;
            turn.legalMoves = List.of();
            turn.phase = TurnPhase.ROLL;
            roll();
        } else {
            setPhase(turn.phase);
        }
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
        turn.questionPiece = piece;
        turn.question = drawn;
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
                landing.finish(piece);
            }
            case PUSH_BACK -> {
                List<Piece> targets = landing.pushTargets(player);
                if (targets.isEmpty()) {
                    log("No opponent piece is on the board, so nothing happens");
                } else {
                    turn.pushTargets = targets;
                    setPhase(TurnPhase.CHOOSE_PUSH_TARGET);
                    return true;
                }
            }
            case TO_CASTLE -> {
                int from = piece.position();
                piece.moveTo(Piece.IN_CASTLE);
                fire(l -> l.pieceMoved(piece, from, Piece.IN_CASTLE));
            }
            case BACK_THREE -> landing.shift(piece, -Surprise.BACK_STEPS);
            case LOSE_TURN -> player.loseNextTurn();
            case ULTRA_ROLL -> turn.bonusRolls++;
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
        if (!turn.pushTargets.contains(target)) {
            throw new IllegalArgumentException("Pick one of the opponent pieces on the board");
        }
        turn.pushTargets = List.of();
        Player player = currentPlayer();
        int die = DiceStrategy.stepDie(random);
        int steps = (die + 1) / 2;
        fire(l -> l.pushBackRolled(player, target, die, steps));
        log(player.name() + " rolled " + die + ", so " + target + " goes back " + steps);
        landing.shift(target, -steps);
        endAction();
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
        if (inDuel()) {
            throw new IllegalStateException("Both players of the duel answer now, see answerDuel");
        }
        Player player = currentPlayer();
        Question q = turn.question;
        Piece piece = turn.questionPiece;
        turn.question = null;
        turn.questionPiece = null;
        boolean correct = q.isCorrect(chosen);
        fire(l -> l.questionAnswered(player, q, chosen, correct));

        int steps = q.level().steps();
        int from = piece.position();
        int to = rules.shiftTarget(piece, correct ? steps : -steps);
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
            landing.land(piece);
        }
        endAction();
    }

    /**
     * One of the two players of the duel answers: 0-3 for A-D. The first right answer wins one extra roll. After a
     * wrong one only the other player can still answer.
     *
     * @throws IllegalStateException    if no duel is on
     * @throws IllegalArgumentException if this player can't answer
     */
    public void answerDuel(Player player, int chosen) {
        requireDuel();
        if (!duel.canAnswer(player)) {
            throw new IllegalArgumentException(player.name() + " can't answer in this duel");
        }
        Question q = duel.question();
        boolean correct = q.isCorrect(chosen);
        fire(l -> l.duelAnswered(player, q, chosen, correct));
        if (correct) {
            endDuel(player);
        } else if (duel.goesOnWithout(player)) {
            setPhase(TurnPhase.ANSWER_QUESTION);
        } else {
            endDuel(null);
        }
    }

    private void requireDuel() {
        requirePhase(TurnPhase.ANSWER_QUESTION);
        if (!inDuel()) {
            throw new IllegalStateException("No duel is on");
        }
    }

    /** The time of the duel ran out, so nobody gets the roll. */
    public void duelTimeUp() {
        requireDuel();
        endDuel(null);
    }

    /** The winner rolls once, and after that the turn goes to the player who was next anyway. */
    private void endDuel(Player winner) {
        Question q = duel.question();
        duel.end(winner == null ? LastDuel.NOBODY : turn.current);
        fire(l -> l.duelEnded(winner, q));
        if (winner == null) {
            log("Nobody was right in the last duel");
            beginTurn();
        } else {
            log(winner.name() + " wins the last duel and gets an extra roll");
            turn.current = players.indexOf(winner);
            fire(l -> l.turnStarted(winner));
            setPhase(TurnPhase.ROLL);
        }
    }

    // ------------------------------------------------------------------ rules

    /** The movement rules of this game. */
    MoveRules rules() {
        return rules;
    }

    /** All pieces standing on this square right now (not in a castle, not finished). */
    public List<Piece> piecesOn(Square square) {
        return rules.piecesOn(square);
    }

    /** The piece captures what it can where it stands (P-MOV-5). */
    void captureAt(Piece mover) {
        landing.capture(mover);
    }

    /** Moves a piece by its power, a question or a surprise. */
    void shift(Piece piece, int delta) {
        landing.shift(piece, delta);
    }

    /** True if an opponent has a Double Block on this square, so this color can't land on or pass it. */
    public boolean isBlockedFor(Square square, PlayerColor color) {
        return rules.hasOpponentBlock(square, color);
    }

    /** Called after a roll or a move is finished: roll again after a six, else next player. */
    void endAction() {
        if (turn.phase == TurnPhase.GAME_OVER) {
            return;
        }
        if (currentPlayer().hasFinished()) {
            // a finished player is skipped, even after a six (P-END-1)
            nextPlayer();
        } else if (turn.bonusRolls > 0) {
            log(currentPlayer().name() + " gets an UltraBoost roll");
            setPhase(TurnPhase.ROLL);
        } else if (turn.extraRoll) {
            turn.extraRoll = false;
            log(currentPlayer().name() + " rolled a six and rolls again");
            setPhase(TurnPhase.ROLL);
        } else {
            nextPlayer();
        }
    }

    /** Gives the turn to the next player clockwise who is still playing. */
    void nextPlayer() {
        turn.clearRolls();
        int waiting = duel == null ? LastDuel.NOBODY : duel.takeGoesOn();
        if (waiting != LastDuel.NOBODY) {
            // the extra roll of the duel is over: the turn goes to the player it was taken from
            turn.current = waiting - 1;
        }
        // a player who lost a turn to a surprise is skipped once (P-SUR-1 e)
        for (int i = 0; i < players.size() * 2; i++) {
            turn.current = (turn.current + 1) % players.size();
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
        if (duel != null && duel.begins(this)) {
            log("Last duel: " + duel.players().get(0).name() + " against " + duel.players().get(1).name());
            fire(l -> l.duelStarted(duel.players().get(0), duel.players().get(1), duel.question()));
            setPhase(TurnPhase.ANSWER_QUESTION);
            return;
        }
        beginTurn();
    }

    private void beginTurn() {
        powers.turnStarts(this, currentPlayer());
        fire(l -> l.turnStarted(currentPlayer()));
        setPhase(TurnPhase.ROLL);
    }

    void setPhase(TurnPhase next) {
        turn.phase = next;
        fire(l -> l.phaseChanged(next));
    }

    private void requirePhase(TurnPhase expected) {
        if (paused) {
            throw new IllegalStateException("The game is paused");
        }
        if (turn.phase != expected) {
            throw new IllegalStateException("The game is waiting for " + turn.phase + ", not " + expected);
        }
    }

    // ------------------------------------------------------------------ saving

    /**
     * Everything needed to go on from this moment.
     *
     * @throws IllegalStateException if there is nothing to go on with: the game didn't start yet or is over
     */
    public SavedGame snapshot() {
        return saver.snapshot();
    }

    /**
     * Builds a saved game again. It waits until {@link #goOn()}, so a screen can be made for it first.
     *
     * @param deck draws the questions, or null for a game without them
     * @throws IllegalArgumentException if the saved values don't fit together
     */
    public static Game restore(SavedGame saved, QuestionDeck deck, Random random) {
        GameConfig.Builder config = GameConfig.builder().saved().difficulty(saved.difficulty()).powers(saved.powers() != null)
                .blitz(saved.isBlitz()).teams(saved.teams());
        saved.seats().forEach(s -> config.seat(s.name(), s.color(), s.computer(), s.style()));
        Game game = new Game(config.build(), BoardFactory.restore(saved.difficulty(), saved.specials()), random);
        game.saver.fill(saved, deck);
        return game;
    }

    QuestionDeck questions() {
        return questions;
    }

    /** The lines of a saved game. */
    void keepLog(List<String> lines) {
        recentLog.addAll(lines);
    }

    /** The last lines of the log, the newest at the end. */
    public List<String> recentLog() {
        return List.copyOf(recentLog);
    }

    /** Goes on with a game made by {@link #restore}: the clock runs and the screens hear what the game waits for. */
    public void goOn() {
        if (started) {
            return;
        }
        started = true;
        clock.start();
        Player player = currentPlayer();
        List.copyOf(recentLog).forEach(line -> fire(l -> l.log(line)));
        fire(l -> l.turnStarted(player));
        if (turn.phase == TurnPhase.CHOOSE_MOVE) {
            fire(l -> l.rolled(player, turn.lastRoll));
        } else if (inDuel()) {
            fire(l -> l.duelStarted(duel.players().get(0), duel.players().get(1), duel.question()));
        } else if (turn.phase == TurnPhase.ANSWER_QUESTION) {
            fire(l -> l.questionAsked(player, turn.questionPiece, turn.question));
        }
        fire(l -> l.phaseChanged(turn.phase));
    }

    void log(String message) {
        recentLog.addLast(message);
        if (recentLog.size() > RECENT_LINES) {
            recentLog.removeFirst();
        }
        fire(l -> l.log(message));
    }

    void fire(Consumer<GameListener> event) {
        for (GameListener listener : listeners) {
            event.accept(listener);
        }
    }
}
