package View.screens;

import Model.PlayerColor;
import Model.ThousandGames;
import View.Screen;
import View.ui.GameButton;
import View.ui.Icons.Icon;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A thousand real games at once. It begins close to one board, goes back until all of them are seen, and counts who
 * wins. At the end the same games are played again without drawing, to show how fast the rules are.
 *
 * <p>The games and their picture are made on a thread of their own, so the window stays free. The event thread only
 * gets finished pictures and numbers.
 */
public final class ThousandScreen extends Screen {
    private static final int W = 1440;
    private static final int H = 900;
    private static final int LEFT = 40;
    private static final int TOP = 124;
    private static final double PLACE = 27.4;
    private static final int PANEL = 1172;
    private static final int PANEL_W = W - LEFT - PANEL;
    /** The board the picture begins with, near the middle, and how big it is then. */
    private static final int FIRST = 12 * ThousandBoards.COLUMNS + 19;
    private static final double CLOSE = 860;
    /** Seconds it stays close, and seconds until all the boards are seen. */
    static final double STAYS = 2.5;
    static final double GOES_BACK = 4.5;
    private static final int FRAME_MS = 50;
    private static final int QUICK_FRAME_MS = 28;
    private static final Color DARK = new Color(0x0B0604);
    private static final List<PlayerColor> ORDER = List.of(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW,
            PlayerColor.BLUE);

    /** What the event thread draws. Nothing in it changes any more. */
    private record Shown(BufferedImage picture, int games, int finished, Map<PlayerColor, Integer> wins, double panel,
                         String verdict, String again) { }

    private final GameButton home;
    private Shown shown;
    private Thread player;

