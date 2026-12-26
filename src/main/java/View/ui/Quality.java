package View.ui;

/**
 * What the Graphics option means for the screens. With Low quality the
 * expensive extras are left out: the moving room and backdrop, fireflies,
 * the frosted glass, the demo board on Home, sparks and confetti; and long
 * animations are made shorter. Every screen asks here instead of reading
 * the option itself.
 *
 * <p>When Auto finds that the computer is slow, only the big backgrounds stand still
 * ({@link #roomsStill()}). The scenes, the films and everything that belongs to the game stay.
 */
public final class Quality {
    /** The longest animation in Low quality, in milliseconds. */
    static final int LOW_LONGEST = 200;
    /** The longest animation with reduced motion, in milliseconds. */
    static final int REDUCED_LONGEST = 60;

    private Quality() { }

    /** True when the player chose Low graphics. */
    public static boolean low() {
        return Settings.graphics() == Settings.Graphics.LOW;
    }

    /** True when the background should stand still: Low graphics or reduced motion. */
    public static boolean still() {
        return low() || Anim.reducedMotion();
    }

    /**
     * True when the big pictures behind everything should stand still: the gate, the rooms and the
     * lights of the board. They fill the window, so moving them costs more than all the rest.
     */
    public static boolean roomsStill() {
        return still() || AutoGraphics.light();
    }

    /** Frosted glass (a blurred picture behind a card) is only drawn in High quality. */
    public static boolean glass() {
        return !low();
    }

    /** Sparks, confetti, glows that move: only in High quality and with full motion. */
    public static boolean particles() {
        return !still();
    }

    /** The anime scenes and films: they need everything {@link #particles()} needs, and can be turned off. */
    public static boolean scenes() {
        return particles() && Settings.on(Settings.Flag.SCENES);
    }

    /** How long an animation of {@code millis} really runs with the current options. */
    public static int duration(int millis) {
        return duration(millis, low(), Anim.reducedMotion());
    }

    static int duration(int millis, boolean low, boolean reduced) {
        if (reduced) return Math.min(millis, REDUCED_LONGEST);
        if (low) return Math.min(millis, LOW_LONGEST);
        return millis;
    }
}
