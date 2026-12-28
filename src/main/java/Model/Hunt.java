package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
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
 * <p>The alligator walks round the board and always lies at one of its four sides. In a turn a player rolls,
 * moves one of two pieces and answers a question. On the side of the alligator the question is hard and a right
 * answer is worth three hits; on the sides next to it medium and two; on the far side easy and one. After a right
 * answer it is hurt and walks on to the next side. After a wrong one it bites a piece on its own side that is not
 * on a safe square, and if there is none it walks on; when it is furious it walks until it finds somebody, and bites
 * two. The team wins when its life is over and loses when all pieces are eaten.
 *
 * <p>If {@link #allowBetrayal()} was called, a person whose piece is about to be bitten may push a friend's piece into
 * the bite instead, once in a hunt.
 *
 * <p>If {@link #allowTurningBack()} was called, the team can undo one turn with a bite: until the next roll, or when the
 * bite took the last piece. Everything is as before that turn, and the same player rolls again.
 *
 * <p>With {@link #playedBy} a player is the alligator. Then it does nothing by itself: after every round it has one
 * choice, and one more for every wrong answer of the round. It bites, walks one side, or dives. Under water nobody knows
 * where it is, so all questions are easy.
 *
 * <p>This is a mode of its own. The rules in {@link Game} know nothing about it. Squares are numbers on the
 * ring, clockwise, and a piece that was eaten is at {@link Piece#IN_CASTLE}.
 */
public final class Hunt {
    public static final int MAX_PLAYERS = 4;
    public static final int PIECES_EACH = 2;
    /** The sides of the board: top, right, bottom, left. */
    public static final int SIDES = 4;
    private static final int SECOND_PIECE = 4;
    private static final int BROKEN = 6;
    /** The life when a player is the alligator, for teams of one to four. Measured, so that both sides can win. */
    static final int[] LIFE_OF_A_PLAYER = {5, 12, 22, 30};

    private final Board board;
    private final List<Square> ring;
    private final List<Player> players;
    private final QuestionDeck deck;
    private final Random random;
    private final List<HuntListener> listeners = new ArrayList<>();
    private final List<Piece> eaten = new ArrayList<>();
    private final Set<Integer> flooded = new TreeSet<>();
    private final Set<Integer> broken = new TreeSet<>();
    private int fullLife;
    private int life;
    private int side;
    private int turn;
    private int die;
    private Question question;
    private HuntPhase phase = HuntPhase.ROLL;
    private boolean started;
    private boolean lostOne;
    private boolean betrayalAllowed;
    /** The pieces that are bitten next, in this order. */
    private final List<Piece> doomed = new ArrayList<>();
    private Piece threatened;
    private final List<Player> traitors = new ArrayList<>();
    /** The player of the alligator, or null when it plays by itself. */
    private Alligator alligator;
    private boolean alligatorsTurn;
    private int choices;
    private int wrongAnswers;
    private boolean under;
    private boolean cameUp;
    /** The team still has its clock. */
    private boolean clock;
    /** How it was when this turn began. */
    private Moment turnBegan;
    /** Where the clock would turn back to, or null when there is nothing to undo. */
    private Moment undo;

    /** What a turn with a wrong answer can change. The life and the squares change only after a right one. */
    private record Moment(List<Integer> places, List<Piece> eaten, List<Player> traitors, int side, int turn, boolean lostOne) { }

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
        fullLife = 3 + 3 * players.size();
        life = fullLife;
        side = random.nextInt(SIDES);
    }

    /** A short hunt: the alligator is wounded already, and part of the board is under water. */
    static Hunt halfWay(List<GameConfig.Seat> team, QuestionDeck deck, Random random) {
        Hunt hunt = new Hunt(team, deck, random);
        while (hunt.stage() == HuntStage.CALM) {
            hunt.life--;
        }
        while (HuntStage.of(hunt.life - 1, hunt.fullLife) == HuntStage.WOUNDED) {
            hunt.life--;
        }
        hunt.flood();
        return hunt;
    }

    /** A hunt that begins with the fury: one more hit or two and the alligator is beaten. */
    static Hunt furious(List<GameConfig.Seat> team, QuestionDeck deck, Random random) {
        Hunt hunt = halfWay(team, deck, random);
        hunt.life--;
        hunt.breakSquares();
        return hunt;
    }

    /** A hunt that begins with a bite: the second piece of this player is in danger, and a friend can be pushed. */
    static Hunt biting(List<GameConfig.Seat> team, PlayerColor color, QuestionDeck deck, Random random) {
        Hunt hunt = new Hunt(team, deck, random);
        hunt.allowBetrayal();
        Player player = hunt.players.stream().filter(p -> p.color() == color).findFirst().orElseThrow();
        hunt.threatened = pieces(player).get(1);
        while (hunt.isSafe(hunt.threatened.position())) {
            hunt.threatened.moveTo(hunt.wrap(hunt.threatened.position() + 1));
        }
        hunt.side = hunt.sideOf(hunt.threatened.position());
        hunt.turn = hunt.players.indexOf(player);
        return hunt;
    }

    /** From now on a person may push a friend into the bite, once each. */
    public void allowBetrayal() {
        betrayalAllowed = true;
    }

    public boolean isBetrayalAllowed() {
        return betrayalAllowed;
    }

    /** From now on the team can turn back time, once in the hunt. Not when a player is the alligator. */
    public void allowTurningBack() {
        clock = true;
    }

    /** The clock was not used yet. */
    public boolean hasClock() {
        return clock && alligator == null;
    }

    /** Somebody was bitten in the last turn, and nobody rolled after it. */
    public boolean canTurnBack() {
        return started && undo != null && (phase == HuntPhase.ROLL || phase == HuntPhase.LAST_CHANCE);
    }

    /** This player is the alligator in the whole hunt. */
    public void playedBy(Alligator player) {
        if (started) {
            throw new IllegalStateException("The hunt has begun");
        }
        alligator = player;
        fullLife = LIFE_OF_A_PLAYER[players.size() - 1];
        life = fullLife;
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

    /** The side of the board where the alligator lies: 0 is the top, then clockwise. */
    public int side() {
        return side;
    }

    /** The player of the alligator, or null when it plays by itself. */
    public Alligator alligator() {
        return alligator;
    }

    public boolean isAlligatorsTurn() {
        return alligatorsTurn;
    }

    /** How often the alligator can still choose in this turn. */
    public int choices() {
        return choices;
    }

    /** True while it is under water and nobody knows its side. */
    public boolean isUnder() {
        return under;
    }

    /** The pieces it can bite now. */
    public List<Piece> biteable() {
        return under ? List.of() : prey(side);
    }

    /** How many pieces it could bite on this side. */
    public int preyOn(int where) {
        return prey(where).size();
    }

    /** What the alligator can do now. Under water it can only come up. It can't dive twice in a row. */
    public Set<AlligatorMove> alligatorMoves() {
        Set<AlligatorMove> moves = EnumSet.noneOf(AlligatorMove.class);
        if (phase == HuntPhase.ALLIGATOR && !under) {
            moves.addAll(EnumSet.of(AlligatorMove.WALK_ON, AlligatorMove.WALK_BACK, AlligatorMove.STAY));
            if (!biteable().isEmpty()) {
                moves.add(AlligatorMove.BITE);
            }
            if (!cameUp) {
                moves.add(AlligatorMove.DIVE);
            }
        }
        return moves;
    }

    /** The side of the board this square of the ring belongs to. */
    public int sideOf(int square) {
        Square s = ring.get(square);
        int arm = board.size() / 2 - 1;
        if (s.row() < arm) {
            return 0;
        }
        if (s.col() > board.size() - 1 - arm) {
            return 1;
        }
        return s.row() > board.size() - 1 - arm ? 2 : 3;
    }

    public int die() {
        return die;
    }

    public Question question() {
        return question;
    }

    /** The piece that is bitten if its owner betrays nobody, or null when no bite is waiting. */
    public Piece threatened() {
        return threatened;
    }

    /** The friends' pieces that can be pushed into the bite: not on a safe square, and not bitten anyway. */
    public List<Piece> betrayable() {
        return threatened == null ? List.of() : friendsOf(threatened);
    }

    public Player ownerOf(Piece piece) {
        return players.stream().filter(p -> p.color() == piece.color()).findFirst().orElseThrow();
    }

    /** Who pushed a friend into the bite, in this order. */
    public List<Player> traitors() {
        return List.copyOf(traitors);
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

    /** The level of the question for a piece on this square. */
    public QuestionLevel levelAt(int square) {
        if (under) {
            return QuestionLevel.EASY;
        }
        return switch (Math.floorMod(sideOf(square) - side, SIDES)) {
            case 0 -> QuestionLevel.HARD;
            case 2 -> QuestionLevel.EASY;
            default -> QuestionLevel.MEDIUM;
        };
    }

    /** Where the piece goes with the rolled number, square by square. Broken squares are jumped over and not counted. */
    public List<Integer> path(Piece piece) {
        List<Integer> path = new ArrayList<>(List.of(piece.position()));
        int at = piece.position();
        for (int left = die; left > 0; left--) {
            do {
                at = wrap(at + 1);
            } while (broken.contains(at));
            path.add(at);
        }
        return path;
    }

    // ------------------------------------------------------------------ playing

    public void start() {
        if (!started) {
            started = true;
            if (!flooded.isEmpty()) {
                Set<Integer> squares = Set.copyOf(flooded);
                fire(l -> l.stageChanged(HuntStage.WOUNDED, squares));
            }
            if (!broken.isEmpty()) {
                Set<Integer> squares = Set.copyOf(broken);
                fire(l -> l.stageChanged(HuntStage.FURIOUS, squares));
            }
            turnBegan = now();
            fire(l -> l.turnStarted(currentPlayer()));
            setPhase(threatened == null ? HuntPhase.ROLL : HuntPhase.BETRAY);
        }
    }

    public boolean isStarted() {
        return started;
    }

    /** Rolls the die. A player whose pieces were both eaten has nothing to move and still answers. */
    public void roll() {
        require(HuntPhase.ROLL);
        undo = null;
        Player player = currentPlayer();
        if (alive(player).isEmpty()) {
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
            goOn();
        } else if (alligator != null) {
            wrongAnswers++;
            goOn();
        } else {
            attack();
        }
    }

    /** The alligator bites this piece. Furious, it takes a second one from the same side. */
    public void bitePiece(Piece piece) {
        requireMove(AlligatorMove.BITE);
        if (!biteable().contains(piece)) {
            throw new IllegalArgumentException("Can't be bitten: " + piece);
        }
        choices--;
        doomed.add(piece);
        if (stage() == HuntStage.FURIOUS) {
            List<Piece> others = new ArrayList<>(prey(side));
            others.remove(piece);
            if (!others.isEmpty()) {
                doomed.add(others.get(random.nextInt(others.size())));
            }
        }
        biteOn();
    }

    /** The alligator walks one side, on or back. */
    public void walkOneSide(boolean on) {
        requireMove(on ? AlligatorMove.WALK_ON : AlligatorMove.WALK_BACK);
        choices--;
        walk(on ? 1 : -1);
        goOn();
    }

    /** The alligator goes under water until its next turn. */
    public void dive() {
        requireMove(AlligatorMove.DIVE);
        choices = 0;
        under = true;
        fire(HuntListener::dived);
        goOn();
    }

    /** The alligator comes up on this side, and still has all its choices. */
    public void comeUp(int where) {
        require(HuntPhase.ALLIGATOR);
        if (!under || where < 0 || where >= SIDES) {
            throw new IllegalArgumentException("It can't come up on side " + where);
        }
        under = false;
        cameUp = true;
        side = where;
        fire(l -> l.surfaced(where));
        setPhase(HuntPhase.ALLIGATOR);
    }

    /** The alligator does nothing more in this turn. */
    public void stay() {
        requireMove(AlligatorMove.STAY);
        choices = 0;
        goOn();
    }

    private void requireMove(AlligatorMove move) {
        require(HuntPhase.ALLIGATOR);
        if (!alligatorMoves().contains(move)) {
            throw new IllegalStateException("It can't do that now: " + move);
        }
    }

    /** Pushes this piece of a friend into the bite. The two pieces change places. */
    public void betray(Piece friend) {
        require(HuntPhase.BETRAY);
        if (!betrayable().contains(friend)) {
            throw new IllegalArgumentException("Can't be pushed: " + friend);
        }
        Piece saved = threatened;
        threatened = null;
        traitors.add(ownerOf(saved));
        int danger = saved.position();
        saved.moveTo(friend.position());
        friend.moveTo(danger);
        fire(l -> l.betrayed(saved, friend));
        bite(friend);
        biteOn();
    }

    /** Betrays nobody: the piece is bitten. */
    public void takeBite() {
        require(HuntPhase.BETRAY);
        Piece piece = threatened;
        threatened = null;
        bite(piece);
        biteOn();
    }

    /** The last turn never happened: its player rolls again, and gets another question. */
    public void turnBack() {
        if (!canTurnBack()) {
            throw new IllegalStateException("There is no bite to undo");
        }
        Moment then = undo;
        undo = null;
        clock = false;
        List<Piece> all = allPieces();
        for (int i = 0; i < all.size(); i++) {
            all.get(i).moveTo(then.places().get(i));
        }
        eaten.clear();
        eaten.addAll(then.eaten());
        traitors.clear();
        traitors.addAll(then.traitors());
        side = then.side();
        turn = then.turn();
        lostOne = then.lostOne();
        fire(HuntListener::turnedBack);
        fire(l -> l.turnStarted(currentPlayer()));
        setPhase(HuntPhase.ROLL);
    }

    /** The team doesn't turn back time after the last bite: the hunt is lost. */
    public void acceptLoss() {
        require(HuntPhase.LAST_CHANCE);
        undo = null;
        end(false);
    }

    private Moment now() {
        return new Moment(allPieces().stream().map(Piece::position).toList(), List.copyOf(eaten), List.copyOf(traitors),
                side, turn, lostOne);
    }

    private List<Piece> allPieces() {
        return players.stream().flatMap(p -> pieces(p).stream()).toList();
    }

    private void goOn() {
        if (life == 0) {
            end(true);
        } else if (players.stream().allMatch(p -> alive(p).isEmpty())) {
            if (undo == null) {
                end(false);
            } else {
                setPhase(HuntPhase.LAST_CHANCE);
            }
        } else if (alligatorsTurn && choices > 0) {
            setPhase(HuntPhase.ALLIGATOR);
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
        if (hits == QuestionLevel.HARD.steps() && !eaten.isEmpty()) {
            rescue(player);
        }
        if (stage() != before) {
            changeBoard(before);
        }
        if (alligator == null) {
            walk(1);
        }
    }

    private void rescue(Player player) {
        Piece piece = eaten.stream().filter(p -> p.color() == player.color()).findFirst().orElse(eaten.get(0));
        eaten.remove(piece);
        int start = startOf(piece.color());
        piece.moveTo(start);
        fire(l -> l.rescued(piece, start));
    }

    /** It bites on its own side, or walks on if nobody is there to bite. Furious, it goes on until it finds somebody. */
    private void attack() {
        List<Piece> prey = prey(side);
        if (prey.isEmpty()) {
            int sides = 1;
            while (stage() == HuntStage.FURIOUS && sides < SIDES && prey(wrapSide(side + sides)).isEmpty()) {
                sides++;
            }
            walk(sides % SIDES == 0 ? 1 : sides);
            if (stage() != HuntStage.FURIOUS) {
                goOn();
                return;
            }
            prey = prey(side);
        }
        List<Piece> bitten = new ArrayList<>(prey);
        Collections.shuffle(bitten, random);
        bitten.stream().limit(stage() == HuntStage.FURIOUS ? 2 : 1).forEach(doomed::add);
        biteOn();
    }

    /** Bites one after the other, and stops to ask when the owner of the next piece can still betray somebody. */
    private void biteOn() {
        while (!doomed.isEmpty()) {
            Piece next = doomed.remove(0);
            if (canBetray(next)) {
                threatened = next;
                setPhase(HuntPhase.BETRAY);
                return;
            }
            bite(next);
        }
        goOn();
    }

    private boolean canBetray(Piece piece) {
        Player owner = ownerOf(piece);
        return betrayalAllowed && !owner.isComputer() && !traitors.contains(owner) && !friendsOf(piece).isEmpty();
    }

    private List<Piece> friendsOf(Piece piece) {
        return players.stream().filter(p -> p.color() != piece.color()).flatMap(p -> alive(p).stream())
                .filter(p -> !isSafe(p.position()) && !doomed.contains(p)).toList();
    }

    /** The pieces on this side that are not safe. */
    private List<Piece> prey(int where) {
        return players.stream().flatMap(p -> alive(p).stream())
                .filter(p -> sideOf(p.position()) == where && !isSafe(p.position())).toList();
    }

    private void walk(int sides) {
        int from = side;
        side = wrapSide(side + sides);
        fire(l -> l.walked(from, sides));
    }

    private void bite(Piece piece) {
        if (hasClock()) {
            undo = turnBegan;
        }
        int square = piece.position();
        piece.moveTo(Piece.IN_CASTLE);
        eaten.add(piece);
        lostOne = true;
        fire(l -> l.eaten(piece, square));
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
            if (broken.size() < BROKEN && ring.get(square).type() == SquareType.NORMAL && !isTaken(square) && !flooded.contains(square)
                    && !broken.contains(wrap(square - 1)) && !broken.contains(wrap(square + 1))) {
                broken.add(square);
            }
        }
    }

    private void nextTurn() {
        if (alligator != null && !alligatorsTurn && turn == players.size() - 1) {
            alligatorsTurn = true;
            choices = 1 + wrongAnswers;
            wrongAnswers = 0;
            cameUp = false;
            fire(l -> l.alligatorTurn(alligator, choices));
            setPhase(HuntPhase.ALLIGATOR);
            return;
        }
        alligatorsTurn = false;
        turn = (turn + 1) % players.size();
        turnBegan = now();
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

    private static int wrapSide(int number) {
        return Math.floorMod(number, SIDES);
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
