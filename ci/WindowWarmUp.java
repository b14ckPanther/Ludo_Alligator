import java.awt.Desktop;
import java.awt.Taskbar;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * Opens a small empty window before the checks on Linux. The first window on a new computer waits until the system
 * has read its window libraries from the disk, and that can take longer than the whole start of the game.
 */
public class WindowWarmUp {
    public static void main(String[] args) throws Exception {
        long start = System.nanoTime();
        SwingUtilities.invokeAndWait(() -> {
            // the game asks for these two as well, and they load the biggest library
            Desktop.isDesktopSupported();
            Taskbar.isTaskbarSupported();
            JFrame frame = new JFrame("Warm-up");
            frame.setSize(200, 100);
            frame.setVisible(true);
        });
        SwingUtilities.invokeAndWait(() -> { });
        System.out.println("The first window took " + (System.nanoTime() - start) / 1_000_000 + " ms");
        System.exit(0);
    }
}
