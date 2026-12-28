package Model;

/** Who plays the alligator in The Hunt, against the whole team. */
public record Alligator(String name, boolean computer) {
    public Alligator {
        name = name == null ? "" : name.strip();
        if (name.isEmpty() || name.length() > GameConfig.MAX_NAME_LENGTH) {
            name = "Alligator";
        }
    }
}