    public ThousandScreen(Runnable onHome) {
        setLayout(null);
        home = new GameButton("Home", Icon.BACK, GameButton.Variant.SECONDARY).size(48, 16f).onClick(onHome);
        add(home);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "home");
        getActionMap().put("home", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onHome.run();
            }
        });
        getAccessibleContext().setAccessibleName(Words.say("A thousand games at once"));
    }

    @Override
    public boolean coversBackdrop() {
        return true;
    }

    @Override
    public void onShow() {
        home.requestFocusInWindow();
        if (player == null) {
            player = new Thread(this::play, "thousand-games");
            player.setDaemon(true);
            player.setPriority(Thread.MIN_PRIORITY);
            player.start();
        }
    }

    @Override
    public void onHide() {
        if (player != null) {
            player.interrupt();
            player = null;
        }
        shown = null; // two pictures as big as the window
    }

    @Override
    public void doLayout() {
        double k = scale(getWidth(), getHeight());
        int w = (int) (PANEL_W * k);
        double x = Words.rightToLeft() ? LEFT : PANEL;
        home.setBounds((int) (left(getWidth(), k) + x * k), (int) (top(getHeight(), k) + 760 * k), w, 48);
    }

    private static double scale(int w, int h) {
        return Math.min(w / (double) W, h / (double) H);
    }

    private static double left(int w, double k) {
        return (w - W * k) / 2;
    }

    private static double top(int h, double k) {
        return (h - H * k) / 2;
    }

    // ---------------------------------------------------------------- the thread of the games

    private void play() {
        try {
            long seed = System.nanoTime();
            ThousandGames games = new ThousandGames(ThousandGames.GAMES, seed);
            ThousandBoards boards = new ThousandBoards();
            BufferedImage[] pictures = new BufferedImage[2];
            long start = System.nanoTime();
            double before = 0;
            double owed = 0;
            for (int frame = 0; !games.isDone(); frame++) {
                double t = (System.nanoTime() - start) / 1e9;
                owed += stepsBetween(before, t);
                before = t;
                games.step((int) owed);
                owed -= (int) owed;
                show(games, boards, pictures, frame, t, null, null);
                long next = start + (long) (t * 1e9) + (t < STAYS + GOES_BACK ? QUICK_FRAME_MS : FRAME_MS) * 1_000_000L;
                Thread.sleep(Math.max(4, (next - System.nanoTime()) / 1_000_000));
            }
            String verdict = games.broken() + games.stuck() == 0 ? "No crash, no stuck game"
                    : games.broken() + " broken, " + games.stuck() + " stuck";
            show(games, boards, pictures, 0, 1000, verdict, null);
            ThousandGames same = new ThousandGames(ThousandGames.GAMES, seed);
            long begin = System.nanoTime();
            same.finish();
            double seconds = (System.nanoTime() - begin) / 1e9;
            String again = String.format(Locale.ROOT, "%.2f seconds, %s winners", seconds,
                    same.winners().equals(games.winners()) ? "the same" : "other");
            show(games, boards, pictures, 1, 1000, verdict, again);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // the screen was left
        }
    }

    /** How many steps every game does from one second to another: few at first, so one can follow, then more and more. */
    static double stepsBetween(double from, double to) {
        return steps(to) - steps(from);
    }

    private static double steps(double t) {
        double slow = Math.min(t, STAYS + GOES_BACK);
        double quick = Math.max(0, t - STAYS - GOES_BACK);
        return slow * 9 + quick * 24 + quick * quick * 4;
    }

    /** 0 = close to one board, 1 = all of them. */
    static double back(double t) {
        double u = Math.max(0, Math.min(1, (t - STAYS) / GOES_BACK));
        return u * u * (3 - 2 * u);
    }

    private void show(ThousandGames games, ThousandBoards boards, BufferedImage[] pictures, int frame, double t,
                      String verdict, String again) throws InterruptedException {
        GraphicsConfiguration screen = getGraphicsConfiguration();
        double sharp = screen == null ? 1 : Math.min(2, screen.getDefaultTransform().getScaleX());
        int w = Math.max(1, (int) (getWidth() * sharp));
        int h = Math.max(1, (int) (getHeight() * sharp));
        int i = frame % 2;
        if (pictures[i] == null || pictures[i].getWidth() != w || pictures[i].getHeight() != h) {
            pictures[i] = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        }
        Graphics2D g = pictures[i].createGraphics();
        g.setColor(DARK);
        g.fillRect(0, 0, w, h);
        double k = scale(w, h);
        double gone = back(t);
        double small = PLACE * k;
        double place = CLOSE * k * Math.pow(small / (CLOSE * k), gone);
        double gridX = left(w, k) + (Words.rightToLeft() ? W - LEFT - PLACE * ThousandBoards.COLUMNS : LEFT) * k;
        double gridY = top(h, k) + TOP * k;
        // the middle of the first board goes from the middle of the window to its own place
        double column = FIRST % ThousandBoards.COLUMNS + 0.435;
        double row = FIRST / ThousandBoards.COLUMNS + 0.435;
        double x = w / 2.0 + (gridX + column * small - w / 2.0) * gone;
        double y = h / 2.0 + (gridY + row * small - h / 2.0) * gone;
        boards.paint(g, games, x - column * place, y - row * place, place, w, h);
        g.dispose();
        Map<PlayerColor, Integer> wins = new EnumMap<>(PlayerColor.class);
        ORDER.forEach(c -> wins.put(c, games.wins(c)));
        Shown now = new Shown(pictures[i], games.size(), games.finished(), wins,
                Math.max(0, Math.min(1, t - STAYS - GOES_BACK + 0.6)), verdict, again);
        try {
            // waits, so the picture that is on the screen is never the one that is drawn next
            SwingUtilities.invokeAndWait(() -> {
                if (player != null) {
                    shown = now;
                    repaint();
                }
            });
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        g.setColor(DARK);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (shown != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(shown.picture(), 0, 0, getWidth(), getHeight(), null);
            if (shown.panel() > 0) {
                double k = scale(getWidth(), getHeight());
                g.translate(left(getWidth(), k), top(getHeight(), k));
                g.scale(k, k);
                words(g, (float) shown.panel());
            }
        }
        g.dispose();
    }

    private void words(Graphics2D g, float seen) {
        boolean turned = Words.rightToLeft();
        g.setFont(Theme.manga(84f));
        write(g, "A thousand games at once", Theme.alpha(Theme.GOLD, seen), turned ? W - LEFT : LEFT, 96, turned);
        int x = turned ? LEFT + PANEL_W : PANEL;
        g.setFont(Theme.manga(120f));
        write(g, String.format(Locale.US, "%,d", shown.finished()), Theme.alpha(Theme.CHALK, seen), x, 208, turned);
        g.setFont(Theme.ui(600, 16f));
        write(g, "of " + shown.games() + " games finished", Theme.alpha(Theme.CHALK_DIM, seen), x, 238, turned);
        int most = Math.max(1, shown.wins().values().stream().max(Integer::compare).orElse(1));
        int y = 296;
        for (PlayerColor color : ORDER) {
            int wins = shown.wins().get(color);
            Color strong = Theme.player(color);
            Font name = Theme.ui(700, 18f);
            g.setFont(name);
            write(g, color.displayName(), Theme.alpha(Theme.CHALK, seen), x, y, turned);
            g.setFont(Theme.display(900, 22f));
            write(g, String.valueOf(wins), Theme.alpha(strong, seen), turned ? LEFT : PANEL + PANEL_W, y, !turned);
            int bar = turned ? LEFT : PANEL;
            g.setColor(Theme.alpha(strong, 0.16f * seen));
            g.fillRect(bar, y + 12, PANEL_W, 9);
            int wide = PANEL_W * wins / most;
            g.setColor(Theme.alpha(strong, seen));
            g.fillRect(turned ? bar + PANEL_W - wide : bar, y + 12, wide, 9);
            y += 66;
        }
        if (shown.verdict() != null) {
            g.setFont(Theme.display(900, 21f));
            y = lines(g, shown.verdict(), shown.verdict().startsWith("No") ? Theme.SUCCESS : Theme.DANGER, x, y + 16, 27);
        }
        if (shown.again() != null) {
            g.setFont(Theme.ui(600, 15f));
            y = lines(g, "The same games again, without drawing:", Theme.CHALK_DIM, x, y + 12, 21);
            g.setFont(Theme.ui(700, 17f));
            lines(g, shown.again(), Theme.CHALK, x, y + 6, 23);
        }
    }

    /** A text over as many lines as it needs in the panel. Returns where the next text can be. */
    private static int lines(Graphics2D g, String english, Color color, int x, int y, int high) {
        boolean turned = Words.rightToLeft();
        String line = "";
        for (String word : Words.plain(english).split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && wide(g, longer) > PANEL_W) {
                writeAsIs(g, line, color, x, y, turned);
                y += high;
                line = word;
            } else {
                line = longer;
            }
        }
        writeAsIs(g, line, color, x, y, turned);
        return y + high;
    }

    private static void write(Graphics2D g, String english, Color color, int x, int y, boolean endsHere) {
        writeAsIs(g, Words.say(english), color, x, y, endsHere);
    }

    private static void writeAsIs(Graphics2D g, String text, Color color, int x, int y, boolean endsHere) {
        g.setColor(color);
        Words.drawAsIs(g, text, endsHere ? x - wide(g, text) : x, y);
    }

    private static int wide(Graphics2D g, String text) {
        return g.getFontMetrics(Words.fontFor(g.getFont(), text)).stringWidth(text);
    }
}
