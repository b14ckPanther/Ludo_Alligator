package Model;

/** The character of a computer player. It decides which move it likes best and how much it knows. */
public enum BotStyle {
    /** The computer as it always was. */
    NORMAL("Normal", "Plays a bit of everything", new NormalStrategy()),
    ATTACKER("The attacker", "Captures whenever it can, even in danger", new AttackerStrategy()),
    CAREFUL("The careful one", "Goes to safe squares and away from danger", new CarefulStrategy()),
    RUNNER("The runner", "Runs home with the piece in front", new RunnerStrategy()),
    CLEVER("The clever one", "Thinks one turn ahead and knows more answers", new CleverStrategy());

    private final String displayName;
    private final String description;
    private final MoveStrategy strategy;

    BotStyle(String displayName, String description, MoveStrategy strategy) {
        this.displayName = displayName;
        this.description = description;
        this.strategy = strategy;
    }

    public String displayName() {
        return displayName;
    }

    /** One short line for the setup screen. */
    public String description() {
        return description;
    }

    MoveStrategy strategy() {
        return strategy;
    }

    /** The next character in the list, and after the last one the first again. */
    public BotStyle next(int by) {
        return values()[Math.floorMod(ordinal() + by, values().length)];
    }
}
