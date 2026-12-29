package View;

import Model.PlayerColor;
import View.game.BoardLight;
import View.ui.Anim;
import View.ui.ArrowKeys;
import View.ui.LeaveDialog;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Words;

import javax.swing.JFrame;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.image.VolatileImage;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.JLayeredPane;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.io.File;
import java.util.List;

/**
 * The only window of the game. Screens are swapped inside it with
 * {@link #showScreen(Screen)}. The camera walks out of the old screen
 * and through the light of the gate into the new one, and the animated background stays behind all of them.
 */
public final class MainFrame extends JFrame implements BoardLight, DesktopWindow {
    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase().contains("mac");
    private final FrameStage stage = new FrameStage();
    private final LeaveDialog leaveDialog = new LeaveDialog();
    private ShowMenu showMenu;
    private final ControlsCard controls = new ControlsCard();
    private Screen current;
    /** What Leave does; the game sets it to close everything. */
    private Runnable exitAction = this::dispose;
    /** True while the window covers the whole screen. */
    private boolean fullscreen;
    /** Where the window was before it went fullscreen, to put it back there. */
    private Rectangle windowedBounds;
    /** The full screen of macOS; null on other systems. */
    private final MacFullScreen mac = MAC ? MacFullScreen.of(this, this::macChanged) : null;

    /** macOS tells when the window arrived; if it doesn't, the game goes on after this time. */
    private static final int STEP_MILLIS = 2500;
    private static final Dimension LEAST = new Dimension(1120, 700);
    /** The part of the screen that the game takes while a scene plays over the desktop. */
    private static final double SMALL = 0.64;
    /** A menu bar this high has the camera of a MacBook in it. */
    private static final int NOTCH = 30;
    private static final int GLIDE_MILLIS = 420;
    private static final int STILL_MILLIS = 120;
    private static final int STILL_TRIES = 5;
    /** True while a scene plays over the desktop: the option Fullscreen stays, only the window is smaller. */
    private boolean steppedBack;
    /** Where the window was before it stepped back; null if macOS had it in the full screen. */
    private Rectangle placeBefore;
    /** Runs once when macOS has brought the window in or out of the full screen. */
    private Runnable whenThere;
    private boolean there;
    /** Under the full screen the window waits in the middle: from there it steps back in one move. */
    private boolean parked;
    private final StillPicture still = new StillPicture(getLayeredPane(), stage);

    public MainFrame() {
        super("Ludo - Alligator");
        listenToWindow();
        takeFirstPlace();
        setGlassPane(leaveDialog);

        // on macOS the content goes under a transparent title bar
        JRootPane root = getRootPane();
        root.putClientProperty("apple.awt.fullWindowContent", true);
        root.putClientProperty("apple.awt.transparentTitleBar", true);
        root.putClientProperty("apple.awt.windowTitleVisible", false);
        setContentPane(stage);

        showIcons();
        stage.backdrop.start();
        bindKeys(root);
        cover(controls);
        ArrowKeys.on(this);
        askBeforeQuit();

        Settings.onChange(() -> SwingUtilities.invokeLater(this::followSettings));
        setFullscreen(Settings.window() == Settings.Window.FULLSCREEN);
    }

    /** The close button asks first ("Leave Ludo?"); dispose() still closes the window at once. */
    private void listenToWindow() {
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
    }

