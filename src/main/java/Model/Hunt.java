package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * The Hunt: one to four players together against the alligator, on the ring of the Easy board.
 *
 * <p>In a turn a player rolls, moves one of two pieces and answers a question. The nearer the piece is
 * to the alligator, the harder the question and the deeper the wound. A right answer hurts it and it runs
 * away; after a wrong one it runs to the nearest piece that is not on a safe square and eats it if it gets
 * there, or dives and comes up somewhere else if everybody is safe. The team wins when its life is over and
 * loses when all pieces are eaten.
 *
 * <p>This is a mode of its own. The rules in {@link Game} know nothing about it. Squares are numbers on the
 * ring, clockwise, and a piece that was eaten is at {@link Piece#IN_CASTLE}.
 */
public final class Hunt {
    public static final int MAX_PLAYERS = 4;
    public static final int PIECES_EACH = 2;
    /** Up to here the question is hard, and up to {@link #MIDDLE} medium. */
    public static final int NEAR = 4;
    public static final int MIDDLE = 9;
    private static final int SECOND_PIECE = 4;
    private static final int FLEES = 5;
    private static final int BROKEN = 6;

    private final Board board;
    private final List<Square> ring;
    private final List<Player> players;
    private final QuestionDeck deck;
    private final Random random;
    private final List<HuntListener> listeners = new ArrayList<>();
    private final List<Piece> eaten = new ArrayList<>();
    private final Set<Integer> flooded = new TreeSet<>();
    private final Set<Integer> broken = new TreeSet<>();
    private final int fullLife;
    private int life;
    private int alligator;
    private int turn;
    private int die;
    private Piece fighter;
    private Question question;
    private HuntPhase phase = HuntPhase.ROLL;
    private boolean started;
    private boolean lostOne;

    public Hunt(List<GameConfig.Seat> team, QuestionDeck deck, Random random) {
        if (team.isEmpty() || team.size() > MAX_PLAYERS
                || team.stream().map(GameConfig.Seat::color).distinct().count() != team.size()) {
            throw new IllegalArgumentException("A team has 1 to 4 players with different colors");
        }
        this.deck = deck;
        this.random = random;
        board = BoardFactory.create(Difficulty.EASY, random);
        ring = board.rings().get(0);
        players = team.stream().map(s -> new Player(s.name(), s.color(), s.computer())).toList();
        for (Player player : players) {
            int start = startOf(player.color());
            pieces(player).get(0).moveTo(start);
            pieces(player).get(1).moveTo(wrap(start + SECOND_PIECE));
        }
        fullLife = 4 + 2 * players.size();
        life = fullLife;
        // in the gap behind the second piece of one of the players
        Player first = players.get(random.nextInt(players.size()));
        alligator = wrap(startOf(first.color()) + SECOND_PIECE + NEAR + 1);
    }

    public void addListener(HuntListener listener) {
        listeners.add(listener);
    }

    public void removeListener(HuntListener listener) {
        listeners.remove(listener);
    }

    // ------------------------------------------------------------------ what the screen asks

    public Board board() {
        return board;
    }

    /** The squares of the ring, clockwise. */
    public List<Square> ring() {
        return ring;
    }

    public List<Player> players() {
        return players;
    }

    /** The two pieces this player has in the hunt. */
    public static List<Piece> pieces(Player player) {
        return player.pieces().subList(0, PIECES_EACH);
    }

    public Player currentPlayer() {
        return players.get(turn);
    }

    public HuntPhase phase() {
        return phase;
    }

    public HuntStage stage() {
        return HuntStage.of(life, fullLife);
    }

    public int life() {
        return life;
    }

    public int fullLife() {
        return fullLife;
    }

    /** The square where the alligator is. */
    public int alligator() {
        return alligator;
    }

    public int die() {
        return die;
    }

    public Question question() {
        return question;
    }

    public Set<Integer> flooded() {
        return Collections.unmodifiableSet(flooded);
    }

    public Set<Integer> broken() {
        return Collections.unmodifiableSet(broken);
    }

    /** The alligator can't eat a piece here. */
    public boolean isSafe(int square) {
        return ring.get(square).isProtected() && !flooded.contains(square);
    }

    public boolean isAlive(Piece piece) {
        return !piece.inCastle();
    }

    /** Squares between this one and the alligator, the shorter way round. */
    public int distance(int square) {
        int ahead = wrap(alligator - square);
        return Math.min(ahead, ring.size() - ahead);
    }

    /** The level of the question for a fight from this square. */
    public QuestionLevel levelAt(int square) {
        int far = distance(square);
        if (far <= NEAR) {
            return QuestionLevel.HARD;
        }
        return far <= MIDDLE ? QuestionLevel.MEDIUM : QuestionLevel.EASY;
    }

    /**
     * Where the piece goes with the rolled number, square by square. It can't pass the alligator: it stops
     * in front of it, and may even stay where it is. Broken squares are jumped over and not counted.
     */
    public List<Integer> path(Piece piece) {
        List<Integer> path = new ArrayList<>(List.of(piece.position()));
        int at = piece.position();
        for (int left = die; left > 0; left--) {
            int next = wrap(at + 1);
            while (broken.contains(next)) {
                next = wrap(next + 1);
            }
            if (next == alligator) {
                break;
            }
            at = next;
            path.add(at);
        }
        return path;
    }

    // ------------------------------------------------------------------ playing

    public void start() {
        if (!started) {
            started = true;
            fire(l -> l.turnStarted(currentPlayer()));
            setPhase(HuntPhase.ROLL);
        }
    }

    public boolean isStarted() {
        return started;
    }

    /** Rolls the die. A player whose pieces were both eaten has nothing to move and still answers. */
    public void roll() {
        require(HuntPhase.ROLL);
        Player player = currentPlayer();
        if (alive(player).isEmpty()) {
            fighter = null;
            ask(QuestionLevel.EASY);
            return;
        }
        die = 1 + random.nextInt(6);
        fire(l -> l.rolled(player, die));
        setPhase(HuntPhase.MOVE);
    }

    /** Moves this piece and asks the question that fits its new place. */
    public void move(Piece piece) {
        require(HuntPhase.MOVE);
        if (!alive(currentPlayer()).contains(piece)) {
            throw new IllegalArgumentException("Not a piece of this player: " + piece);
        }
        List<Integer> path = path(piece);
        fighter = piece;
        piece.moveTo(path.get(path.size() - 1));
        fire(l -> l.pieceMoved(piece, path));
        ask(levelAt(piece.position()));
    }

    /** @param chosen the answer, or -1 when the time ran out, which is wrong too */
    public void answer(int chosen) {
        require(HuntPhase.ANSWER);
        Question asked = question;
        Player player = currentPlayer();
        boolean correct = asked.isCorrect(chosen);
        question = null;
        fire(l -> l.answered(player, asked, chosen, correct));
        if (correct) {
            wound(player, asked.level().steps());
        } else {
            attack();
        }
        if (life == 0) {
            end(true);
        } else if (players.stream().allMatch(p -> alive(p).isEmpty())) {
            end(false);
        } else {
            nextTurn();
        }
    }

    private void ask(QuestionLevel level) {
        Optional<Question> drawn = deck.draw(level);
        for (QuestionLevel other : QuestionLevel.values()) {
            if (drawn.isEmpty()) {
                drawn = deck.draw(other);
            }
        }
        if (drawn.isEmpty()) {
            nextTurn(); // an empty bank: nobody can fight
            return;
        }
        question = drawn.get();
        fire(l -> l.questionAsked(currentPlayer(), question));
        setPhase(HuntPhase.ANSWER);
    }

    private void wound(Player player, int hits) {
        HuntStage before = stage();
        life = Math.max(0, life - hits);
        fire(l -> l.wounded(player, hits, life));
        if (life == 0) {
            return;
        }
        flee(hits);
        if (hits == QuestionLevel.HARD.steps() && !eaten.isEmpty()) {
            rescue(player);
        }
        if (stage() != before) {
            changeBoard(before);
        }
    }

    /** It runs away from the piece that hurt it, to a square where nobody stands. */
    private void flee(int hits) {
        int step = fighter != null && wrap(alligator - fighter.position()) > ring.size() / 2 ? -1 : 1;
        List<Integer> path = new ArrayList<>(List.of(alligator));
        int at = alligator;
        for (int left = FLEES + hits; left > 0 || isTaken(at) || broken.contains(at); left--) {
            at = wrap(at + step);
            path.add(at);
        }
        alligator = at;
        fire(l -> l.alligatorMoved(path, true));
    }

    private void rescue(Player player) {
        Piece piece = eaten.stream().filter(p -> p.color() == player.color()).findFirst().orElse(eaten.get(0));
        eaten.remove(piece);
        int start = startOf(piece.color());
        piece.moveTo(start);
        fire(l -> l.rescued(piece, start));
    }

    /** It runs to the nearest piece that is not safe. If everybody is safe it dives and comes up somewhere else. */
    private void attack() {
        List<Piece> prey = new ArrayList<>(players.stream().flatMap(p -> alive(p).stream())
                .filter(p -> !isSafe(p.position())).toList());
        if (prey.isEmpty()) {
            dive();
            return;
        }
        Collections.shuffle(prey, random); // two pieces that are as near as each other
        int target = prey.stream().map(Piece::position).min(Comparator.comparing(this::distance)).orElseThrow();
        int step = wrap(target - alligator) <= ring.size() / 2 ? 1 : -1;
        List<Integer> path = new ArrayList<>(List.of(alligator));
        for (int left = stage().reach(players.size()); left > 0 && alligator != target; left--) {
            alligator = wrap(alligator + step);
            path.add(alligator);
        }
        // it never rests on a safe square where somebody stands
        while (alligator != target && isTaken(alligator)) {
            path.remove(path.size() - 1);
            alligator = path.get(path.size() - 1);
        }
        fire(l -> l.alligatorMoved(path, false));
        for (Piece piece : prey) {
            if (piece.position() == alligator) {
                piece.moveTo(Piece.IN_CASTLE);
                eaten.add(piece);
                lostOne = true;
                fire(l -> l.eaten(piece, alligator));
            }
        }
    }

    private void dive() {
        int from = alligator;
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < ring.size(); i++) {
            if (i != from && !isTaken(i) && !broken.contains(i)) {
                free.add(i);
            }
        }
        alligator = free.get(random.nextInt(free.size()));
        fire(l -> l.dived(from, alligator));
    }

    private void changeBoard(HuntStage before) {
        if (before == HuntStage.CALM) {
            flood();
            Set<Integer> squares = Set.copyOf(flooded);
            fire(l -> l.stageChanged(HuntStage.WOUNDED, squares));
        }
        if (stage() == HuntStage.FURIOUS) {
            breakSquares();
            Set<Integer> squares = Set.copyOf(broken);
            fire(l -> l.stageChanged(HuntStage.FURIOUS, squares));
        }
    }

    /** Two of the four stars go under water, each with the squares next to it. */
    private void flood() {
        List<Integer> stars = new ArrayList<>();
        for (int i = 0; i < ring.size(); i++) {
            if (ring.get(i).type() == SquareType.SAFE) {
                stars.add(i);
            }
        }
        Collections.shuffle(stars, random);
        for (int star : stars.subList(0, stars.size() / 2)) {
            for (int next = -1; next <= 1; next++) {
                flooded.add(wrap(star + next));
            }
        }
    }

    /** Only plain squares break, never two in a row and never under somebody. */
    private void breakSquares() {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < ring.size(); i++) {
            all.add(i);
        }
        Collections.shuffle(all, random);
        for (int square : all) {
            if (broken.size() < BROKEN && ring.get(square).type() == SquareType.NORMAL && square != alligator
                    && !isTaken(square) && !flooded.contains(square)
                    && !broken.contains(wrap(square - 1)) && !broken.contains(wrap(square + 1))) {
                broken.add(square);
            }
        }
    }

    private void nextTurn() {
        turn = (turn + 1) % players.size();
        fighter = null;
        fire(l -> l.turnStarted(currentPlayer()));
        setPhase(HuntPhase.ROLL);
    }

    private void end(boolean won) {
        fire(l -> l.ended(won, won && !lostOne));
        setPhase(HuntPhase.OVER);
    }

    private List<Piece> alive(Player player) {
        return pieces(player).stream().filter(this::isAlive).toList();
    }

    /** The pieces the current player can move. */
    public List<Piece> movable() {
        return phase == HuntPhase.MOVE ? alive(currentPlayer()) : List.of();
    }

    private boolean isTaken(int square) {
        return players.stream().anyMatch(p -> alive(p).stream().anyMatch(q -> q.position() == square));
    }

    private int startOf(PlayerColor color) {
        return ring.indexOf(board.route(color).get(0));
    }

    private int wrap(int square) {
        return Math.floorMod(square, ring.size());
    }

    private void require(HuntPhase expected) {
        if (!started || phase != expected) {
            throw new IllegalStateException("The hunt waits for " + phase + ", not for " + expected);
        }
    }

    private void setPhase(HuntPhase next) {
        phase = next;
        fire(l -> l.phaseChanged(next));
    }

    private void fire(Consumer<HuntListener> event) {
        new LinkedHashSet<>(listeners).forEach(event);
    }
}
