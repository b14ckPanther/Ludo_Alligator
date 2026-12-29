package Controller;

import Model.AdminAccountStore;
import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.CsvHistoryRepository;
import Model.DataFiles;
import Model.Difficulty;
import Model.SqliteQuestionRepository;
import Model.Game;
import Model.GameConfig;
import Model.GameRecord;
import Model.GameStory;
import Model.HistoryRepository;
import Model.Alligator;
import Model.Hunt;
import Model.Player;
import Model.QuestionDeck;
import Model.SavedGame;
import Model.SavedGameStore;
import Model.Scar;
import Model.ScarStore;
import Model.Wounds;
import View.GamePicture;
import View.MainFrame;
import View.game.GameScreen;
import View.game.HuntScreen;
import View.screens.HistoryScreen;
import View.screens.HomeScreen;
import View.screens.HowToPlayScreen;
import View.screens.MangaScreen;
import View.screens.PictureScreen;
import View.screens.ResultsScreen;
import View.screens.SetupScreen;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Moves between the screens. Each screen gets callbacks for its buttons,
 * so the screens don't know about each other.
 */
public final class AppController {
    /** Home is drawn before the first-launch files are made. */
    private static final int DATA_DELAY_MS = 1000;

    private final MainFrame frame;
    private final Random random = new Random();
    private final HistoryRepository history = new CsvHistoryRepository(DataFiles.historyFile());
    private final SqliteQuestionRepository questions =
            new SqliteQuestionRepository(DataFiles.questionsDatabase(), DataFiles.questionsFile());
    private final SavedGameStore savedGames = new SavedGameStore(DataFiles.savedGameFile());
    private final AutoSave autoSave = new AutoSave(savedGames);
    private final AdminController admin;
    private final ScarStore scars = new ScarStore(DataFiles.scarsFile());
    /** Who wounded the alligator in the hunt that is played now, or null. */
    private Wounds wounds;
    private final TourController tour;
    private final ShowController show;
    /** Leaves the game that is played now, when the talk jumps to another moment. */
    private Runnable leaveGame = () -> { };
    /** The best moments of the game that is played now, for the page at its end. */
    private GameStory story;
    private GameConfig lastConfig;
    private GameConfig lastTeam;
    private Alligator lastAlligator;

    public AppController(MainFrame frame) {
        this.frame = frame;
        this.admin = new AdminController(frame::showScreen, questions,
                new AdminAccountStore(DataFiles.adminFile()), this::showHome);
        this.tour = new TourController(frame, frame::showScreen, this::deck, this::showHome);
        this.show = new ShowController(frame, frame::showScreen, this::deck, this::showHome);
        frame.offerMoments(moment -> showMoment(() -> show.open(moment)), extra -> showMoment(() -> show.open(extra)));
        // Leave in "Leave Ludo?" (Exit, the close button, Cmd+Q) closes the game
        frame.setExitAction(this::exit);
        frame.takePictures(() -> frame.screen() instanceof HomeScreen, this::openPicture);
        Timer later = new Timer(DATA_DELAY_MS, e -> makeDataFiles());
        later.setRepeats(false);
        later.start();
    }

    /**
     * First launch: makes the question bank and the default admin account (SRS 2.1.8). It is slow, so it
     * runs on a side thread once Home is on the screen: loading the database library also holds up the
     * first text Java draws. A screen that needs the data earlier makes it itself.
     */
    private void makeDataFiles() {
        Thread files = new Thread(() -> {
            try {
                questions.createIfMissing();
                admin.createAccountIfMissing();
            } catch (RuntimeException e) {
                // the game still opens; the problem is shown when a question is needed
            }
        }, "first-launch");
        files.setDaemon(true);
        files.start();
    }

    /** Home; with a game that was left in the middle it offers to go on with it. */
    public void showHome() {
        autoSave.leave();
        show.stop();
        keepScars();
        HomeScreen home = new HomeScreen(this::showSetup, this::showGuide, this::showHistory, admin::showSignIn,
                frame::requestExit);
        home.whenLookChanges(this::showHome);
        home.whenHunt(this::showHuntSetup);
        home.remember(scars.load());
        home.whenTour(tour::open);
        home.whenReset(tour::open);
        savedGames.load().ifPresent(saved -> home.offerSaved(saved, () -> continueGame(saved)));
        frame.showScreen(home);
    }

