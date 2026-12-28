package Model;

import java.util.List;

/**
 * Two against two: the players who sit opposite each other are partners, so Red plays with Yellow and Green with Blue.
 * It is an extra. In a normal game everybody plays alone, and then {@link #together} is only true for one color with
 * itself.
 */
public final class Teams {
    /** How many players a game with teams has. */
    public static final int PLAYERS = 4;

    private final boolean on;

    Teams(boolean on) {
        this.on = on;
    }

    public boolean areOn() {
        return on;
    }

    /** The color on the other side of the board. */
    public static PlayerColor opposite(PlayerColor color) {
        PlayerColor[] all = PlayerColor.values();
        return all[(color.ordinal() + all.length / 2) % all.length];
    }

    /** True if pieces of these two colors never hurt each other. */
    public boolean together(PlayerColor one, PlayerColor other) {
        return one == other || on && opposite(one) == other;
    }

    /** The partner of this player, or null in a normal game. */
    public Player partnerOf(Player player, List<Player> players) {
        return on ? players.stream().filter(p -> p.color() == opposite(player.color())).findFirst().orElseThrow() : null;
    }
}
