package Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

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

    private ThreeMinutes() { }

    /** A Hard game near its end. Red can hit Blue, Green stands before a question and Yellow before a surprise. */
    public static Game game(QuestionDeck deck) {
        return game(deck, PlayerColor.RED);
    }

    /** The same game, but with the turn of Red (the hit), Green (the question) or Yellow (the surprise). */
    public static Game game(QuestionDeck deck, PlayerColor turn) {
        int first = team().stream().map(GameConfig.Seat::color).toList().indexOf(turn);
        int[] dice = Arrays.copyOfRange(DICE, Math.min(2 * first, DICE.length), DICE.length);
        Board board = BoardFactory.create(Difficulty.HARD, new Random(BOARD));
        int home = board.finishIndex();
        int castle = Piece.IN_CASTLE;
        List<List<Integer>> pieces = List.of(List.of(161, home, castle, castle), List.of(138, home, castle, castle),
                List.of(162, home, home, home), List.of(134, home, 60, castle));
        List<SavedGame.Seat> seats = new ArrayList<>();
        for (GameConfig.Seat seat : team()) {
            seats.add(new SavedGame.Seat(seat.name(), seat.color(), false, 0, false, pieces.get(seats.size())));
        }
        return Game.restore(new SavedGame(Difficulty.HARD, 0, seats, BoardFactory.specials(board), first, TurnPhase.ROLL,
                0, 0, false, null, false, 0, -1, Map.of(), List.of()), deck, new Arranged(dice));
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
