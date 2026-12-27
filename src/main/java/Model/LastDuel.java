package Model;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The last duel: once in a game, when a second player has only one piece left to bring home, those two get the same
 * hard question. The first right answer gives one extra roll, and then the game goes on where it stopped. It is an
 * extra, so a normal game doesn't have one (see {@link Game#allowDuel}).
 */
public final class LastDuel {
    /** The time for the question, for both players together. */
    public static final int SECONDS = 20;
    /** Nobody waits for the turn while an extra roll is played. */
    static final int NOBODY = -1;

    private final QuestionDeck deck;
    private final Set<PlayerColor> out = EnumSet.noneOf(PlayerColor.class);
    private boolean over;
    private List<Player> players = List.of();
    private Question question;
    /** Who has the turn after the extra roll, or {@link #NOBODY}. */
    private int goesOn = NOBODY;

    LastDuel(QuestionDeck deck) {
        this.deck = deck;
    }

    /** The two players, the first one in the turn order on the left. Empty when no duel is on. */
    public List<Player> players() {
        return players;
    }

    /** The question both have to answer, or null when no duel is on. */
    public Question question() {
        return question;
    }

    /** True while the two have to answer. */
    public boolean isOn() {
        return question != null;
    }

    /** True while this player has not answered wrong in the duel that is on. */
    public boolean canAnswer(Player player) {
        return players.contains(player) && !out.contains(player.color());
    }

    /** True once the duel of this game is behind, or can't come any more. */
    public boolean isOver() {
        return over;
    }

    /** Looks between two turns if the moment is there. It comes only once, also when the bank has no hard question. */
    boolean begins(Game game) {
        if (over) {
            return false;
        }
        List<Player> close = close(game);
        if (close.size() < 2) {
            return false;
        }
        Question drawn;
        try {
            drawn = deck.draw(QuestionLevel.HARD).orElse(null);
        } catch (RuntimeException e) {
            drawn = null; // the bank can't be read: the game goes on without a duel
        }
        if (drawn == null) {
            over = true;
            return false;
        }
        players = close;
        question = drawn;
        return true;
    }

    /** The first two players who have one piece left to bring home. Partners don't fight each other. */
    private static List<Player> close(Game game) {
        List<Player> close = new ArrayList<>();
        for (Player p : game.players()) {
            if (!p.hasFinished() && game.finishedCount(p) == game.piecesEach() - 1 && close.size() < 2
                    && close.stream().noneMatch(other -> game.teams().together(other.color(), p.color()))) {
                close.add(p);
            }
        }
        return close;
    }

    /** A wrong answer. False if the other one is out already, so nobody can answer any more. */
    boolean goesOnWithout(Player player) {
        out.add(player.color());
        return players.stream().anyMatch(this::canAnswer);
    }

    /** The duel is decided. {@code next} has the turn after the extra roll, or it is {@link #NOBODY}. */
    void end(int next) {
        over = true;
        players = List.of();
        question = null;
        out.clear();
        goesOn = next;
    }

    /** Who had the turn before the extra roll, or {@link #NOBODY}. It is asked once. */
    int takeGoesOn() {
        int next = goesOn;
        goesOn = NOBODY;
        return next;
    }

    // ------------------------------------------------------------------ saving

    SavedGame.Duel snapshot() {
        return new SavedGame.Duel(isOn(), over, Set.copyOf(out), goesOn);
    }

    /** @param asked number of the open question, only when the duel was on */
    void fill(Game game, SavedGame.Duel saved, int asked) {
        over = saved.over();
        goesOn = saved.goesOn();
        if (goesOn < NOBODY || goesOn >= game.players().size() || saved.on() && over) {
            throw new IllegalArgumentException("The duel doesn't fit the game");
        }
        if (saved.on()) {
            players = close(game);
            out.addAll(saved.out());
            question = deck.find(asked, QuestionLevel.HARD)
                    .orElseThrow(() -> new IllegalArgumentException("The bank has no hard question"));
            if (players.size() < 2 || players.stream().noneMatch(this::canAnswer)) {
                throw new IllegalArgumentException("Nobody can answer in this duel");
            }
        }
    }
}
