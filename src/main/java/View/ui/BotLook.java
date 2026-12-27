package View.ui;

import Model.BotStyle;
import View.ui.Icons.Icon;

import java.awt.Color;

/** The sign and the color of every computer character. */
public final class BotLook {
    private BotLook() { }

    public static Icon icon(BotStyle style) {
        return switch (style) {
            case NORMAL -> Icon.BOT;
            case ATTACKER -> Icon.BLADES;
            case CAREFUL -> Icon.GUARD;
            case RUNNER -> Icon.RUN;
            case CLEVER -> Icon.EYE;
        };
    }

    public static Color color(BotStyle style) {
        return switch (style) {
            case NORMAL -> new Color(0xCDBFA8);
            case ATTACKER -> new Color(0xF07A6C);
            case CAREFUL -> new Color(0x7CC4B6);
            case RUNNER -> new Color(0xE9B44C);
            case CLEVER -> new Color(0xB9A2E8);
        };
    }
}
