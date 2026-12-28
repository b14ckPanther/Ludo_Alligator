package Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The prepared positions of the three-minute tour. The tour plays with the same rules as every other game; only
 * where it begins and the first dice are arranged, so that a hit, a question and a surprise come one after the other.
 */
public final class ThreeMinutes {
    /** The board of the tour: the special squares of this seed lie where the pieces below need them. */
    private static final int BOARD = 29;
    /** On this seed one wrong and two right answers show a bite, the fury and the end. */
    private static final int HUNT = 9;
    /**
     * What the dice show, counted from 0: Red 3 x (5 - 1), Green 4 x (4 - 1), Yellow 2 x (6 - 1), and then
     * the ticket of Yellow's surprise, which is the one straight to the finish.
     */
    private static final int[] DICE = {2, 4, 3, 3, 1, 5, 5};

    /** About how long one turn of a computer is seen, in seconds. */
    private static final int SECONDS_OF_A_TURN = 4;

    private ThreeMinutes() { }

    /** A Hard game near its end. Red can hit Blue, Green stands before a question and Yellow before a surprise. */
    public static Game game(QuestionDeck deck) {
        return game(deck, PlayerColor.RED);
    }

    /** The same game, but with the turn of Red (the hit), Green (the question) or Yellow (the surprise). */
    public static Game game(QuestionDeck deck, PlayerColor turn) {
        return Table.near(turn).restore(deck);
    }

    /** The last duel: Red and Green have one piece left each, and both have to answer the same question. */
    public static Game duel(QuestionDeck deck) {
        Question asked = deck.draw(QuestionLevel.HARD).orElseThrow(() -> new IllegalStateException("No hard question"));
        Table table = Table.near(PlayerColor.RED);
        int home = table.board.finishIndex();
        table.pieces.set(0, List.of(161, home, home, home));
        table.pieces.set(1, List.of(138, home, home, home));
        table.pieces.set(2, List.of(162, home, 60, Piece.IN_CASTLE));
        table.duel = new SavedGame.Duel(true, false, Set.of(), LastDuel.NOBODY);
        table.question = asked.id();
        return table.restore(deck);
    }

    /** Two against two: Red plays with Yellow, and hits a piece of the others. */
    public static Game teams(QuestionDeck deck) {
        Table table = Table.near(PlayerColor.RED);
        table.teams = true;
        return table.restore(deck);
    }

    /**
     * A turn in which this guardian uses its power. The shark bites Red three squares in front of it, the dragon covers
     * Green's piece, the fox throws a bad number again, and the phoenix saves the piece that Blue hits.
     */
    public static Game power(QuestionDeck deck, Power power) {
        Table table = Table.near(power == Power.REBIRTH ? PlayerColor.BLUE : power.color());
        int castle = Piece.IN_CASTLE;
        int home = table.board.finishIndex();
        // Red's 173 is the same square as Blue's 134
        switch (power) {
            case REBIRTH -> {
                table.pieces.set(0, List.of(173, home, castle, castle));
                table.pieces.set(3, List.of(122, home, castle, castle));
                table.dice = new int[]{2, 4};
            }
            case BITE -> {
                table.pieces.set(0, List.of(173, home, castle, castle));
                table.pieces.set(3, List.of(131, home, castle, castle));
                table.dice = new int[]{0, 1};
            }
            case TRICK -> table.dice = new int[]{0, 1, 1, 5, 5};
            case SHIELD -> table.dice = new int[]{0, 1};
        }
        Map<PlayerColor, Powers.State> states = new EnumMap<>(PlayerColor.class);
        for (PlayerColor color : PlayerColor.values()) {
            states.put(color, color == power.color() ? Powers.State.READY : Powers.State.USED);
        }
        table.powers = new SavedGame.Powers(states, -1);
        return table.restore(deck);
    }

    /** A Hard game that four computers played to the end, and what was told about it. */
    public record Played(Game game, GameStory story, long seconds) { }