    private void takeFirstPlace() {
        setMinimumSize(LEAST);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1400, screen.width - 80), Math.min(900, screen.height - 80));
        setLocationRelativeTo(null);
        windowedBounds = getBounds();
        if (Settings.window() == Settings.Window.FULLSCREEN && mac != null) {
            park();
        }
    }

    private void showIcons() {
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
    }

    /** The keys that work on every screen. */
    private void bindKeys(JComponent keys) {
        int command = MAC ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
        // F11 (and Control-Command-F on macOS) switches between fullscreen and a window
        bindKey(keys, KeyEvent.VK_F11, 0, this::toggleFullscreen);
        if (MAC) {
            bindKey(keys, KeyEvent.VK_F, InputEvent.META_DOWN_MASK | InputEvent.CTRL_DOWN_MASK, this::toggleFullscreen);
        }
        // starts the three-minute tour over
        bindKey(keys, KeyEvent.VK_F5, 0, () -> current.reset());
        bindKey(keys, KeyEvent.VK_R, command, () -> current.reset());
        bindKey(keys, KeyEvent.VK_J, command, this::toggleShowMenu);
        bindKey(keys, KeyEvent.VK_H, 0, this::toggleControls);
    }

    private static void bindKey(JComponent keys, int key, int modifiers, Runnable action) {
        keys.registerKeyboardAction(e -> action.run(), KeyStroke.getKeyStroke(key, modifiers),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** Cmd+Q on macOS asks too. */
    private void askBeforeQuit() {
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
    }

    /** Gives the keyboard back to the screen shown, e.g. after the intro had it. */
    public void focusScreen() {
        if (current != null) {
            current.requestFocusInWindow();
        }
    }

    /** The key of the shortcuts, as it is written on this system. */
    static String commandKey() {
        return MAC ? "Cmd" : "Ctrl";
    }

    /** Cmd/Ctrl+J opens the list of moments for the talk; the picked one goes to one of these two. */
    public void offerMoments(Consumer<ShowMenu.Moment> onPick, Consumer<ShowMenu.Extra> onExtra) {
        showMenu = new ShowMenu(onPick, onExtra);
        showMenu.onControls(this::toggleControls);
        cover(showMenu);
    }

    /** Lays a closed card over everything that is in the window. */
    private void cover(KeyCard card) {
        JLayeredPane layers = getLayeredPane();
        layers.add(card, JLayeredPane.MODAL_LAYER);
        layers.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                card.setSize(layers.getSize());
            }
        });
    }

    /**
     * A picture with a game in it can be dropped on Home; Cmd/Ctrl+O chooses one without the mouse.
     *
     * @param wanted true while the screen shown can take one
     */
    public void takePictures(BooleanSupplier wanted, Consumer<File> onFile) {
        BooleanSupplier free = () -> wanted.getAsBoolean() && !leaveDialog.isOpen() && getContentPane().isVisible()
                && (showMenu == null || !showMenu.isVisible()) && !controls.isVisible();
        PictureDrop drop = new PictureDrop(free, onFile);
        JLayeredPane layers = getLayeredPane();
        layers.add(drop.sign(), JLayeredPane.DRAG_LAYER);
        layers.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                drop.sign().setSize(layers.getSize());
            }
        });
        new DropTarget(getRootPane(), DnDConstants.ACTION_COPY, drop);
        getRootPane().registerKeyboardAction(e -> {
            if (free.getAsBoolean()) {
                choosePicture(onFile);
            }
        }, KeyStroke.getKeyStroke(KeyEvent.VK_O, MAC ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void choosePicture(Consumer<File> onFile) {
        FileDialog dialog = new FileDialog(this, Words.say("Open a game from a picture"), FileDialog.LOAD);
        dialog.setFile("*.png");
        dialog.setVisible(true);
        if (dialog.getFile() != null) {
            onFile.accept(new File(dialog.getDirectory(), dialog.getFile()));
        }
    }

    /** The screen in the window now. */
    public Screen screen() {
        return current;
    }

    private void toggleShowMenu() {
        if (showMenu != null) {
            controls.close();
            toggle(showMenu);
        }
    }

    /** H: the game waits while somebody reads the controls. In a field for a name H is a letter like any other. */
    private void toggleControls() {
        if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof JTextComponent) {
            return;
        }
        toggle(controls);
        if (controls.isVisible() && current != null) {
            controls.whenClosed(current.takeBreak());
        }
    }

    private void toggle(KeyCard card) {
        if (leaveDialog.isOpen() || !getContentPane().isVisible()) {
            return;
        }
        if (card.isVisible()) {
            card.close();
        } else {
            card.setSize(getLayeredPane().getSize());
            card.open();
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
            if (showMenu != null) {
                showMenu.close();
            }
            controls.close();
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
     * bar and the Dock go away.
     */
    public void setFullscreen(boolean on) {
        if (steppedBack) {
            return; // comeBack() follows the option
        }
        if (mac != null) {
            fullscreen = on;
            if (isShowing()) {
                if (on) {
                    park();
                }
                mac.set(on);
            }
        } else if (on != fullscreen || isUndecorated() != on) {
            openAgain(on);
        }
    }

    /**
     * A window's border can only be added or taken away while it is not shown,
     * so a shown window is closed and opened again; the screen in it stays as it was.
     */
    private void openAgain(boolean on) {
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
        if (on && device != null) {
            setBounds(device.getDefaultConfiguration().getBounds());
        } else if (!on && windowedBounds != null) {
            setBounds(windowedBounds);
        }
        if (shown) {
            setVisible(true);
            if (on) {
                coverScreen();
            }
            toFront();
            focusScreen();
        }
        stage.revalidate();
        stage.repaint();
    }

    private void park() {
        if (!parked) {
            parked = true;
            windowedBounds = getBounds();
            setMinimumSize(null);
            Dimension full = getGraphicsConfiguration().getBounds().getSize();
            int bar = Toolkit.getDefaultToolkit().getScreenInsets(getGraphicsConfiguration()).top;
            if (bar >= NOTCH) {
                full.height -= bar; // the full screen begins under the camera
            }
            setBounds(middle(full));
        }
    }

    /** The player went in or out with the green button or a gesture: the option follows. */
    private void macChanged(boolean on) {
        if (whenThere != null) {
            if (on == there) {
                Runnable next = whenThere;
                whenThere = null;
                next.run();
            }
            return;
        }
        if (steppedBack) {
            return;
        }
        if (!on && parked) {
            parked = false;
            setBounds(windowedBounds);
            setMinimumSize(LEAST);
        }
        fullscreen = on;
        Settings.Window now = on ? Settings.Window.FULLSCREEN : Settings.Window.WINDOWED;
        if (Settings.window() != now) {
            Settings.setWindow(now);
        }
        stage.revalidate();
        stage.repaint();
    }

    @Override
    public boolean canStepBack() {
        return isShowing() && (mac != null || !MAC);
    }

    @Override
    public void stepBack(Runnable arrived) {
        if (steppedBack || !canStepBack()) {
            SwingUtilities.invokeLater(arrived);
            return;
        }
        steppedBack = true;
        still.cover();
        setMinimumSize(null); // the scene shows a picture of the game, which can be small
        Rectangle middle = middle(getSize());
        Runnable small = () -> glide(middle, () -> still.uncover(arrived));
        if (mac != null && fullscreen) {
            placeBefore = null;
            moveOnMac(false, small);
        } else {
            placeBefore = getBounds();
            small.run();
        }
    }

    @Override
    public void comeBack(Runnable inPlace, Runnable arrived) {
        if (!steppedBack) {
            inPlace.run();
            arrived.run();
            return;
        }
        steppedBack = false;
        still.cover();
        boolean full = Settings.window() == Settings.Window.FULLSCREEN;
        Runnable back = () -> {
            inPlace.run();
            still.uncover(arrived);
            if (current != null) {
                current.requestFocusInWindow();
            }
        };
        if (mac != null && full) {
            fullscreen = true;
            moveOnMac(true, back); // it grows out of the middle, without a stop at its old place
        } else if (full == fullscreen) {
            glide(placeBefore != null ? placeBefore : windowedBounds, back);
        } else {
            setFullscreen(full); // the option was changed meanwhile
            if (mac != null) {
                glide(windowedBounds, back);
            } else {
                back.run();
            }
        }
    }

    /** Lets macOS move the window in or out of the full screen; {@code then} runs once when it is there. */
    private void moveOnMac(boolean full, Runnable then) {
        whenThere = then;
        there = full;
        mac.set(full);
        Anim.delay(STEP_MILLIS, () -> {
            if (whenThere == then) {
                whenThere = null;
                then.run();
            }
        });
    }

    /** This size made smaller, in the middle of the screen, with some of the desktop on every side. */
    private Rectangle middle(Dimension size) {
        Rectangle screen = getGraphicsConfiguration().getBounds();
        double k = Math.min(1, Math.min(SMALL * screen.width / size.width, SMALL * screen.height / size.height));
        int w = (int) Math.round(size.width * k);
        int h = (int) Math.round(size.height * k);
        return new Rectangle(screen.x + (screen.width - w) / 2, screen.y + (screen.height - h) / 2, w, h);
    }

    /** Moves the window there, a little with every frame. */
    private void glide(Rectangle to, Runnable arrived) {
        boolean back = steppedBack;
        Rectangle from = getBounds();
        if (from.equals(to)) {
            standStill(to, back, STILL_TRIES, arrived);
            return;
        }
        Anim.run(GLIDE_MILLIS, Anim.Ease.IN_OUT_CUBIC, t -> {
            if (steppedBack == back) {
                setBounds(between(from.x, to.x, t), between(from.y, to.y, t), between(from.width, to.width, t),
                        between(from.height, to.height, t));
            }
        }, () -> standStill(to, back, STILL_TRIES, arrived));
    }

    private static int between(int from, int to, double t) {
        return (int) Math.round(from + (to - from) * t);
    }

    /** macOS may still move the window after it left the full screen, so it is put back until it stays. */
    private void standStill(Rectangle place, boolean back, int tries, Runnable arrived) {
        Anim.delay(STILL_MILLIS, () -> {
            if (steppedBack != back) {
                return; // the scene was skipped
            }
            if (tries > 0 && !getBounds().equals(place)) {
                setBounds(place);
                standStill(place, back, tries - 1, arrived);
                return;
            }
            if (!steppedBack) {
                setMinimumSize(LEAST);
            }
            validate();
            arrived.run();
        });
    }

    /** On macOS: the window becomes the screen's fullscreen window (no menu bar, no Dock). */
    private void coverScreen() {
        if (mac != null) {
            mac.set(true);
            return;
        }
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

    /** The new screen has come to rest by then. */
    private static final int TIDY_MILLIS = 1500;

    /** Replaces the current screen with {@code next}. */
    public void showScreen(Screen next) {
        showScreen(next, () -> { });
    }

    /**
     * The same, and runs {@code arrived} once the new screen is really there.
     *
     * <p>Only a picture of the old screen moves while the camera walks. The new
     * screen is drawn for the first time, which takes the longest, at the
     * moment the light of the gate fills the window, so nothing is seen to stop.
     */
    public void showScreen(Screen next, Runnable arrived) {
        stage.arriveNow(); // still on the way to another screen
        Screen previous = current;
        boolean moving = previous != null && previous.getWidth() > 0 && !Quality.roomsStill();
        VolatileImage picture = moving ? stage.pictureOf(previous) : null;
        if (previous != null) {
            previous.onHide();
            stage.remove(previous);
            ClickGuard.over(getLayeredPane());
        }
        current = next;
        stage.add(next, BorderLayout.CENTER);
        stage.revalidate();
        Runnable open = () -> {
            // the moving background is only needed when the new screen lets it show through
            updateBackdrop();
            next.onShow();
            stage.repaint();
            next.requestFocusInWindow();
            arrived.run();
            Memory.tidy(TIDY_MILLIS); // the pictures of the old screen
        };
        if (picture == null) {
            open.run();
            stage.warmLight();
        } else {
            stage.walk(picture, !next.keepsPlaceAfter(previous), next, open);
        }
    }

    /** Lights up the background on one player's side (null for none). */
    @Override
    public void focusBackdrop(PlayerColor color) {
        stage.backdrop.focus(color);
    }

    /** Moves the background only while the screen lets it show through. The screen calls this when that changes. */
    @Override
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

}
