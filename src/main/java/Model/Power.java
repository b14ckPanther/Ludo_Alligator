package Model;

/** What the guardian of a color gives its player: one power, once in a game. */
public enum Power {
    REBIRTH(PlayerColor.RED, "Rebirth", "When your piece is captured, it loses only half of its way"),
    SHIELD(PlayerColor.GREEN, "Shield", "Choose one of your pieces: nobody can capture it until your next turn"),
    TRICK(PlayerColor.YELLOW, "Trick", "Roll the dice again if you don't like the number"),
    BITE(PlayerColor.BLUE, "Bite", "Choose a piece up to 6 squares in front of you: it loses half of its way");

    private final PlayerColor color;
    private final String title;
    private final String text;

    Power(PlayerColor color, String title, String text) {
        this.color = color;
        this.title = title;
        this.text = text;
    }

    public PlayerColor color() {
        return color;
    }

    public String title() {
        return title;
    }

    /** One sentence for the player. */
    public String text() {
        return text;
    }

    public static Power of(PlayerColor color) {
        for (Power power : values()) {
            if (power.color == color) {
                return power;
            }
        }
        throw new IllegalArgumentException("No power for " + color);
    }
}