    /** Nobody saw this game, so its length is what the same turns take on the board at normal speed. */
    public static Played played(QuestionDeck deck) {
        GameConfig.Builder table = GameConfig.builder().difficulty(Difficulty.HARD);
        team().forEach(seat -> table.seat(seat.name(), seat.color(), true));
        Random random = new Random(BOARD);
        Game game = new Game(table.build(), BoardFactory.create(Difficulty.HARD, random), random);
        game.useQuestions(deck);
        GameStory story = new GameStory(game, true);
        ComputerPlayer computer = new ComputerPlayer(random);
        int rolls = 0;
        game.start();
        while (game.phase() != TurnPhase.GAME_OVER) {
            switch (game.phase()) {
                case ROLL -> {
                    game.roll();
                    rolls++;
                }
                case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
                case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
                case ANSWER_QUESTION -> game.answer(computer.answer(game.currentQuestion()));
                default -> throw new IllegalStateException("A normal game has no " + game.phase());
            }
        }
        return new Played(game, story, (long) rolls * SECONDS_OF_A_TURN);
    }

    /** The Hunt with one bite that the team can undo: the wrong answer brings it. */
    public static Hunt turningBack(QuestionDeck deck) {
        Hunt hunt = hunt(deck);
        hunt.allowTurningBack();
        return hunt;
    }

    /** The Hunt from the middle: one right answer makes the alligator furious. */
    public static Hunt hunt(QuestionDeck deck) {
        return Hunt.halfWay(team(), deck, new Random(HUNT));
    }

    /** The Hunt at the moment when the alligator gets furious. */
    public static Hunt fury(QuestionDeck deck) {
        return Hunt.furious(team(), deck, new Random(HUNT));
    }

    /** The Hunt at the moment when this player can betray a friend. */
    public static Hunt betrayal(QuestionDeck deck, PlayerColor traitor) {
        return Hunt.biting(team(), traitor, deck, new Random(HUNT));
    }

    private static List<GameConfig.Seat> team() {
        List<GameConfig.Seat> team = new ArrayList<>();
        for (PlayerColor color : PlayerColor.values()) {
            team.add(new GameConfig.Seat("Player " + (team.size() + 1), color));
        }
        return team;
    }

    /** Where everything stands when a prepared game begins. */
    private static final class Table {
        private final Board board = BoardFactory.create(Difficulty.HARD, new Random(BOARD));
        private final List<List<Integer>> pieces;
        private final int turn;
        private int[] dice;
        private SavedGame.Powers powers;
        private SavedGame.Duel duel;
        private int question;
        private boolean teams;

        private Table(int turn) {
            this.turn = turn;
            int home = board.finishIndex();
            int castle = Piece.IN_CASTLE;
            pieces = new ArrayList<>(List.of(List.of(161, home, castle, castle), List.of(138, home, castle, castle),
                    List.of(162, home, home, home), List.of(134, home, 60, castle)));
            dice = Arrays.copyOfRange(DICE, Math.min(2 * turn, DICE.length), DICE.length);
        }

        /** The end of the game of the tour, with the turn of this player. */
        static Table near(PlayerColor turn) {
            return new Table(team().stream().map(GameConfig.Seat::color).toList().indexOf(turn));
        }

        Game restore(QuestionDeck deck) {
            List<SavedGame.Seat> seats = new ArrayList<>();
            for (GameConfig.Seat seat : team()) {
                seats.add(new SavedGame.Seat(seat.name(), seat.color(), false, 0, false, pieces.get(seats.size())));
            }
            return Game.restore(new SavedGame(Difficulty.HARD, 0, seats, BoardFactory.specials(board), turn,
                    duel == null ? TurnPhase.ROLL : TurnPhase.ANSWER_QUESTION, 0, 0, false, null, false, question, -1,
                    Map.of(), List.of(), powers, duel, teams), deck, new Arranged(dice));
        }
    }

    /** Gives these numbers first, and is a normal random after them. */
    private static final class Arranged extends Random {
        private static final long serialVersionUID = 1;
        private final int[] first;
        private int given;

        Arranged(int... first) {
            this.first = first.clone();
        }

        @Override
        public int nextInt(int bound) {
            return given < first.length ? first[given++] % bound : super.nextInt(bound);
        }
    }
}
