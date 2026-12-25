package View.game;

import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Any player can capture any other one, and the game always goes on after the scene. */
class CaptureCutInTest {

    @Test
    void everyPairHasFacesAndEverySoundIsThere() {
        for (PlayerColor color : PlayerColor.values()) {
            assertNotNull(CaptureCutIn.face(color, "attack"));
            assertNotNull(CaptureCutIn.face(color, "shock"));
            String name = color.name().toLowerCase(Locale.ROOT);
            assertNotNull(CaptureCutIn.smashPicture("hit-" + name));
            assertNotNull(CaptureCutIn.smashPicture("whole-" + name));
            for (int i = 0; i < 14; i++) {
                assertNotNull(CaptureCutIn.smashPicture("break-" + name + "-" + i));
            }
        }
        for (String clip : CaptureCutIn.clips()) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }

    @Test
    void everyBreakingPieceLiesInsideTheScene() {
        for (PlayerColor color : PlayerColor.values()) {
            String name = color.name().toLowerCase(Locale.ROOT);
            assertInside("hit-" + name);
            assertInside("whole-" + name);
            for (int i = 0; i < 14; i++) {
                assertInside("break-" + name + "-" + i);
            }
        }
    }

    private static void assertInside(String name) {
        Rectangle place = CaptureCutIn.smashPlace(name);
        assertTrue(new Rectangle(0, 0, 1920, 620).contains(place), name + " lies at " + place);
    }

    @Test
    void skippingGoesOnWithTheGameOnce() {
        CaptureCutIn scene = new CaptureCutIn();
        AtomicInteger next = new AtomicInteger();
        scene.setSize(640, 400);
        scene.play(PlayerColor.RED, PlayerColor.BLUE, next::incrementAndGet);
        assertTrue(scene.isOpen());
        Graphics2D g = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB).createGraphics();
        scene.paint(g);
        g.dispose();
        scene.skip();
        scene.skip();
        assertFalse(scene.isOpen());
        assertEquals(1, next.get());
    }

    @Test
    void leavingTheGameForgetsWhatComesNext() {
        CaptureCutIn scene = new CaptureCutIn();
        AtomicInteger next = new AtomicInteger();
        scene.play(PlayerColor.GREEN, PlayerColor.YELLOW, next::incrementAndGet);
        scene.close();
        assertFalse(scene.isOpen());
        assertEquals(0, next.get());
    }

    @Test
    void aGameThatIsLeftLeavesTheNextOneAlone() {
        int first = CaptureCutIn.prepare(List.of());
        int next = CaptureCutIn.prepare(List.of());
        BufferedImage face = CaptureCutIn.face(PlayerColor.RED, "attack");
        CaptureCutIn.letGo(first);
        assertSame(face, CaptureCutIn.face(PlayerColor.RED, "attack"));
        CaptureCutIn.letGo(next);
        assertNotSame(face, CaptureCutIn.face(PlayerColor.RED, "attack"));
    }

    @Test
    void atMostThreeCapturesOfAGameHaveTheScene() {
        Set<PlayerColor> shown = EnumSet.noneOf(PlayerColor.class);
        List<PlayerColor> seen = new ArrayList<>();
        for (int capture = 0; capture < 40; capture++) {
            PlayerColor attacker = PlayerColor.values()[capture / 2 % 4]; // everyone captures twice in a row
            if (CaptureCutIn.hasScene(shown, attacker)) {
                shown.add(attacker);
                seen.add(attacker);
            }
        }
        assertEquals(List.of(PlayerColor.values()).subList(0, 3), seen, "three scenes, each with another player");
    }
}
