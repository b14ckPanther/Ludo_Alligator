import Controller.AppController;
import View.MainFrame;
import View.ui.AutoGraphics;
import View.ui.FrameClock;
import View.ui.Settings;
import View.ui.Sfx;

import javax.swing.SwingUtilities;
import java.awt.Toolkit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Opens the real main menu in a 1920x1080 window and counts its frames, first with Quality High and
 * then with Auto. On a computer that is too slow for High, Auto has to notice it, and in both cases
 * the menu has to be smooth in the end. Run it without a graphics card to have a slow computer:
 *
 * <p>javac -cp Ludo_Alligator.jar -d classes MenuSpeedTest.java, then
 * java -Dludo.prefs=/ludo-speed-test -Dsound=off -Dsun.java2d.xrender=false
 * -cp Ludo_Alligator.jar:classes MenuSpeedTest
 */
public class MenuSpeedTest {
    /** Under this many frames a second the menu feels heavy. */
    private static final int SMOOTH = 45;
    private static final int SECONDS = 5;

    public static void main(String[] args) throws Exception {
        Settings.setWindow(Settings.Window.WINDOWED);
        Settings.setMotion(Settings.Motion.FULL);
        Settings.setGraphics(Settings.Graphics.HIGH);
        MainFrame[] frame = new MainFrame[1];
        AppController[] app = new AppController[1];
        SwingUtilities.invokeAndWait(() -> {
            Sfx.get().setEffectsOn(false);
            frame[0] = new MainFrame();
            app[0] = new AppController(frame[0]);
            app[0].showHome();
            frame[0].setVisible(true);
            frame[0].setBounds(0, 0, 1920, 1080);
        });
        Thread.sleep(4000);
        int high = frames();
        System.out.println("      Quality High: " + high + " frames a second");

        SwingUtilities.invokeAndWait(() -> {
            Settings.setGraphics(Settings.Graphics.AUTO);
            app[0].showHome(); // a fresh menu, so it doesn't rest yet
        });
        Thread.sleep(6000); // a second to warm up, then two slow rounds are enough
        int auto = frames();
        boolean light = AutoGraphics.light();
        System.out.println("      Quality Auto: " + auto + " frames a second, "
                + (light ? "the rooms stand still" : "everything moves"));
        if (high < SMOOTH && !light) {
            fail("High is too slow here and Auto did not notice it");
        }
        if (auto < SMOOTH) {
            fail("the menu has " + auto + " frames a second with Auto, at least " + SMOOTH + " are needed");
        }
        System.out.println("ALL CHECKS PASSED");
        System.exit(0);
    }

    /** The mean of some seconds. Every frame waits until it is really drawn. */
    private static int frames() throws Exception {
        AtomicInteger count = new AtomicInteger();
        FrameClock[] clock = new FrameClock[1];
        SwingUtilities.invokeAndWait(() -> {
            clock[0] = new FrameClock(() -> {
                Toolkit.getDefaultToolkit().sync();
                count.incrementAndGet();
            });
            clock[0].start();
        });
        long start = System.nanoTime();
        Thread.sleep(SECONDS * 1000L);
        int seen = count.get();
        double seconds = (System.nanoTime() - start) / 1e9;
        SwingUtilities.invokeAndWait(clock[0]::stop);
        return (int) Math.round(seen / seconds);
    }

    private static void fail(String what) {
        System.out.println("FAILED: " + what);
        System.exit(1);
    }
}