    /** The talk: from whatever is on the screen to this moment. A running game is kept for Continue. */
    private void showMoment(Runnable open) {
        autoSave.leave();
        leaveGame.run();
        keepScars();
        leaveGame = () -> { };
        tour.stop();
        open.run();
    }

    /** Goes on with the saved game. If its values don't fit together it is removed, and Home is shown without it. */
    private void continueGame(SavedGame saved) {
        Game game;
        try {
            game = restored(saved);
        } catch (RuntimeException e) {
            savedGames.delete();
            showHome();
            return;
        }
        goOn(saved, game);
    }

    private void goOn(SavedGame saved, Game game) {
        GameConfig.Builder again = GameConfig.builder().saved().difficulty(saved.difficulty()).powers(saved.powers() != null)
                .blitz(saved.isBlitz()).teams(saved.teams());
        saved.seats().forEach(s -> again.seat(s.name(), s.color(), s.computer(), s.style()));
        lastConfig = again.build();
        open(game, false, GameController::goOn);
    }

    /** A picture was dropped on Home. It is read on a side thread, because it can be big. */
    void openPicture(File file) {
        Thread reader = new Thread(() -> {
            BufferedImage picture;
            try {
                picture = GamePicture.read(file);
            } catch (IOException | RuntimeException e) {
                picture = null; // not a picture, or a damaged one
            }
            BufferedImage found = picture;
            SavedGame inside = picture == null ? null : GamePicture.gameIn(picture).orElse(null);
            SwingUtilities.invokeLater(() -> {
                if (frame.screen() instanceof HomeScreen) {
                    frame.showScreen(pictureScreen(found, inside));
                }
            });
        }, "open-picture");
        reader.setDaemon(true);
        reader.start();
    }

    private PictureScreen pictureScreen(BufferedImage picture, SavedGame inside) {
        Game game = null;
        if (inside != null) {
            try {
                game = restored(inside);
            } catch (RuntimeException e) {
                // the values don't fit together: like a picture without a game
            }
        }
        if (game == null) {
            return PictureScreen.withoutGame(picture, this::showHome);
        }
        Game ready = game;
        return PictureScreen.of(picture, inside, savedGames.load().isPresent(), () -> goOn(inside, ready), this::showHome);
    }

    private Game restored(SavedGame saved) {
        return Game.restore(saved, saved.difficulty() == Difficulty.EASY && saved.duel() == null ? null : deck(), random);
    }

    /** The deck reads the bank on every draw, so admin changes count in the next question. */
    private QuestionDeck deck() {
        return new QuestionDeck(questions::findAll, random);
    }

    /** Opens the guide for new players (US-16). */
    public void showGuide() {
        frame.showScreen(new HowToPlayScreen(this::showHome, this::showSetup));
    }

    /** Opens the setup screen, filled with the last game's players if there was one. */
    public void showSetup() {
        frame.showScreen(new SetupScreen(lastConfig, this::startGame, this::showHome));
    }

    public void showHuntSetup() {
        frame.showScreen(SetupScreen.forHunt(lastTeam, lastAlligator, this::startHunt, this::showHome));
    }

    /** The Hunt is a mode of its own: it is not saved and doesn't go to the game history. */
    void startHunt(GameConfig team) {
        startHunt(team, null);
    }

