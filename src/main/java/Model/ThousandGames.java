package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Many whole games of four computer players, side by side. They are real games with the rules of {@link Game}, so a
 * mistake in the rules shows itself here: a game that breaks or never ends is counted. The same seed gives the same
 * games again.
 */
public final class ThousandGames {
    public static final int GAMES = 1000;
    /** No real game is near this many steps; one that gets here is stuck. */
    static final int TOO_LONG = 50_000;
    private static final List<PlayerColor> TABLE = List.of(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW,
            PlayerColor.BLUE);

    private final List<OneGame> games = new ArrayList<>();

    public ThousandGames(int games, long seed) {
        // an Easy board has no question or surprise squares, so all the games can lie on the same one
        Board board = BoardFactory.create(Difficulty.EASY, new Random(seed));
        for (int i = 0; i < games; i++) {
            this.games.add(new OneGame(board, i, seed + i));
        }
    }

    public int size() {
        return games.size();
    }

    /** Every game that isn't over does this many steps: a roll, a move or a choice. */
    public void step(int steps) {
        games.forEach(g -> g.step(steps));
    }

    /** Plays all of them to the end, on all the processors. */
    public void finish() {
        IntStream.range(0, games.size()).parallel().forEach(i -> games.get(i).step(TOO_LONG));
    }

    public Game game(int index) {
        return games.get(index).game;
    }

    /** Who won this game, or null while it is played. */
    public PlayerColor winner(int index) {
        OneGame g = games.get(index);
        return g.isOver() ? g.game.ranking().get(0).color() : null;
    }

    public List<PlayerColor> winners() {
        List<PlayerColor> all = new ArrayList<>();
        for (int i = 0; i < games.size(); i++) {
            all.add(winner(i));
        }
        return all;
    }

    public int wins(PlayerColor color) {
        return (int) winners().stream().filter(w -> w == color).count();
    }

    public int finished() {
        return (int) games.stream().filter(OneGame::isOver).count();
    }

    /** Games that broke with an error. */
    public int broken() {
        return (int) games.stream().filter(g -> g.broken).count();
    }

    /** Games that never came to an end. */
    public int stuck() {
        return (int) games.stream().filter(OneGame::isStuck).count();
    }

    /** True when no game goes on any more. */
    public boolean isDone() {
        return games.stream().noneMatch(OneGame::goesOn);
    }

    private static final class OneGame {
        private final Game game;
        private final ComputerPlayer computer;
        private int steps;
        private boolean broken;

        OneGame(Board board, int number, long seed) {
            Random random = new Random(seed);
            GameConfig.Builder table = GameConfig.builder().difficulty(Difficulty.EASY);
            TABLE.forEach(c -> table.seat(c.name(), c, true));
            computer = new ComputerPlayer(random);
            game = new Game(table.build(), board, random);
            game.startWith(game.players().get(number % TABLE.size())); // everybody begins as often as the others
            game.start();
        }

        boolean isOver() {
            return game.phase() == TurnPhase.GAME_OVER;
        }

        boolean isStuck() {
            return steps >= TOO_LONG && !isOver();
        }

        boolean goesOn() {
            return !broken && !isOver() && steps < TOO_LONG;
        }

        void step(int most) {
            try {
                for (int i = 0; i < most && goesOn(); i++) {
                    next();
                    steps++;
                }
            } catch (RuntimeException e) {
                broken = true; // the others go on, and the number of broken games is shown
            }
        }

        private void next() {
            switch (game.phase()) {
                case ROLL -> game.roll();
                case CHOOSE_MOVE -> game.play(computer.chooseMove(game, game.legalMoves()));
                case CHOOSE_PUSH_TARGET -> game.pushBack(computer.choosePushTarget(game.pushTargets()));
                case ANSWER_QUESTION -> game.answer(computer.answer(game.currentQuestion()));
                default -> throw new IllegalStateException("A normal game has no " + game.phase());
            }
        }
    }
}
