package Model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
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
    /** The last lines of the log: a saved game shows them again. */
    private final Deque<String> recentLog = new ArrayDeque<>();
    static final int RECENT_LINES = 5;
    private QuestionDeck questions;
    private Piece questionPiece;
    /** Only in a game with something extra; null in a normal game. */
    private LastDuel duel;
    private Question question;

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
        powers.rolled(this, player, roll);

        // the surprise roll doesn't count toward three sixes (P-SUR-1 f)
        if (!bonus && roll.isSix() && ++sixesInRow == MAX_SIXES) {
            String reason = player.name() + " rolled a third six in a row, so the roll is cancelled";
            log(reason);
            fire(l -> l.noMove(player, reason));
            nextPlayer();
            return roll;
        }

        legalMoves = rules.findLegalMoves(movedBy(player), roll);
        if (legalMoves.isEmpty()) {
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
            reachedFinish(piece);
        }
        endAction();
    }

    /** A piece came home: that may be the last one of its player. */
    private void reachedFinish(Piece piece) {
        Player owner = playerOf(piece.color());
        log(piece + " reached the finish (" + finishedCount(owner) + "/" + piecesEach() + ")");
        checkPlayerDone(owner);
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
            sixesInRow -= lastRoll.isSix() ? 1 : 0;
            extraRoll = false;
            legalMoves = List.of();
            phase = TurnPhase.ROLL;
            roll();
        } else {
            setPhase(phase);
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
                reachedFinish(piece);
            }
            case PUSH_BACK -> {
                List<Piece> targets = pushTargetsOf(player);
                if (targets.isEmpty()) {
                    log("No opponent piece is on the board, so nothing happens");
                } else {
                    pushTargets = targets;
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
    void shift(Piece piece, int delta) {
        int from = piece.position();
        int to = rules.shiftTarget(piece, delta);
        if (to == from) {
            log(piece + " can't move there, so it stays");
            return;
        }
        piece.moveTo(to);
        fire(l -> l.pieceMoved(piece, from, to));
        if (isFinished(piece)) {
            reachedFinish(piece);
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
        if (inDuel()) {
            throw new IllegalStateException("Both players of the duel answer now, see answerDuel");
        }
        Player player = currentPlayer();
        Question q = question;
        Piece piece = questionPiece;
        question = null;
        questionPiece = null;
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
            if (isFinished(piece)) {
                reachedFinish(piece);
            } else {
                captureAt(piece);
            }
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
        duel.end(winner == null ? LastDuel.NOBODY : current);
        fire(l -> l.duelEnded(winner, q));
        if (winner == null) {
            log("Nobody was right in the last duel");
            beginTurn();
        } else {
            log(winner.name() + " wins the last duel and gets an extra roll");
            current = players.indexOf(winner);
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

    /**
     * P-MOV-5: a piece that ends its move on an unprotected square with one
     * opponent piece sends that piece back to its castle.
     *
     * <p>Start, safe and home squares are protected, so nothing is captured
     * there. Two pieces of the same opponent on one square are a Double Block
     * (P-MOV-6), so they are not captured either. With teams one piece of each
     * partner is a Double Block too, and a partner is never captured.
     */
    void captureAt(Piece mover) {
        Square square = squareOf(mover);
        if (square == null || square.isProtected()) {
            return;
        }
        List<Piece> here = piecesOn(square);
        for (Player owner : players) {
            if (teams.together(owner.color(), mover.color())) {
                continue;
            }
            List<Piece> theirs = here.stream().filter(p -> teams.together(p.color(), owner.color())).toList();
            if (theirs.size() == 1 && theirs.get(0).color() == owner.color()) {
                Piece victim = theirs.get(0);
                if (powers.protects(victim) || powers.rebirth(this, victim)) {
                    continue;
                }
                int from = victim.position();
                victim.moveTo(Piece.IN_CASTLE);
                fire(l -> l.captured(mover, victim));
                fire(l -> l.pieceMoved(victim, from, Piece.IN_CASTLE));
                log(currentPlayer().name() + " captured " + victim + ", it goes back to the castle");
            }
        }
    }

    /** True if an opponent has a Double Block on this square, so this color can't land on or pass it. */
    public boolean isBlockedFor(Square square, PlayerColor color) {
        return rules.hasOpponentBlock(square, color);
    }

    /**
     * P-END-1: a player with all pieces home takes the next place.
     * P-END-2: when only one player still has pieces on the board the game
     * ends, and that player is last.
     */
    private void checkPlayerDone(Player player) {
        if (player.hasFinished() || finishedCount(player) < piecesEach()) {
            return;
        }
        if (teams.areOn()) {
            checkTeamDone(player);
            return;
        }
        ranking.add(player);
        player.setRank(ranking.size());
        fire(l -> l.playerFinished(player, player.rank()));
        log(player.name() + " brought " + (isBlitz() ? "both" : "all four") + " pieces home and is #" + player.rank());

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

    /**
     * With teams a player with all pieces home goes on rolling for the partner. Once the partner is home too, the team
     * has won and the game is over: the winners get the places 1 and 2, the other team gets 3 and 4.
     */
    private void checkTeamDone(Player player) {
        Player partner = partnerOf(player);
        String all = isBlitz() ? "both" : "all four";
        if (!isHelping(partner)) {
            log(player.name() + " brought " + all + " pieces home and now plays for " + partner.name());
            fire(l -> l.helpStarted(player, partner));
            return;
        }
        ranking.add(partner);    // home before this player
        ranking.add(player);
        players.stream().filter(p -> p != player && p != partner)
                .sorted(Comparator.<Player>comparingLong(this::finishedCount).reversed()).forEach(ranking::add);
        for (int i = 0; i < ranking.size(); i++) {
            ranking.get(i).setRank(i + 1);
        }
        log(partner.name() + " and " + player.name() + " brought all their pieces home and win together");
        fire(l -> l.teamWon(partner, player));
        clock.pause();
        setPhase(TurnPhase.GAME_OVER);
        fire(l -> l.gameOver(List.copyOf(ranking)));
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
        int waiting = duel == null ? LastDuel.NOBODY : duel.takeGoesOn();
        if (waiting != LastDuel.NOBODY) {
            // the extra roll of the duel is over: the turn goes to the player it was taken from
            current = waiting - 1;
        }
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

    /** Every opponent piece on the board that has room to go back. */
    private List<Piece> pushTargetsOf(Player player) {
        return players.stream().filter(other -> !teams.together(other.color(), player.color())).flatMap(other -> other.pieces().stream())
                .filter(p -> p.position() > 0 && !isFinished(p)).toList();
    }

    // ------------------------------------------------------------------ saving

    /**
     * Everything needed to go on from this moment.
     *
     * @throws IllegalStateException if there is nothing to go on with: the game didn't start yet or is over
     */
    public SavedGame snapshot() {
        if (!started || phase == TurnPhase.GAME_OVER) {
            throw new IllegalStateException("Only a running game can be saved");
        }
        List<SavedGame.Seat> seats = players.stream().map(p -> new SavedGame.Seat(p.name(), p.color(), p.isComputer(),
                p.rank(), p.skipsTurn(), p.pieces().stream().map(Piece::position).toList(), p.style())).toList();
        return new SavedGame(difficulty, clock.elapsedMillis(), seats, BoardFactory.specials(board), current, phase, sixesInRow,
                bonusRolls, extraRoll, lastRoll, lastRollWasBonus, openQuestion(),
                questionPiece == null ? -1 : questionPiece.number(), questions == null ? Map.of() : questions.asked(),
                List.copyOf(recentLog), powers.snapshot(), duel == null ? null : duel.snapshot(), teams.areOn());
    }

    /** The number of the question somebody has to answer now, or 0. */
    private int openQuestion() {
        Question open = inDuel() ? duel.question() : question;
        return open == null ? 0 : open.id();
    }

    /**
     * Builds a saved game again. It waits until {@link #goOn()}, so a screen can be made for it first.
     *
     * @param deck draws the questions, or null for a game without them
     * @throws IllegalArgumentException if the saved values don't fit together
     */
    public static Game restore(SavedGame saved, QuestionDeck deck, Random random) {
        GameConfig.Builder config = GameConfig.builder().difficulty(saved.difficulty()).powers(saved.powers() != null)
                .blitz(saved.isBlitz()).teams(saved.teams());
        saved.seats().forEach(s -> config.seat(s.name(), s.color(), s.computer(), s.style()));
        Game game = new Game(config.build(), BoardFactory.restore(saved.difficulty(), saved.specials()), random);
        game.fill(saved, deck);
        return game;
    }

    private void fill(SavedGame saved, QuestionDeck deck) {
        questions = deck;
        if (deck != null) {
            deck.setAsked(saved.asked());
        }
        for (int i = 0; i < players.size(); i++) {
            fillPlayer(players.get(i), saved.seats().get(i));
        }
        check(!teams.areOn() || players.stream().noneMatch(p -> isHelping(p) && isHelping(partnerOf(p))),
                "This game is already over");
        players.stream().filter(Player::hasFinished).sorted(Comparator.comparingInt(Player::rank)).forEach(ranking::add);
        for (int i = 0; i < ranking.size(); i++) {
            check(ranking.get(i).rank() == i + 1, "The places don't follow each other");
        }
        check(saved.current() >= 0 && saved.current() < players.size(), "There is no player " + saved.current());
        current = saved.current();
        check(!currentPlayer().hasFinished() && ranking.size() < players.size() - 1, "This game is already over");
        check(saved.sixesInRow() >= 0 && saved.sixesInRow() < MAX_SIXES && saved.bonusRolls() >= 0
                && saved.playedMillis() >= 0, "A number is out of range");
        sixesInRow = saved.sixesInRow();
        bonusRolls = saved.bonusRolls();
        extraRoll = saved.extraRoll();
        lastRoll = saved.lastRoll();
        lastRollWasBonus = saved.lastRollWasBonus();
        phase = saved.phase();
        if (saved.duel() != null) {
            check(deck != null, "A duel needs questions");
            allowDuel(deck);
            check(!saved.duel().on() || phase == TurnPhase.ANSWER_QUESTION, "The duel waits for an answer");
            duel.fill(this, saved.duel(), saved.question());
        }
        fillPhase(saved);
        clock.setPlayed(saved.playedMillis());
        recentLog.addAll(saved.log());
        if (saved.powers() != null) {
            powers.fill(this, saved.powers());
        }
    }

    private void fillPlayer(Player player, SavedGame.Seat seat) {
        check(player.color() == seat.color() && seat.pieces().size() == piecesEach(), "The players are mixed up");
        for (int i = 0; i < piecesEach(); i++) {
            int position = seat.pieces().get(i);
            check(position >= Piece.IN_CASTLE && position <= board.finishIndex(), "A piece is off the board");
            player.pieces().get(i).moveTo(position);
        }
        // with teams nobody has a place before the end, a player who is home still helps
        check(seat.rank() >= 0 && (seat.rank() > 0) == (finishedCount(player) == piecesEach() && !teams.areOn()),
                "A place doesn't fit the pieces");
        player.setRank(seat.rank());
        if (seat.skipsTurn()) {
            player.loseNextTurn();
        }
    }

    /** What the current player can choose from is worked out again by the rules, not read from the file. */
    private void fillPhase(SavedGame saved) {
        switch (phase) {
            case ROLL -> { }
            case CHOOSE_MOVE -> {
                check(lastRoll != null, "The roll is missing");
                legalMoves = rules.findLegalMoves(movedBy(currentPlayer()), lastRoll);
                check(!legalMoves.isEmpty(), "There is no move to choose");
            }
            case CHOOSE_PUSH_TARGET -> {
                pushTargets = pushTargetsOf(currentPlayer());
                check(!pushTargets.isEmpty(), "There is no piece to push back");
            }
            case ANSWER_QUESTION -> {
                if (inDuel()) {
                    return;
                }
                check(questions != null && saved.questionBy() >= 0 && saved.questionBy() < piecesEach(),
                        "The question is missing");
                questionPiece = movedBy(currentPlayer()).pieces().get(saved.questionBy());
                Square square = squareOf(questionPiece);
                check(square != null && square.type() == SquareType.QUESTION, "The piece is not on a question square");
                question = questions.find(saved.question(), square.questionLevel())
                        .orElseThrow(() -> new IllegalArgumentException("The bank has no question of this level"));
            }
            case GAME_OVER -> throw new IllegalArgumentException("This game is already over");
        }
    }

    /** The last lines of the log, the newest at the end. */
    public List<String> recentLog() {
        return List.copyOf(recentLog);
    }

    private static void check(boolean fine, String problem) {
        if (!fine) {
            throw new IllegalArgumentException(problem);
        }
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
        if (phase == TurnPhase.CHOOSE_MOVE) {
            fire(l -> l.rolled(player, lastRoll));
        } else if (inDuel()) {
            fire(l -> l.duelStarted(duel.players().get(0), duel.players().get(1), duel.question()));
        } else if (phase == TurnPhase.ANSWER_QUESTION) {
            fire(l -> l.questionAsked(player, questionPiece, question));
        }
        fire(l -> l.phaseChanged(phase));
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
