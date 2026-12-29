package View.game;

import Model.Hunt;
import Model.Player;
import Model.PlayerColor;
import View.ui.Quality;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** The scenes that lie over the whole window in the hunt. The board stands still under a scene. */
final class HuntScenes {
    /** One of so many rolls flies out of the window: it happens in about one hunt of four. */
    private static final int ESCAPES = 40;

    /** What every scene can do. */
    private record Part(BooleanSupplier isOpen, Runnable skip, Runnable close) { }

    private final BoardView boardView;
    private final HuntLayer layer;
    private final FilmScene film = new FilmScene();
    private final HuntCutIn cutIn = new HuntCutIn();
    private final BetrayalCutIn push = new BetrayalCutIn();
    private final JawsCutIn jaws = new JawsCutIn();
    private final BreakOut breakOut = new BreakOut();
    private final TimeClock clock;
    private final DieEscape escape;
    private final List<Part> parts;
    /** Once in a hunt the die may fly out of the window. This luck has nothing to do with the numbers. */
    private final Random luck = new Random();
    private boolean escaped;
    private boolean escapeNow;
    /** Whose bite and whose hit already had its scene: each player has one of both in a hunt. */
    private final Map<HuntCutIn.Scene, Set<PlayerColor>> shown = new EnumMap<>(HuntCutIn.Scene.class);
    private final int pictures;

    HuntScenes(Hunt hunt, BoardView boardView, HuntLayer layer, TimeClock clock) {
        this.boardView = boardView;
        this.layer = layer;
        this.clock = clock;
        escape = new DieEscape(layer.model());
        parts = List.of(new Part(film::isOpen, film::skip, film::close),
                new Part(cutIn::isOpen, cutIn::skip, cutIn::close),
                new Part(push::isOpen, push::skip, push::close),
                new Part(jaws::isOpen, jaws::bite, jaws::close),
                new Part(breakOut::isOpen, breakOut::skip, breakOut::close),
                new Part(clock::isOpen, clock::skip, clock::close),
                new Part(escape::isOpen, escape::skip, escape::close));
        pictures = CaptureCutIn.prepare(hunt.players().stream().map(Player::color).toList());
        Thread maker = new Thread(HuntCutIn::prepare, "hunt-cut-in-words");
        maker.setDaemon(true);
        maker.start();
    }

    /**
     * Puts the scenes and the two cards between them over the hunt; what is added first lies on top.
     *
     * @param under paints what is seen behind a scene
     */
    void addTo(JLayeredPane layers, Consumer<Graphics2D> under, JComponent betrayal, JComponent alligator) {
        for (JComponent part : List.of(cutIn, betrayal, push, alligator, jaws, breakOut, escape, clock, film)) {
            layers.add(part, JLayeredPane.MODAL_LAYER);
        }
        cutIn.behind(under);
        push.behind(under);
        jaws.behind(under);
        breakOut.behind(under);
        escape.behind(under);
        clock.behind(under);
    }

    boolean isOpen() {
        return parts.stream().anyMatch(p -> p.isOpen().getAsBoolean());
    }

    /** Skips the scene that is open. False if there is none. */
    boolean skip() {
        for (Part part : parts) {
            if (part.isOpen().getAsBoolean()) {
                part.skip().run();
                return true;
            }
        }
        return false;
    }

    void close() {
        parts.forEach(p -> p.close().run());
        CaptureCutIn.letGo(pictures);
    }

    // ------------------------------------------------------------------ the scenes; done runs after each

    void playFilm(FilmScene.Film which, Runnable done) {
        if (Quality.scenes()) {
            overTheBoard(after -> film.play(which, after), done);
        } else {
            done.run();
        }
    }

    /** The anime scene of a bite or a hit, the first time it happens to this player. */
    void playCutIn(HuntCutIn.Scene which, PlayerColor color, Runnable done) {
        if (Quality.scenes() && shown.computeIfAbsent(which, s -> EnumSet.noneOf(PlayerColor.class)).add(color)) {
            overTheBoard(after -> cutIn.play(which, color, after), done);
        } else {
            done.run();
        }
    }

    void playBetrayal(PlayerColor traitor, Runnable done) {
        overTheBoard(after -> push.play(traitor, after), done);
    }

    /** The player of the alligator sees the piece from its mouth, and closes the teeth. */
    void playJaws(PlayerColor prey, Runnable done) {
        overTheBoard(after -> jaws.play(prey, after), done);
    }

    /** Furious, it breaks out of the game itself. */
    void playBreakOut(Runnable done) {
        boardView.hideTip();
        boardView.rest(); // the window may get another size while the board stands still
        overTheBoard(breakOut::play, done);
    }

    /** Time goes back; {@code change} runs in the middle, when nobody sees the board. */
    void playClock(Runnable change, Runnable done) {
        boardView.hideTip();
        boardView.hideToast();
        boardView.rest(); // the board stands still in the pictures
        overTheBoard(after -> clock.play(layer::asItBit, change, after), done);
    }

    /** The board stands still while a scene plays over it. */
    private void overTheBoard(Consumer<Runnable> scene, Runnable done) {
        boardView.hideTip();
        boardView.hold(true);
        scene.accept(() -> {
            boardView.hold(false);
            done.run();
        });
    }

    // ------------------------------------------------------------------ the die that flies away

    /** The next roll flies out of the window. */
    void escapeNext() {
        escapeNow = true;
    }

    /**
     * Does the die of this roll fly away?
     *
     * @param byItself it may also happen by luck: never in the tour, and never for the computer, whose turns are quick
     */
    boolean takesEscape(boolean byItself) {
        boolean now = escapeNow || byItself && !escaped && luck.nextInt(ESCAPES) == 0;
        escapeNow = false;
        escaped |= now;
        return now && DieEscape.isAllowed();
    }

    void playEscape(DiceView dice, Runnable done) {
        boardView.hideTip();
        boardView.rest(); // the window may get another size while the board stands still
        overTheBoard(after -> escape.play(() -> {
            layer.setOutside(true);
            Point2D lay = dice.takeAway();
            return SwingUtilities.convertPoint(dice, (int) lay.getX(), (int) lay.getY(), escape);
        }, after), done);
        layer.setOutside(false); // only the picture under the scene is without it
    }
}
