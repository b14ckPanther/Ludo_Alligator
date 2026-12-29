package Model;

import java.util.List;

/** Who plays the alligator in The Hunt, against the whole team. */
public record Alligator(String name, boolean computer) {
    public Alligator {
        name = PlayerName.clean(name);
        if (name.isEmpty() || name.length() > GameConfig.MAX_NAME_LENGTH) {
            name = "Alligator";
        }
    }

    /**
     * Checks the name that was typed for the alligator, like the names of the team it hunts.
     *
     * @throws SetupException without a seat, because the alligator has none
     */
    public static void check(String typed, List<GameConfig.Seat> team) {
        String name = PlayerName.clean(typed);
        String problem = name.isEmpty() ? "The alligator needs a name" : PlayerName.problem(name);
        if (problem == null && team.stream().anyMatch(s -> s.name().equalsIgnoreCase(name))) {
            problem = "Two players can't have the same name";
        }
        if (problem != null) {
            throw new SetupException(problem, SetupException.Field.NAME);
        }
    }
}
