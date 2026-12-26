package Model;

/** What the alligator keeps from its last hunt: who wounded it, and how many hits that were. */
public record Scar(String name, PlayerColor color, int hits) {
    public Scar {
        if (name == null || name.isBlank() || color == null || hits < 1) {
            throw new IllegalArgumentException("A scar needs a player and at least one hit");
        }
    }
}
