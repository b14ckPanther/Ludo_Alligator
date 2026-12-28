package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A player in the game: name, color and the pieces that start in the castle: four, or two in Blitz. */
public final class Player {
    public static final int PIECES = 4;
    public static final int BLITZ_PIECES = 2;

    private final String name;
    private final PlayerColor color;
    private final List<Piece> pieces = new ArrayList<>();
    private final boolean computer;
    private final BotStyle style;
    private int rank;
    private boolean skipNextTurn;

    public Player(String name, PlayerColor color) {
        this(name, color, false);
    }

    public Player(String name, PlayerColor color, boolean computer) {
        this(name, color, computer, BotStyle.NORMAL);
    }

    public Player(String name, PlayerColor color, boolean computer, BotStyle style) {
        this(name, color, computer, style, PIECES);
    }

    Player(String name, PlayerColor color, boolean computer, BotStyle style, int count) {
        this.style = style;
        this.name = name;
        this.color = color;
        this.computer = computer;
        for (int i = 0; i < count; i++) {
            pieces.add(new Piece(color, i));
        }
    }

    public String name() {
        return name;
    }

    public PlayerColor color() {
        return color;
    }

    public List<Piece> pieces() {
        return Collections.unmodifiableList(pieces);
    }

    /** Finishing place (1 = first), or 0 while the player is still playing. */
    public int rank() {
        return rank;
    }

    void setRank(int rank) {
        this.rank = rank;
    }

    /** True if the computer plays this player (DB-2). */
    public boolean isComputer() {
        return computer;
    }

    /** How the computer plays this player; a person has no character. */
    public BotStyle style() {
        return style;
    }

    public boolean hasFinished() {
        return rank > 0;
    }

    /** True if the player lost the next turn to a surprise (P-SUR-1 e). */
    public boolean skipsTurn() {
        return skipNextTurn;
    }

    void loseNextTurn() {
        skipNextTurn = true;
    }

    void turnSkipped() {
        skipNextTurn = false;
    }

    @Override
    public String toString() {
        return name + " (" + color.displayName() + ")";
    }
}
