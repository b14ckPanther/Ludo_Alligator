package View.game;

import Model.PlayerColor;

import java.util.EnumSet;
import java.util.Set;

/**
 * Decides when a guardian comes. Every color sees its guardian once in a game, on a six, but after any scene the
 * game is played for a few turns before a guardian may stop it. A guardian that had to wait comes the next time.
 */
final class GuardianWatch {
    /** How many turns have to begin after a scene before a guardian comes. */
    static final int WAIT = 3;

    private final Set<PlayerColor> came = EnumSet.noneOf(PlayerColor.class);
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
        return turns >= WAIT && came.add(color);
    }

    /** No guardian comes in this game any more. */
    void silence() {
        came.addAll(EnumSet.allOf(PlayerColor.class));
    }
}
