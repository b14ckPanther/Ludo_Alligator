package Model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The powers of one game. They are an extra: in a game without them this object is empty, nobody ever has a power,
 * and the game goes on exactly by its normal rules.
 *
 * <p>A player gets the power of the color with the first six, and can use it once.
 */
public final class Powers {
    /** The power of one player. */
    public enum State { WAITING, READY, USED }

    /** The shark reaches this many squares in front of a piece. */
    public static final int BITE_REACH = 6;

    private final Map<PlayerColor, State> states = new EnumMap<>(PlayerColor.class);
    private Piece shielded;

    /** @param colors the colors that play with powers; none in a normal game */
    Powers(Collection<PlayerColor> colors) {
        colors.forEach(color -> states.put(color, State.WAITING));
    }

    public boolean areOn() {
        return !states.isEmpty();
    }

    /** What is with the power of this color, or null in a game without powers. */
    public State stateOf(PlayerColor color) {
        return states.get(color);
    }

    /** The piece nobody can capture now, or null. */
    public Piece shielded() {
        return shielded;
    }

    /**
     * The phoenix saves half of the way of a piece, and the shark takes half of it. With this the four powers are
     * about equally strong on every board: every color won 22 to 29 of 100 games between computers.
     */
    static int half(int position) {
        return position / 2;
    }

    boolean protects(Piece piece) {
        return piece == shielded;
    }

    /** The first six of a player brings the power. */
    void rolled(Game game, Player player, DiceRoll roll) {
        if (roll.isSix() && stateOf(player.color()) == State.WAITING) {
            states.put(player.color(), State.READY);
            Power power = Power.of(player.color());
            game.fire(l -> l.powerGained(player, power));
            game.log(player.name() + " gets a power: " + power.title());
        }
    }

    /** The shield holds until the player it belongs to plays again. */
    void turnStarts(Game game, Player player) {
        if (shielded != null && shielded.color() == player.color()) {
            Piece piece = shielded;
            shielded = null;
            game.fire(l -> l.shieldEnded(piece));
        }
    }

    /** All ways in which the current player can use the power now. */
    List<PowerUse> uses(Game game) {
        Player player = game.currentPlayer();
        if (stateOf(player.color()) != State.READY || !game.isStarted() || game.isPaused()) {
            return List.of();
        }
        boolean rolling = game.phase() == TurnPhase.ROLL;
        boolean choosing = game.phase() == TurnPhase.CHOOSE_MOVE;
        return switch (Power.of(player.color())) {
            case REBIRTH -> List.of();
            case SHIELD -> rolling || choosing ? on(Power.SHIELD, player.pieces().stream()
                    .filter(p -> !p.inCastle() && game.squareOf(p).isTrack()).toList()) : List.of();
            case TRICK -> choosing && !game.lastRollWasBonus() ? List.of(new PowerUse(Power.TRICK, null)) : List.of();
            case BITE -> rolling ? on(Power.BITE, prey(game, player)) : List.of();
        };
    }

    private static List<PowerUse> on(Power power, List<Piece> pieces) {
        return pieces.stream().map(p -> new PowerUse(power, p)).toList();
    }

    /** The opponents a few squares in front of any piece of this player. */
    private List<Piece> prey(Game game, Player player) {
        List<Square> way = game.board().route(player.color());
        List<Piece> prey = new ArrayList<>();
        for (Player other : game.players()) {
            for (Piece piece : other.pieces()) {
                if (game.teams().together(other.color(), player.color()) || piece.position() <= 0 || protects(piece)
                        || game.rules().shiftTarget(piece, back(piece)) == piece.position()) {
                    continue;
                }
                int at = way.indexOf(game.squareOf(piece));
                if (player.pieces().stream().anyMatch(p -> !p.inCastle() && at > p.position()
                        && at - p.position() <= BITE_REACH)) {
                    prey.add(piece);
                }
            }
        }
        return prey;
    }

    private static int back(Piece piece) {
        return half(piece.position()) - piece.position();
    }

    /** Uses the power of the current player; {@code use} is one of {@link #uses}. */
    void use(Game game, PowerUse use) {
        Player player = game.currentPlayer();
        states.put(player.color(), State.USED);
        game.fire(l -> l.powerUsed(player, use.power(), use.piece()));
        switch (use.power()) {
            case SHIELD -> {
                shielded = use.piece();
                game.log(player.name() + " puts a shield around " + use.piece());
            }
            case TRICK -> game.log(player.name() + " tricks the dice and rolls again");
            case BITE -> {
                game.log("The shark of " + player.name() + " bites " + use.piece());
                game.shift(use.piece(), back(use.piece()));
            }
            case REBIRTH -> throw new IllegalArgumentException("Rebirth comes by itself");
        }
    }

    /**
     * The phoenix saves a captured piece: it keeps half of its way instead of going to the castle.
     *
     * @return false if this player has no such power now, so the piece goes to the castle as always
     */
    boolean rebirth(Game game, Piece victim) {
        if (Power.of(victim.color()) != Power.REBIRTH || stateOf(victim.color()) != State.READY) {
            return false;
        }
        int from = victim.position();
        int to = half(from);
        List<Square> way = game.board().route(victim.color());
        while (to > 0 && game.isBlockedFor(way.get(to), victim.color())) {
            to--;
        }
        if (game.isBlockedFor(way.get(to), victim.color())) {
            return false;
        }
        states.put(victim.color(), State.USED);
        int place = to;
        victim.moveTo(place);
        Player owner = game.playerOf(victim.color());
        game.fire(l -> l.powerUsed(owner, Power.REBIRTH, victim));
        game.fire(l -> l.pieceMoved(victim, from, place));
        game.log(game.currentPlayer().name() + " captured " + victim + ", the phoenix saves it");
        return true;
    }

    // ------------------------------------------------------------------ saving

    /** For the saved game, or null in a game without powers. */
    SavedGame.Powers snapshot() {
        return areOn() ? new SavedGame.Powers(Map.copyOf(states), shielded == null ? -1 : shielded.number()) : null;
    }

    void fill(Game game, SavedGame.Powers saved) {
        if (!saved.states().keySet().equals(states.keySet())) {
            throw new IllegalArgumentException("The powers are mixed up");
        }
        states.putAll(saved.states());
        if (saved.shielded() >= 0) {
            shielded = game.playerOf(Power.SHIELD.color()).pieces().get(saved.shielded());
        }
    }
}
