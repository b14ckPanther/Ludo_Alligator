import Controller.AppController;
import Model.BoardFactory;
import Model.CsvHistoryRepository;
import Model.DataFiles;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.GameRecord;
import Model.PlayerColor;
import Model.TurnPhase;
import View.MainFrame;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * T1.14: checks that the jar works on the computer it runs on.
 * Used by the GitHub workflow on Windows, macOS and Linux (T3.15), and can be run by hand:
 *
 *   javac -cp Ludo_Alligator.jar -d classes JarSmokeTest.java
 *   java -cp Ludo_Alligator.jar;classes JarSmokeTest      (Windows, use : on macOS)
 *
 * It plays games with the rules from the jar, saves one through the real
 * screens into data/history.csv next to the jar, checks the file and takes
 * screenshots of Home, Results and History.
 */
public class JarSmokeTest {
    private static int failures;

    public static void main(String[] args) throws Exception {
        System.out.println("OS:   " + System.getProperty("os.name") + " " + System.getProperty("os.version"));
        System.out.println("Java: " + System.getProperty("java.version"));
        Path history = DataFiles.historyFile();
        System.out.println("History file: " + history.toAbsolutePath());
        Files.deleteIfExists(history);

        // 1. the rules: 50 games with 2, 3 and 4 players must all end with a full ranking
        int ended = 0;
        for (int i = 0; i < 50; i++) {
            Game g = playToTheEnd(2 + i % 3, i);
            if (g.phase() == TurnPhase.GAME_OVER && g.ranking().size() == g.players().size()) {
                ended++;
            }
        }
        check("50 games end with a full ranking (" + ended + "/50)", ended == 50);

        // 2. the screens and saving
        MainFrame[] frame = new MainFrame[1];
        AppController[] app = new AppController[1];
        long homeStart = System.nanoTime();
        SwingUtilities.invokeAndWait(() -> {
            frame[0] = new MainFrame();
            app[0] = new AppController(frame[0]);
            app[0].showHome();
            frame[0].setVisible(true);
        });
        SwingUtilities.invokeAndWait(() -> { });
        long homeMillis = (System.nanoTime() - homeStart) / 1_000_000;
        check("PER-1: Home screen shown in " + homeMillis + " ms (limit 5000)", homeMillis < 5000);
        Thread.sleep(2500);
        screenshot(frame[0], "1-home.png");

        // every picture of the setup screen must be found inside the jar too
        boolean painted = true;
        try {
            SwingUtilities.invokeAndWait(() -> app[0].showSetup());
            Thread.sleep(2500);
            SwingUtilities.invokeAndWait(() -> {
                BufferedImage picture = new BufferedImage(frame[0].getWidth(), frame[0].getHeight(),
                        BufferedImage.TYPE_INT_RGB);
                frame[0].getContentPane().paint(picture.createGraphics());
            });
        } catch (java.lang.reflect.InvocationTargetException e) {
            System.out.println("  " + e.getCause());
            painted = false;
        }
        check("Setup screen is painted with all its pictures", painted);
        screenshot(frame[0], "1b-setup.png");

        Game finished = playToTheEnd(4, 99);
        SwingUtilities.invokeAndWait(() -> app[0].showResults(finished));
        Thread.sleep(2500);
        screenshot(frame[0], "2-results.png");

        SwingUtilities.invokeAndWait(() -> app[0].showHistory());
        Thread.sleep(1500);
        screenshot(frame[0], "3-history.png");

        // 3. the file next to the jar
        check("history.csv was made next to the jar", Files.exists(history));
        check("first launch made the question bank and the admin account",
                Files.exists(DataFiles.questionsDatabase()) && Files.exists(DataFiles.adminFile()));
        if (Files.exists(history)) {
            String text = Files.readString(history, StandardCharsets.UTF_8);
            String[] lines = text.split("\r\n");
            System.out.print(text);
            check("header starts with the exact course header, then the DB-2 columns",
                    lines[0].equals(CsvHistoryRepository.HEADER + "," + CsvHistoryRepository.EXTRA_HEADER));
            check("one game row, starting with game number 1", lines.length == 2 && lines[1].startsWith("1,easy,"));
            check("lines end with CRLF", text.endsWith("\r\n") && text.replace("\r\n", "").indexOf('\n') < 0);
        }

        // 4. speed with a long history (PER-3, PER-4): 10,000 games in a separate file
        Path big = Files.createTempFile("history-10000", ".csv");
        StringBuilder csv = new StringBuilder(CsvHistoryRepository.HEADER + "," + CsvHistoryRepository.EXTRA_HEADER + "\r\n");
        for (int i = 1; i <= 10_000; i++) {
            csv.append(i).append(",medium,13/12/2026;12:00:00,Aya,Nour,Lama,Sleeman,00:20:00,red,green,yellow,blue,no,yes,no,no\r\n");
        }
        Files.writeString(big, csv, StandardCharsets.UTF_8);
        long t = System.nanoTime();
        CsvHistoryRepository bigRepo = new CsvHistoryRepository(big);
        SwingUtilities.invokeAndWait(() -> frame[0].showScreen(new View.screens.HistoryScreen(bigRepo.findAll(), () -> { })));
        SwingUtilities.invokeAndWait(() -> { });
        long historyMillis = (System.nanoTime() - t) / 1_000_000;
        check("PER-3: history screen with 10,000 games in " + historyMillis + " ms (limit 2000)", historyMillis < 2000);
        t = System.nanoTime();
        bigRepo.save(GameRecord.of(finished, java.time.LocalDateTime.now()));
        long saveMillis = (System.nanoTime() - t) / 1_000_000;
        check("PER-3: saving a game after 10,000 games in " + saveMillis + " ms (limit 1000)", saveMillis < 1000);
        Files.deleteIfExists(big);

        SwingUtilities.invokeAndWait(() -> frame[0].dispose());
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : failures + " CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static Game playToTheEnd(int players, long seed) {
        GameConfig.Builder setup = GameConfig.builder().difficulty(Difficulty.EASY);
        String[] names = {"Nour", "Lama", "Aya", "Sleeman"};
        for (int i = 0; i < players; i++) {
            setup.seat(names[i], PlayerColor.values()[i]);
        }
        Random random = new Random(seed);
        Game game = new Game(setup.build(), BoardFactory.create(Difficulty.EASY, random), random);
        game.start();
        for (int i = 0; i < 50_000 && game.phase() != TurnPhase.GAME_OVER; i++) {
            if (game.phase() == TurnPhase.ROLL) {
                game.roll();
            } else {
                game.play(game.legalMoves().get(random.nextInt(game.legalMoves().size())));
            }
        }
        return game;
    }

    private static void screenshot(MainFrame frame, String name) {
        try {
            Rectangle area = frame.getBounds();
            BufferedImage image = new Robot().createScreenCapture(area);
            ImageIO.write(image, "png", new File(name));
            System.out.println("Screenshot " + name + " " + area.width + "x" + area.height);
        } catch (Exception e) {
            System.out.println("Screenshot " + name + " not taken: " + e);
        }
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) {
            failures++;
        }
    }
}
