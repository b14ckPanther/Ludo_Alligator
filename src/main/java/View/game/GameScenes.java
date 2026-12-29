package View.game;

import Model.Game;
import Model.Player;
import Model.PlayerColor;
import Model.Power;
import Model.Question;
import Model.Surprise;
import View.ui.Quality;
import View.ui.Settings;

import javax.swing.JLayeredPane;
import java.awt.Graphics2D;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The scenes that lie over the whole window: the flight, the films, the captures, the lines, the guardians,
 * the teams and the last duel. It knows what was already shown in this game. The board stands still under a scene.
 */
final class GameScenes {
    private final Game game;
    private final BoardView boardView;
    /** The look of iteration 3 has no scenes. */
    private final BooleanSupplier old;
    /** Computers at Turbo speed say nothing. */
    private final Predicate<Player> silent;
    /** The anime scene of a capture, only on the Damascus board. */
    private final CaptureCutIn cutIn = new CaptureCutIn();
    private final FilmScene film = new FilmScene();
    private final Flight flight;
    private final DuelScene duel;
    /** Only seen in a game with teams. */
    private final TeamScene teamScene = new TeamScene();
    private final LineCutIn lineCutIn = new LineCutIn();
    private final Guardian guardian = new Guardian();
    private final GuardianWatch watch = new GuardianWatch();
    /** The lines said in this game: opening, turn and six are said once, by one player. */
    private final Set<LineCutIn.Line> said = EnumSet.noneOf(LineCutIn.Line.class);
    /** Whose capture scene was shown in this game. */
    private final Set<PlayerColor> captureShown = EnumSet.noneOf(PlayerColor.class);
    /** The hunt is shown for the first bad surprise of a game only. */
    private boolean huntShown;
    /** The number of the scene pictures of this game. */
    private final int pictures;

    GameScenes(Game game, BoardView boardView, DuelScene duel, BooleanSupplier old, Predicate<Player> silent) {
        this.game = game;
        this.boardView = boardView;
        this.duel = duel;
        this.old = old;
        this.silent = silent;
        flight = new Flight(boardView::pictureIn);
        boardView.weatherWaitsFor(flight::isOpen);
        pictures = CaptureCutIn.prepare(game.players().stream().map(Player::color).toList());
    }

    /**
     * Puts the scenes over the game.
     *
     * @param under paints what is seen behind a scene
     * @param close the same for a capture, which can begin from the close picture of the film camera
     */
    void addTo(JLayeredPane layers, Consumer<Graphics2D> under, Consumer<Graphics2D> close) {
        layers.add(cutIn, JLayeredPane.MODAL_LAYER);
        layers.add(lineCutIn, JLayeredPane.MODAL_LAYER);
        layers.add(guardian, JLayeredPane.MODAL_LAYER);
        layers.add(film, JLayeredPane.MODAL_LAYER);
        layers.add(duel, JLayeredPane.MODAL_LAYER);
        layers.add(teamScene, JLayeredPane.MODAL_LAYER);
        layers.add(flight, JLayeredPane.MODAL_LAYER);
        cutIn.behind(close);
        lineCutIn.behind(under);
        guardian.behind(under);
        duel.behind(under);
        teamScene.behind(under);
    }

    // ------------------------------------------------------------------ what is open

    boolean isFlying() {
        return flight.isOpen();
    }

    boolean isDuel() {
        return duel.isOpen();
    }

    /** A scene in the middle of the game is seen now. */
    boolean isInGame() {
        return film.isOpen() || cutIn.isOpen() || lineCutIn.isOpen() || guardian.isOpen();
    }

    /** Any scene but the duel, which is played and not only watched. */
    boolean isPlaying() {
        return flight.isOpen() || teamScene.isOpen() || isInGame();
    }

    /** Skips the scene that is open. False if there is none. */
    boolean skip() {
        if (skipLong()) {
            return true;
        }
        if (duel.isOpen()) {
            duel.skip();
        } else if (cutIn.isOpen()) {
            cutIn.skip();
        } else if (lineCutIn.isOpen()) {
            lineCutIn.skip();
        } else if (guardian.isOpen()) {
            guardian.skip();
        } else {
            return false;
        }
        return true;
    }

    /** Skips the flight, the teams or a film, the scenes that Esc skips too. False if none of them is open. */
    boolean skipLong() {
        if (flight.isOpen()) {
            flight.skip();
        } else if (teamScene.isOpen()) {
            teamScene.skip();
        } else if (film.isOpen()) {
            film.skip();
        } else {
            return false;
        }
        return true;
    }

    /** The scenes before the game are over: nobody misses them behind the pause menu. */
    void skipStart() {
        flight.skip();
        teamScene.skip();
    }

    void close() {
        cutIn.close();
        lineCutIn.close();
        guardian.close();
        film.close();
        duel.close();
        teamScene.close();
        flight.close();
        CaptureCutIn.letGo(pictures);
    }

    // ------------------------------------------------------------------ what was shown

    /** A saved game goes on, so nobody opens it with a line. */
    void leaveOutOpening() {
        said.add(LineCutIn.Line.OPENING);
    }

    /** For the talk: no lines at the start of the game and no guardians by themselves. */
    void leaveOutStart() {
        leaveOutOpening();
        said.add(LineCutIn.Line.TURN);
        watch.silence();
    }

