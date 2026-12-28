package View.game;

import Model.Trace;
import Model.Trace.Call;
import Model.Trace.Part;
import Model.Trace.Step;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The X-ray shows the calls in their order, one after the other, and lets go of everything when it ends. */
class XrayTest {
    private static final Call PICK = new Call(Part.CONTROLLER, "GameController", "pick");
    private static final Call PLAY = new Call(Part.MODEL, "Game", "play");
    private final Xray xray = new Xray(() -> { });

    @AfterEach
    void nobodyWatches() {
        Trace.watch(null);
    }

    private static Step step(Part part, String type, String method, boolean event, Call... callers) {
        return new Step(new Call(part, type, method), List.of(callers), event, false);
    }

    private void move() {
        xray.turn(true);
        xray.begins();
        xray.ran(new Step(PICK, List.of(), false, false));
        xray.ran(step(Part.MODEL, "Piece", "moveTo", false, PLAY, PICK));
        xray.ran(step(Part.VIEW, "GameScreen", "pieceMoved", true, PLAY, PICK));
    }

    private List<String> texts() {
        return xray.rows().stream().map(Xray.Row::text).toList();
    }

    @Test
    void theCallerThatHasNoLineOfItsOwnComesBeforeTheOneItCalled() {
        move();
        xray.update(5);
        assertEquals(List.of("GameController.pick", "Game.play", "Piece.moveTo", "GameScreen.pieceMoved"), texts());
        assertTrue(xray.rows().get(3).event());
        assertFalse(xray.rows().get(1).event());
    }

    @Test
    void theClassesComeOneAfterTheOther() {
        move();
        assertEquals(0, texts().size());
        xray.update(0.2);
        assertEquals(1, texts().size());
        xray.update(0.2);
        assertEquals(2, texts().size());
    }

    @Test
    void theSameCallIsShownOnce() {
        move();
        xray.ran(step(Part.MODEL, "Piece", "moveTo", false, PLAY, PICK));
        xray.update(5);
        assertEquals(4, texts().size());
    }

    @Test
    void theNextActionStartsANewList() {
        move();
        xray.update(5);
        xray.begins();
        assertEquals(List.of(), texts());
    }

    @Test
    void theTitleSaysWhatHappened() {
        move();
        assertEquals("X-ray: a move", xray.title());
        xray.ran(step(Part.VIEW, "GameScreen", "captured", true, PLAY, PICK));
        assertEquals("X-ray: a capture", xray.title());
        xray.begins();
        xray.ran(step(Part.CONTROLLER, "GameController", "rollOrChoose", false));
        assertEquals("X-ray: the computer's turn", xray.title());
    }

    @Test
    void itIsGlassOnlyAfterTheLineWentOverTheBoard() {
        xray.turn(true);
        assertSame(xray, Trace.watcher());
        assertFalse(xray.isSeen());
        xray.update(0.4);
        assertTrue(xray.isSeen() && xray.isBusy() && !xray.isWhole());
        assertTrue(xray.half(1000, 800, true).contains(1, 400) != xray.half(1000, 800, false).contains(1, 400));
        xray.update(1);
        assertTrue(xray.isWhole());
        xray.turn(false);
        assertNull(Trace.watcher());
        xray.update(1.5);
        assertFalse(xray.isSeen() || xray.isBusy());
    }

    @Test
    void leavingTheGameEndsItAtOnce() {
        xray.turn(true);
        xray.update(2);
        xray.close();
        assertNull(Trace.watcher());
        assertFalse(xray.isOn() || xray.isSeen());
    }

    @Test
    void glassIsBrightOnlyAtTheEdgesAndClearWhereThePictureWasClear() {
        BufferedImage piece = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
        for (int y = 10; y < 30; y++) {
            for (int x = 10; x < 30; x++) {
                piece.setRGB(x, y, 0xFFB0B0B0);
            }
        }
        BufferedImage glass = GlassLook.piece(piece);
        assertEquals(0, glass.getRGB(2, 2) >>> 24);
        assertTrue((glass.getRGB(10, 20) >> 16 & 255) > (glass.getRGB(20, 20) >> 16 & 255) + 60);
    }

    @Test
    void theGlassOfTheRoomIsGoneWhereTheSidePanelBegins() {
        BufferedImage room = new BufferedImage(100, 60, BufferedImage.TYPE_INT_RGB);
        BufferedImage glass = GlassLook.room(room, new Polygon(new int[]{10, 60, 60, 10}, new int[]{10, 10, 50, 50}, 4), 70, 90);
        assertEquals(255, glass.getRGB(30, 30) >>> 24);
        assertEquals(0, glass.getRGB(95, 30) >>> 24);
    }
}
