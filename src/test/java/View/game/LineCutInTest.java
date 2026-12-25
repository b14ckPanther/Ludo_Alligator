package View.game;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Every player has a voice for every line, and the game always goes on after it. */
class LineCutInTest {
    @Test
    void everyPlayerHasAVoiceForEveryLine() {
        assertEquals(PlayerColor.values().length * LineCutIn.Line.values().length, LineCutIn.clips().size());
        for (String clip : LineCutIn.clips()) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }

    @Test
    void skippingGoesOnWithTheGameOnce() {
        for (LineCutIn.Line line : LineCutIn.Line.values()) {
            LineCutIn scene = new LineCutIn();
            AtomicInteger next = new AtomicInteger();
            scene.setSize(640, 400);
            scene.play(PlayerColor.GREEN, line, next::incrementAndGet);
            Graphics2D g = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB).createGraphics();
            scene.paint(g);
            g.dispose();
            scene.skip();
            scene.skip();
            assertFalse(scene.isOpen());
            assertEquals(1, next.get(), line.name());
        }
    }

    @Test
    void leavingTheGameForgetsWhatComesNext() {
        LineCutIn scene = new LineCutIn();
        AtomicInteger next = new AtomicInteger();
        scene.play(PlayerColor.BLUE, LineCutIn.Line.SIX, next::incrementAndGet);
        boolean played = scene.isOpen();
        scene.close();
        scene.skip();
        assertEquals(played ? 0 : 1, next.get()); // without effects there is no scene and the game goes on at once
    }

    @Test
    void theTurnLineIsSaidOncePerGame() {
        Set<LineCutIn.Line> said = EnumSet.noneOf(LineCutIn.Line.class);
        List<LineCutIn.Line> heard = new ArrayList<>();
        boolean[] computers = {false, true, false, false};
        for (int turn = 0; turn < 40; turn++) {
            LineCutIn.Line line = LineCutIn.atTurn(said, computers[turn % 4]);
            if (line != null) {
                said.add(line);
                heard.add(line);
                assertFalse(line == LineCutIn.Line.TURN && computers[turn % 4], "a computer doesn't say it");
            }
        }
        assertEquals(List.of(LineCutIn.Line.OPENING, LineCutIn.Line.TURN), heard);
    }

    @Test
    void theSixLineIsSaidOncePerGame() {
        Set<LineCutIn.Line> said = EnumSet.noneOf(LineCutIn.Line.class);
        assertFalse(LineCutIn.atRoll(said, false, false), "not a six");
        assertFalse(LineCutIn.atRoll(said, true, true), "a silent computer doesn't use it up");
        int heard = 0;
        for (int roll = 0; roll < 60; roll++) {
            if (LineCutIn.atRoll(said, roll % 6 == 5, false)) {
                said.add(LineCutIn.Line.SIX);
                heard++;
            }
        }
        assertEquals(1, heard);
    }
}
