package View.game;

import Model.PlayerColor;

import java.util.EnumSet;
import java.util.Set;

/**
 * Decides when a guardian comes. Every color has two chances in a game, a six and a safe square, but after any scene
 * the game is played for a few turns before a guardian may stop it. A guardian that had to wait comes the next time.
 */
final class GuardianWatch {
    /** How many turns have to begin after a scene before a guardian comes. */
    static final int WAIT = 3;

    private final Set<PlayerColor> six = EnumSet.noneOf(PlayerColor.class);
    private final Set<PlayerColor> safe = EnumSet.noneOf(PlayerColor.class);
    private int turns = WAIT;

    void turnStarted() {
        turns++;
    }

    /** Something stopped the game: a line, a capture, a film or a guardian. */
    void sceneShown() {
        turns = 0;
    }

    /** True when the guardian comes for this six. */
    boolean comesForSix(PlayerColor color) {
        return turns >= WAIT && six.add(color);
    }

    /** True when the guardian comes for a moment to this safe square. */
    boolean comesForSafe(PlayerColor color) {
        return turns >= WAIT && safe.add(color);
    }

    /** No guardian comes in this game any more. */
    void silence() {
        six.addAll(EnumSet.allOf(PlayerColor.class));
        safe.addAll(six);
    }
}
