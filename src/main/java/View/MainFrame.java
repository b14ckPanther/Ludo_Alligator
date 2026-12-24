package View;

import Model.PlayerColor;
import View.ui.Anim;
import View.ui.Backdrop;
import View.ui.GlowAtlas;
import View.ui.LeaveDialog;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Theme;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * The only window of the game. Screens are swapped inside it with
 * {@link #showScreen(Screen)}. The camera walks out of the old screen
 * and through the light of the gate into the new one, and the animated background stays behind all of them.
 */
public final class MainFrame extends JFrame {
    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");
    private static final BufferedImage GATE_LIGHT = GlowAtlas.soft(0xFFC46A);
    private final Stage stage = new Stage();
    private final LeaveDialog leaveDialog = new LeaveDialog();
    private Screen current;
    /** What Leave does; the game sets it to close everything. */
    private Runnable exitAction = this::dispose;
    /** True while the window covers the whole screen. */
    private boolean fullscreen;
    /** Where the window was before it went fullscreen, to put it back there. */
    private Rectangle windowedBounds;

    public MainFrame() {
        super("Ludo - Alligator");
        // the close button asks first ("Leave Ludo?"); dispose() still closes it at once
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                requestExit();
            }

            @Override
            public void windowOpened(WindowEvent e) {
                if (fullscreen) {
                    coverScreen();
                }
            }
        });
        setMinimumSize(new Dimension(1120, 700));
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1400, screen.width - 80), Math.min(900, screen.height - 80));
        setLocationRelativeTo(null);
        windowedBounds = getBounds();
        setGlassPane(leaveDialog);

        // on macOS the content goes under a transparent title bar
        JRootPane root = getRootPane();
        root.putClientProperty("apple.awt.fullWindowContent", true);
        root.putClientProperty("apple.awt.transparentTitleBar", true);
        root.putClientProperty("apple.awt.windowTitleVisible", false);
        setContentPane(stage);

        List<Image> icons = List.of(AppIcon.render(16), AppIcon.render(32), AppIcon.render(48), AppIcon.render(64),
                AppIcon.render(128), AppIcon.render(256), AppIcon.render(512));
        setIconImages(icons);
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(AppIcon.render(512));
            }
        } catch (UnsupportedOperationException | SecurityException e) {
            // no dock / taskbar icon on this system
        }
        stage.backdrop.start();

        // F11 (and Control-Command-F on macOS) switches between fullscreen and a window
        JComponent keys = getRootPane();
        keys.registerKeyboardAction(e -> toggleFullscreen(), KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        if (MAC) {
            keys.registerKeyboardAction(e -> toggleFullscreen(), KeyStroke.getKeyStroke(KeyEvent.VK_F,
                    InputEvent.META_DOWN_MASK | InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        }
        // Cmd+Q on macOS asks too
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
                Desktop.getDesktop().setQuitHandler((e, response) -> {
                    response.cancelQuit();
                    SwingUtilities.invokeLater(this::requestExit);
                });
            }
        } catch (UnsupportedOperationException | SecurityException e) {
            // no quit menu on this system
        }

        Settings.onChange(() -> SwingUtilities.invokeLater(this::followSettings));
        setFullscreen(Settings.window() == Settings.Window.FULLSCREEN);
    }

    /** Gives the keyboard back to the screen shown, e.g. after the intro had it. */
    public void focusScreen() {
        if (current != null) {
            current.requestFocusInWindow();
        }
    }

    /** What happens when the player picks Leave (or closes without being asked). */
    public void setExitAction(Runnable action) {
        exitAction = action;
    }

    /**
     * The player wants to close the game: from Exit on Home, the close button
     * or Cmd+Q. Asks "Leave Ludo?" first, unless started with -Dconfirm.exit=false.
     */
    public void requestExit() {
        if (!LeaveDialog.asks()) {
            exitAction.run();
            return;
        }
        if (!leaveDialog.isOpen()) {
            leaveDialog.open(current == null ? null : current.leaveWarning(), exitAction);
        }
    }

    /** The question asked before the game closes (for tests and screenshots). */
    public LeaveDialog leaveDialog() {
        return leaveDialog;
    }

    public boolean isFullscreen() {
        return fullscreen;
    }

    private void toggleFullscreen() {
        Settings.setWindow(fullscreen ? Settings.Window.WINDOWED : Settings.Window.FULLSCREEN);
    }

    /** An option changed: the window, the background and the screen follow at once. */
    private void followSettings() {
        setFullscreen(Settings.window() == Settings.Window.FULLSCREEN);
        stage.backdrop.stop();
        updateBackdrop();
        if (current != null) {
            current.settingsChanged();
        }
        stage.repaint();
    }

    /**
     * Fullscreen is a window without borders that covers the whole screen.
     * On macOS it is also made the screen's fullscreen window, so the menu
     * bar and the Dock go away. A window's border can only be added or taken
     * away while it is not shown, so a shown window is closed and opened
     * again; the screen in it stays as it was.
     */
    public void setFullscreen(boolean on) {
        if (on == fullscreen && isUndecorated() == on) {
            return;
        }
        GraphicsDevice device = device();
        if (on && !fullscreen) {
            windowedBounds = getBounds();
        }
        if (!on && device != null && device.getFullScreenWindow() == this) {
            device.setFullScreenWindow(null);
        }
        boolean shown = isVisible();
        if (isDisplayable()) {
            dispose();
        }
        setUndecorated(on);
        fullscreen = on;
        if (on) {
            if (device != null) {
                setBounds(device.getDefaultConfiguration().getBounds());
            }
        } else if (windowedBounds != null) {
            setBounds(windowedBounds);
        }
        if (shown) {
            setVisible(true);
            if (on) {
                coverScreen();
            }
            toFront();
            if (current != null) {
                current.requestFocusInWindow();
            }
        }
        stage.revalidate();
        stage.repaint();
    }

    /** On macOS: the window becomes the screen's fullscreen window (no menu bar, no Dock). */
    private void coverScreen() {
        GraphicsDevice device = device();
        if (MAC && device != null && device.isFullScreenSupported() && device.getFullScreenWindow() != this) {
            device.setFullScreenWindow(this);
        }
    }

    private GraphicsDevice device() {
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            return null;
        }
        java.awt.GraphicsConfiguration config = getGraphicsConfiguration();
        return config != null ? config.getDevice()
                : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
    }

    /** Space to leave at the top on macOS, so content is not under the window buttons. */
    public static int titleBarInset() {
        // fullscreen has no title bar
        return MAC && Settings.window() == Settings.Window.WINDOWED ? 28 : 0;
    }

    /** Replaces the current screen with {@code next}. */
    public void showScreen(Screen next) {
        Screen previous = current;
        BufferedImage snapshot = null;
        if (previous != null && previous.getWidth() > 0) {
            // take a picture of the old screen so it can fade out
            snapshot = new BufferedImage(previous.getWidth(), previous.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = snapshot.createGraphics();
            previous.paint(g);
            g.dispose();
            previous.onHide();
            stage.remove(previous);
        }
        current = next;
        stage.add(next, BorderLayout.CENTER);
        stage.revalidate();
        stage.snapshot = snapshot;
        stage.walk = !Quality.still() && (previous == null || !next.keepsPlaceAfter(previous));
        if (snapshot != null) {
            Anim.run(stage.walk ? 560 : 380, stage.walk ? Anim.Ease.LINEAR : Anim.Ease.OUT_CUBIC, t -> {
                stage.fade = t;
                stage.repaint();
            }, () -> {
                stage.snapshot = null;
                stage.repaint();
            });
        }
        // the moving background is only needed when the new screen lets it show through
        updateBackdrop();
        next.onShow();
        stage.repaint();
        next.requestFocusInWindow();
    }

    /** Lights up the background on one player's side (null for none). */
    public void focusBackdrop(PlayerColor color) {
        stage.backdrop.focus(color);
    }

    /** Moves the background only while the screen lets it show through. The screen calls this when that changes. */
    public void updateBackdrop() {
        if (current != null && current.coversBackdrop()) {
            stage.backdrop.stop();
        } else {
            stage.backdrop.start();
        }
    }

    /** Paints the background as it is now, for a still picture of the screen. */
    public void paintBackdrop(Graphics2D g) {
        Graphics2D g2 = (Graphics2D) g.create();
        stage.backdrop.paint(g2, stage.getWidth(), stage.getHeight());
        g2.dispose();
    }

    /** Content pane: paints the background, then the screen (fading during a switch). */
    private static final class Stage extends JPanel {
        final Backdrop backdrop = new Backdrop(this::repaint);
        BufferedImage snapshot;
        double fade = 1;
        /** False between two screens with the same room: then only the content changes. */
        boolean walk = true;

        Stage() {
            super(new BorderLayout());
            setOpaque(true);
            setBackground(Theme.INK);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Component screen = getComponentCount() > 0 ? getComponent(0) : null;
            if (snapshot == null && screen instanceof Screen s && s.coversBackdrop()) {
                return; // hidden behind the screen anyway
            }
            Graphics2D g2 = (Graphics2D) g.create();
            backdrop.paint(g2, getWidth(), getHeight());
            g2.dispose();
        }

        @Override
        protected void paintChildren(Graphics g) {
            if (snapshot == null) {
                super.paintChildren(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (walk ? Anim.clamp01((fade - 0.35) / 0.65) : fade)));
            if (walk) {
                double k = 0.94 + 0.06 * fade;
                g2.translate(getWidth() / 2.0, getHeight() / 2.0);
                g2.scale(k, k);
                g2.translate(-getWidth() / 2.0, -getHeight() / 2.0);
            }
            super.paintChildren(g2);
            g2.dispose();
            Graphics2D g3 = (Graphics2D) g.create();
            g3.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (walk ? 1 - Anim.clamp01(fade / 0.7) : 1 - fade)));
            // the camera walks forward, out of the old screen
            double k = walk ? 1 + 0.6 * fade * fade : 1;
            int w = (int) (snapshot.getWidth() * k);
            int h = (int) (snapshot.getHeight() * k);
            g3.drawImage(snapshot, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            // and through the light of the gate
            if (walk) {
                g3.setComposite(AlphaComposite.SrcOver);
                double size = getWidth() * (0.12 + 0.55 * fade);
                GlowAtlas.of(GATE_LIGHT).draw(g3, getWidth() / 2.0 - size, getHeight() / 2.0 - size, size * 2, size * 2,
                        0.55 * Math.sin(Math.PI * fade));
            }
            g3.dispose();
        }
    }
}
