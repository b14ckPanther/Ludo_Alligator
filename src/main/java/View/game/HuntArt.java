package View.game;

import java.awt.image.BufferedImage;

/** The pictures of The Hunt. They are read when a hunt opens and are not kept after it. */
public final class HuntArt {
    private HuntArt() {
    }

    /** The painted alligator of the setup screen, from above, its nose to the right. */
    public static BufferedImage alligator() {
        return DamascusArt.read("hunt/alligator.png");
    }

    /** The ending that only a perfect hunt shows. */
    static BufferedImage secretEnding() {
        return DamascusArt.read("hunt/ending.jpg");
    }
}
