package Model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Counts who wounds the alligator during a hunt. */
public final class Wounds implements HuntListener {
    private final Map<PlayerColor, Scar> scars = new EnumMap<>(PlayerColor.class);

    @Override
    public void wounded(Player player, int hits, int lifeLeft) {
        scars.merge(player.color(), new Scar(player.name(), player.color(), hits),
                (old, more) -> new Scar(old.name(), old.color(), old.hits() + more.hits()));
    }

    public List<Scar> scars() {
        return new ArrayList<>(scars.values());
    }

    /** The one it remembers best: the most hits. Not for an empty list. */
    public static Scar deepest(Collection<Scar> scars) {
        return scars.stream().max(Comparator.comparingInt(Scar::hits)).orElseThrow();
    }
}