    /** @param alligator the player who is the alligator, or null */
    void startHunt(GameConfig team, Alligator alligator) {
        lastTeam = team;
        lastAlligator = alligator;
        keepScars();
        Hunt hunt = new Hunt(team.seats(), deck(), random);
        hunt.allowBetrayal();
        if (team.seats().stream().anyMatch(s -> !s.computer())) {
            hunt.allowTurningBack();
        }
        if (alligator != null) {
            hunt.playedBy(alligator);
        }
        wounds = new Wounds();
        hunt.addListener(wounds);
        List<Scar> before = scars.load();
        HuntController controller = new HuntController(hunt, new ComputerPlayer(random), this::showHome,
                () -> startHunt(team, alligator));
        HuntScreen screen = new HuntScreen(hunt, frame, controller);
        controller.attach(screen);
        leaveGame = controller::leave;
        frame.showScreen(screen, () -> controller.begin(() -> {
            if (!before.isEmpty()) {
                screen.remember(before);
            }
        }));
    }

    /** The hunt is over or left: from now on the alligator has the scars of this one. Without a hit the old ones stay. */
    private void keepScars() {
        List<Scar> made = wounds == null ? List.of() : wounds.scars();
        wounds = null;
        if (!made.isEmpty()) {
            try {
                scars.save(made);
            } catch (UncheckedIOException e) {
                // only the scars are lost, that is no reason to stop anybody
            }
        }
    }

    /** Called by the setup screen with a config that already passed the checks. */
    public void startGame(GameConfig config) {
        lastConfig = config;
        Game game = new Game(config, BoardFactory.create(config.difficulty(), random), random);
        QuestionDeck deck = deck();
        if (config.difficulty() != Difficulty.EASY) {
            game.useQuestions(deck);
        }
        if (config.blitz() || config.powers()) {
            game.allowDuel(deck);
        }
        open(game, true, c -> c.start(random));
    }

    /** Shows the game screen and saves the game from now on; {@code begin} runs once the screen is there. */
    private void open(Game game, boolean fromTheStart, Consumer<GameController> begin) {
        autoSave.follow(game);
        story = new GameStory(game, fromTheStart);
        GameController controller = new GameController(game, new ComputerPlayer(random),
                this::showHome, this::showResults);
        GameScreen screen = new GameScreen(game, frame, controller);
        controller.attach(screen);
        leaveGame = controller::stop;
        frame.showScreen(screen, () -> begin.accept(controller));
    }

    /**
     * Saves a finished game to the history (P-END-4) and shows the results
     * (P-END-3). If saving fails the results are still shown, with the error
     * under them (P-END-5).
     */
    public void showResults(Game game) {
        ResultsScreen results = results(game, history, this::playAgain, this::showHome);
        GameStory told = story;
        results.offerPage(() -> frame.showScreen(new MangaScreen(told, places(game), game.clock().elapsedMillis() / 1000,
                game.teams().areOn(), this::playAgain, () -> frame.showScreen(results))));
        frame.showScreen(results);
    }

    static ResultsScreen results(Game game, HistoryRepository history, Runnable playAgain, Runnable showHome) {
        List<ResultsScreen.Place> places = places(game);
        long seconds = game.clock().elapsedMillis() / 1000;
        ResultsScreen screen = new ResultsScreen(places, seconds, playAgain, showHome);
        try {
            GameRecord saved = history.save(GameRecord.of(game, LocalDateTime.now()));
            screen.setMessage("Game time " + CsvHistoryRepository.formatDuration(seconds)
                    + ". Saved to the history as game #" + saved.id() + ".", false);
        } catch (RuntimeException e) {
            screen.setMessage("The game couldn't be saved to the history. " + e.getMessage(), true);
        }
        return screen;
    }

    static List<ResultsScreen.Place> places(Game game) {
        List<ResultsScreen.Place> places = new ArrayList<>();
        for (Player p : game.ranking()) {
            places.add(new ResultsScreen.Place(p.rank(), p.name(), p.color(), p.isComputer()));
        }
        return places;
    }

    /** Opens the list of saved games (P-HIS-1). */
    public void showHistory() {
        frame.showScreen(new HistoryScreen(history.findAll(), this::showHome));
    }

    /** Starts a new game with the same players, colors and difficulty. */
    public void playAgain() {
        if (lastConfig != null) {
            startGame(lastConfig);
        } else {
            showSetup();
        }
    }

    public void exit() {
        keepScars();
        autoSave.leave();
        frame.dispose();
        System.exit(0);
    }
}
