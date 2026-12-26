package View.game;

import View.ui.Settings;
import View.ui.Theme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Canvas;
import java.awt.FontMetrics;
import java.util.List;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The tips for somebody who plays for the first time. */
class TipCardTest {
    private static final String NODE = "/ludo-alligator-tests/tips";
    private String before;
    private TipCard card;

    @BeforeEach
    void freshPlace() throws Exception {
        System.setProperty("java.awt.headless", "true");
        before = System.getProperty("ludo.prefs");
        System.setProperty("ludo.prefs", NODE);
        Preferences.userRoot().node(NODE).clear();
        Settings.set(Settings.Flag.TIPS, true);
        card = new TipCard();
        card.setSize(1280, 800);
    }

    @AfterEach
    void cleanUp() throws Exception {
        card.close();
        Settings.set(Settings.Flag.TIPS, true);
        Preferences.userRoot().node(NODE).removeNode();
        if (before == null) {
            System.clearProperty("ludo.prefs");
        } else {
            System.setProperty("ludo.prefs", before);
        }
    }

    @Test
    void eachTipIsShownOnce() {
        card.first(TipCard.Tip.ROLL);
        assertEquals(TipCard.Tip.ROLL, card.shown());
        card.close();
        card.first(TipCard.Tip.ROLL);
        assertNull(card.shown());
        card.first(TipCard.Tip.MOVE);
        assertEquals(TipCard.Tip.MOVE, card.shown());
    }

    @Test
    void noTipsWhenTheyAreOffAndNoneIsUsedUp() {
        Settings.set(Settings.Flag.TIPS, false);
        card.first(TipCard.Tip.ROLL);
        assertNull(card.shown());
        Settings.set(Settings.Flag.TIPS, true);
        card.first(null);
        assertNull(card.shown());
        card.first(TipCard.Tip.ROLL);
        assertEquals(TipCard.Tip.ROLL, card.shown());
    }

    @Test
    void theyCanBeSeenAgain() {
        card.first(TipCard.Tip.QUESTION);
        card.close();
        Settings.forgetTips(TipCard.names());
        card.first(TipCard.Tip.QUESTION);
        assertEquals(TipCard.Tip.QUESTION, card.shown());
    }

    /** The board under a tip can still be clicked; only the cross belongs to the tip. */
    @Test
    void itIsNeverInTheWayOfTheMouse() {
        card.first(TipCard.Tip.MOVE);
        int mine = 0;
        for (int x = 0; x < 1280; x += 4) {
            for (int y = 0; y < 800; y += 4) {
                mine += card.contains(x, y) ? 1 : 0;
            }
        }
        assertTrue(mine > 60 && mine <= 144, "a small square: " + mine);
    }

    @Test
    void longTipsAreWrappedAndLoseNoWord() {
        FontMetrics fm = new Canvas().getFontMetrics(Theme.ui(600, 15f));
        for (TipCard.Tip tip : TipCard.Tip.values()) {
            List<String> lines = TipCard.wrap(tip.text(), fm, 300);
            assertEquals(tip.text(), String.join(" ", lines));
            assertFalse(lines.stream().anyMatch(line -> fm.stringWidth(line) > 300), tip.name());
        }
    }
}
