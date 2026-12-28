package Model;

import java.util.Random;

/**
 * What can happen on a surprise square, with the odds from the brief
 * (P-SUR-1). The odds are kept only here (MNT-1) and add up to 100.
 */
public enum Surprise {
    TO_FINISH("Straight to the finish", "Your piece jumps to the finish.", 10),
    PUSH_BACK("Push an opponent back", "Pick an opponent's piece. The step die is rolled and it goes back half the roll.", 10),
    TO_CASTLE("Back to the castle", "Your piece goes back to its castle.", 10),
    BACK_THREE("Three squares back", "Your piece moves back 3 squares.", 30),
    LOSE_TURN("Lose a turn", "You miss your next turn.", 30),
    ULTRA_ROLL("UltraBoost roll", "Roll the step die and the UltraBoost die again right now.", 10);

    /** Squares the piece goes back on {@link #BACK_THREE}. */
    public static final int BACK_STEPS = 3;

    private final String title;
    private final String text;
    private final int percent;

    Surprise(String title, String text, int percent) {
        this.title = title;
        this.text = text;
        this.percent = percent;
    }

    public String title() {
        return title;
    }

    /** One sentence for the player: what happens now. */
    public String text() {
        return text;
    }

    /** Chance of this outcome in percent. */
    public int percent() {
        return percent;
    }

    /** Draws one outcome with the odds above. */
    public static Surprise draw(Random random) {
        Trace.here();
        int ticket = random.nextInt(100);
        for (Surprise surprise : values()) {
            ticket -= surprise.percent;
            if (ticket < 0) {
                return surprise;
            }
        }
        throw new IllegalStateException("The surprise odds must add up to 100");
    }
}
