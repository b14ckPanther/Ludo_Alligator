package View.screens;

import View.ui.Words;
import Model.PlayerColor;
import View.ui.Icons.Icon;
import View.ui.Theme;

import java.awt.Color;
import java.util.List;

/**
 * The chapters of the guide for new players (US-16, USE-1), in the order they
 * are read. Every chapter has a headline, one sentence under it and three
 * short steps, so nobody has to read a long paragraph. The rules are the
 * same ones the game plays by.
 */
enum GuideChapter {
    GOAL("The goal", "Goal", "All four home",
            "Take your four pieces round the board and into the middle before anyone else.",
            Theme.GOLD, Icon.CROWN,
            new Step("Start in your castle", "Each player has four pieces waiting in a castle of their color."),
            new Step("Go round the board", "Follow the track, then turn into the home column of your color."),
            new Step("Reach the middle", "The first player with all four pieces in the middle wins. "
                    + "The others play on for the next places.")),

    TURN("Your turn", "Your turn", "Roll, pick, move",
            "A turn is one roll and one move. A six gives you more.",
            Theme.player(PlayerColor.RED), Icon.DICE,
            new Step("Roll the dice", "Press Roll the dice, or Space."),
            new Step("Pick a piece", "Pieces that can move glow. Hover one to see where it lands, then click it."),
            new Step("A six is special", "It brings a piece out of the castle and gives another roll. "
                    + "A third six in a row is cancelled.")),

    CAPTURE("Capture and safe squares", "Capture", "Send them back",
            "Landing on an opponent is how you slow the others down.",
            Theme.player(PlayerColor.BLUE), Icon.STAR,
            new Step("Capture", "End your move on a single opponent piece and it goes back to its castle."),
            new Step("Safe squares", "Nothing is captured on a start (#) square, on a star or in a home column."),
            new Step("Stand together", "On a safe square, pieces of different colors simply share it.")),

    BLOCK("Double Blocks", "Blocks", "Two make a wall",
            "Keep two of your pieces together and the others have to wait.",
            Theme.player(PlayerColor.GREEN), Icon.LOCK,
            new Step("Build it", "Two of your pieces on one square make a Double Block."),
            new Step("No way through", "Other players can't land on it and can't pass it."),
            new Step("Stop right before", "If that was their only move, their piece stops on the square before the block.")),

    LEVELS("The levels", "Levels", "Three levels",
            "With a second die you move step x (second die - 1), so a 1 on it means no move. "
                    + "In the home column only the step die counts.",
            new Color(0x38C6B4), Icon.FLAG,
            new Step("Easy", "The classic board and one die."),
            new Step("Medium", "An outer ring and a Boost die (1-3)."),
            new Step("Hard", "Two outer rings and an UltraBoost die (1-6).")),

    QUESTIONS("Question squares", "Questions", "Answer to move",
            "On Medium and Hard, a question opens when you land on a ? square.",
            Theme.LEVEL_MEDIUM, Icon.QUESTION,
            new Step("Three colors", "Green is an easy question, yellow a medium one and red a hard one."),
            new Step("45 seconds", "Pick one of the four answers before the time runs out."),
            new Step("Right or wrong", "A right answer moves you 1, 2 or 3 squares forward, by level. "
                    + "A wrong one moves you the same back.")),

    SURPRISES("Surprise squares", "Surprises", "Turn the card",
            "On Medium and Hard, a card turns over when you land on a gift square.",
            new Color(0x8B5CF6), Icon.GIFT,
            new Step("Land on a gift", "One of six cards is drawn. Some are more likely than others."),
            new Step("Good luck", "Straight to the finish, push an opponent back, or an extra UltraBoost roll."),
            new Step("Bad luck", "Back to the castle, 3 squares back, or lose your next turn.")),

    HELP("Help while playing", "Help", "Help is close",
            "You don't have to remember all of this. The game explains itself while you play.",
            new Color(0xFF8A4C), Icon.SEARCH,
            new Step("Hover a square", "A small tip says what the square does."),
            new Step("Board key", "The Board key button lists every kind of square."),
            new Step("Pause", "Esc or the pause button stops the game and the clock."));

    /** One short step: a few words in bold and a sentence. */
    record Step(String title, String text) { }

    private final String title;
    private final String shortTitle;
    private final String headline;
    private final String lead;
    private final Color accent;
    private final Icon icon;
    private final List<Step> steps;

    GuideChapter(String title, String shortTitle, String headline, String lead, Color accent, Icon icon, Step... steps) {
        this.title = title;
        this.shortTitle = shortTitle;
        this.headline = headline;
        this.lead = lead;
        this.accent = accent;
        this.icon = icon;
        this.steps = List.of(steps);
    }

    /** The name of the chapter, as in the old guide: "Capture and safe squares". */
    String title() {
        return title;
    }

    /** One or two words for the small label under the chapter's square. */
    String shortTitle() {
        return shortTitle;
    }

    /** The big line of the chapter. */
    String headline() {
        return headline;
    }

    String lead() {
        return lead;
    }

    /** The chapter's own color, used for its number, its steps and the light behind its picture. */
    Color accent() {
        return accent;
    }

    Icon icon() {
        return icon;
    }

    List<Step> steps() {
        return steps;
    }

    /** Chapter number for the player, from 1. */
    int number() {
        return ordinal() + 1;
    }

    /** Everything the chapter says as one text, for screen readers. */
    String spoken() {
        StringBuilder all = new StringBuilder(Words.say(headline)).append(". ").append(Words.say(lead));
        for (Step step : steps) {
            all.append(' ').append(Words.say(step.title())).append(": ").append(Words.say(step.text()));
        }
        return all.toString();
    }
}
