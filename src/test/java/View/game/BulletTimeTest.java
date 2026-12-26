package View.game;

import Model.PlayerColor;
import View.ui.Settings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The first capture of a game, and only that one, is seen in slow motion. */
class BulletTimeTest {

    @AfterEach
    void backOn() {
        Settings.set(Settings.Flag.BULLET_TIME, true);
    }

    @Test
    void onlyTheFirstCaptureOfAGameIsSlow() {
        Set<PlayerColor> shown = EnumSet.noneOf(PlayerColor.class);
        assertTrue(CaptureCutIn.isSlow(shown));
        shown.add(PlayerColor.GREEN);
        assertFalse(CaptureCutIn.isSlow(shown));
    }

    @Test
    void theOptionTurnsItOff() {
        Settings.set(Settings.Flag.BULLET_TIME, false);
        assertFalse(CaptureCutIn.isSlow(EnumSet.noneOf(PlayerColor.class)));
    }

    @Test
    void everyPictureIsThereAndLiesInsideTheScene() {
        Rectangle scene = new Rectangle(0, 0, 1920, 620);
        for (int i = 0; i < BulletTime.PICTURES; i++) {
            BufferedImage back = BulletTime.picture("back-" + i + ".jpg", BufferedImage.TYPE_INT_RGB);
            assertEquals(scene.getSize(), new Rectangle(back.getWidth(), back.getHeight()).getSize());
            for (PlayerColor color : PlayerColor.values()) {
                String name = color.name().toLowerCase(Locale.ROOT) + "-" + i;
                assertTrue(scene.contains(BulletTime.placeOf("hit-" + name)), "hit-" + name);
                assertTrue(scene.contains(BulletTime.placeOf("whole-" + name)), "whole-" + name);
            }
        }
        assertNotNull(getClass().getResource("/sounds/cutin/slow.wav"));
    }

    @Test
    void theCameraStopsBeforeTheHit() {
        assertEquals(0, BulletTime.pictureAt(0));
        assertEquals(BulletTime.PICTURES - 1, BulletTime.pictureAt(BulletTime.SECONDS - 0.3), "everything stands still at the end");
        assertEquals(BulletTime.PICTURES - 1, BulletTime.pictureAt(BulletTime.SECONDS));
    }

    @Test
    void theLastPictureComesAlsoWhenTheOnesBeforeWereSkipped() throws InterruptedException {
        BulletTime moment = new BulletTime(PlayerColor.RED, PlayerColor.BLUE);
        long end = System.nanoTime() + 10_000_000_000L;
        Rectangle last = BulletTime.placeOf("hit-red-" + (BulletTime.PICTURES - 1));
        BulletTime.Shot shot = moment.at(BulletTime.SECONDS);
        while ((shot == null || shot.hit().x() != last.x) && System.nanoTime() < end) {
            Thread.sleep(5);
            shot = moment.at(BulletTime.SECONDS);
        }
        assertNotNull(shot);
        assertEquals(last.x, shot.hit().x());
        moment.close();
    }
}