    void turnStarted() {
        watch.turnStarted();
    }

    /** The line this player says at the start of the turn, or null. It is not said again in this game. */
    LineCutIn.Line lineAtTurn(Player player) {
        LineCutIn.Line line = LineCutIn.atTurn(said, player.isComputer());
        if (line != null) {
            said.add(line);
        }
        return line;
    }

    /** Is this the six that a player says a line for? Only one is in a game. */
    boolean takesFirstSix(Player player, boolean six) {
        boolean first = LineCutIn.atRoll(said, six, silent.test(player));
        if (first) {
            said.add(LineCutIn.Line.SIX);
        }
        return first;
    }

    /** Does the guardian of this player come for a six? */
    boolean guardianComes(Player player) {
        return Guardian.on() && !silent.test(player) && watch.comesForSix(player.color());
    }

    boolean hasCapture(PlayerColor attacker) {
        return Quality.scenes() && CaptureCutIn.hasScene(captureShown, attacker);
    }

    /** Will the next capture scene be the slow one? */
    boolean isNextCaptureSlow() {
        return CaptureCutIn.isSlow(captureShown);
    }

    void countCapture(PlayerColor attacker) {
        captureShown.add(attacker);
    }

    /** Is this the first bad surprise of the game? Then the hunt is shown. */
    boolean takesHunt(Surprise surprise) {
        boolean first = !huntShown && !SurpriseCard.isGood(surprise);
        huntShown |= first;
        return first;
    }

    // ------------------------------------------------------------------ the scenes; done runs after each

    /** The first new game on a board begins with a flight over it. False if there is none. */
    boolean flyIn(Runnable done) {
        return flight.play(Settings.board(), game.board().size(), done);
    }

    /** The flight over this board, also if it was seen before. */
    void fly(Runnable done) {
        flight.show(Settings.board(), game.board().size(), done);
    }

    /** With teams the four men face each other first, two against two; else {@code done} runs at once. */
    void presentTeams(Runnable done) {
        List<Player> all = game.players();
        if (!game.teams().areOn()) {
            done.run();
            return;
        }
        boardView.setAmbient(false);
        teamScene.face(List.of(all.get(0), all.get(2), all.get(1), all.get(3)), () -> {
            boardView.setAmbient(true);
            done.run();
        });
    }

    void playTeamWon(Player first, Player second, Runnable done) {
        boardView.hideTip();
        boardView.hold(true);
        teamScene.won(first, second, () -> {
            boardView.hold(false);
            done.run();
        });
    }

    void playCapture(PlayerColor attacker, PlayerColor victim, boolean slow, Runnable done) {
        if (old.getAsBoolean()) {
            done.run();
        } else {
            overTheBoard(after -> cutIn.play(attacker, victim, slow, after), done);
        }
    }

    /** The player says a line over the board. Computers at Turbo speed don't stop for it. */
    void speak(Player player, LineCutIn.Line line, Runnable done) {
        if (silent.test(player) || old.getAsBoolean()) {
            done.run();
        } else {
            overTheBoard(after -> lineCutIn.play(player.color(), line, after), done);
        }
    }

    void playGuardian(PlayerColor color, Runnable done) {
        if (old.getAsBoolean()) {
            done.run();
        } else {
            overTheBoard(after -> guardian.play(color, after), done);
        }
    }

    /** All four guardians, one after the other. */
    void playGuardians(Runnable done) {
        guardians(0, done);
    }

    private void guardians(int from, Runnable done) {
        PlayerColor[] colors = PlayerColor.values();
        if (from == colors.length) {
            done.run();
        } else {
            playGuardian(colors[from], () -> guardians(from + 1, done));
        }
    }

    /** The guardian comes and brings its power. */
    void playPower(Player player, Power power, Runnable done) {
        if (Guardian.on() && !silent.test(player)) {
            overTheBoard(after -> guardian.play(power.color(), power, after), done);
        } else {
            done.run();
        }
    }

    void playFilm(FilmScene.Film which, Runnable done) {
        if (old.getAsBoolean()) {
            done.run();
        } else {
            overTheBoard(after -> film.play(which, after), done);
        }
    }

    /** The board stands still while a scene plays over it. */
    private void overTheBoard(Consumer<Runnable> scene, Runnable done) {
        holdBoard();
        scene.accept(() -> {
            boardView.hold(false);
            done.run();
        });
    }

    private void holdBoard() {
        watch.sceneShown();
        boardView.hideTip();
        boardView.hold(true);
    }

    // ------------------------------------------------------------------ the last duel

    /** The board stands still until the duel is decided. */
    void openDuel(Player left, Player right, Question question, Runnable done) {
        holdBoard();
        said.add(LineCutIn.Line.TURN); // one scene after the other would be too much
        duel.open(left, right, question, game.duel()::canAnswer, silent.test(left) && silent.test(right), done);
    }

    void pressDuel(int number, boolean right) {
        if (duel.isOpen()) {
            duel.press(number, right);
        }
    }

    void answerDuel(Player player, int chosen, boolean correct) {
        duel.answered(player, chosen, correct);
    }

    void computerInDuel(Player player, int millis, int chosen) {
        duel.computerWill(player, millis, chosen);
    }

    void finishDuel(Player winner, Runnable done) {
        duel.finish(winner, () -> {
            boardView.hold(false);
            done.run();
        });
    }
}
