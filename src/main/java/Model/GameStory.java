package Model;

import java.util.Optional;

/**
 * Remembers the best moments of one game while it is played: the first six, the capture that hurt the most,
 * the hardest right answer and the winner. The page at the end of the game is drawn from it.
 */
public final class GameStory implements GameListener {

    /** The first six of the game and the minute it was rolled in, counted from 1. */
    public record FirstSix(String name, PlayerColor color, int minute) { }

    /** A capture; {@code stepsLeft} is how far the captured piece still had to go to be home. */
    public record Capture(String by, PlayerColor byColor, String of, PlayerColor ofColor, int stepsLeft) { }

    /** A question that was answered right. */
    public record Answer(String name, PlayerColor color, QuestionLevel level) { }

    private final Game game;
    private final boolean whole;
    private FirstSix firstSix;
    private Capture capture;
    private Answer answer;
    private Piece attacker;
    private int captures;
    private int asked;
    private int right;

    /**
     * Listens to this game from now on.
     *
     * @param whole false for a game that goes on after "Continue": what happened before is not known,
     *              so its numbers can't be told
     */
    public GameStory(Game game, boolean whole) {
        this.game = game;
        this.whole = whole;
        game.addListener(this);
    }

    @Override
    public void rolled(Player player, DiceRoll roll) {
        if (firstSix == null && whole && roll.isSix()) {
            firstSix = new FirstSix(player.name(), player.color(), (int) (game.clock().elapsedMillis() / 60_000) + 1);
        }
    }

    @Override
    public void captured(Piece by, Piece victim) {
        captures++;
        attacker = by;
    }

    /** The way back to the castle follows a capture, and it tells where the piece was. */
    @Override
    public void pieceMoved(Piece piece, int from, int to) {
        if (attacker == null || to != Piece.IN_CASTLE) {
            return;
        }
        int left = game.board().finishIndex() - from;
        if (capture == null || left < capture.stepsLeft()) {
            capture = new Capture(name(attacker.color()), attacker.color(), name(piece.color()), piece.color(), left);
        }
        attacker = null;
    }

    @Override
    public void questionAnswered(Player player, Question question, int chosen, boolean correct) {
        asked++;
        if (!correct) {
            return;
        }
        right++;
        if (answer == null || question.level().compareTo(answer.level()) > 0) {
            answer = new Answer(player.name(), player.color(), question.level());
        }
    }

    private String name(PlayerColor color) {
        return game.players().stream().filter(p -> p.color() == color).findFirst().orElseThrow().name();
    }

    /** True if it was there from the first roll, so the numbers are the numbers of the whole game. */
    public boolean isWhole() {
        return whole;
    }

    public Optional<FirstSix> firstSix() {
        return Optional.ofNullable(firstSix);
    }

    /** The capture of the piece that was nearest to its home. */
    public Optional<Capture> capture() {
        return Optional.ofNullable(capture);
    }

    /** The first right answer on the hardest level that was answered right. */
    public Optional<Answer> answer() {
        return Optional.ofNullable(answer);
    }

    public int captures() {
        return captures;
    }

    public int asked() {
        return asked;
    }

    public int right() {
        return right;
    }
}
