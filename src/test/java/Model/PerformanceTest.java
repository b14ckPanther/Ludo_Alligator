package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;

/** Speed and capacity (PER-3, PER-4), with the limits from the SRS. */
class PerformanceTest {
    @TempDir
    Path dir;

    private Path historyWith(int games) throws Exception {
        StringBuilder csv = new StringBuilder(CsvHistoryRepository.HEADER + "," + CsvHistoryRepository.EXTRA_HEADER + "\r\n");
        for (int i = 1; i <= games; i++) {
            csv.append(i).append(",medium,13/12/2026;12:00:00,Aya,Nour,Lama,Sleeman,00:20:00,")
                    .append("red,green,yellow,blue,no,yes,no,no\r\n");
        }
        Path file = dir.resolve("history.csv");
        Files.writeString(file, csv, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void tenThousandGamesAreReadWellUnderTwoSeconds() throws Exception {
        Path file = historyWith(10_000);
        List<GameRecord> all = assertTimeout(Duration.ofSeconds(2), () -> new CsvHistoryRepository(file).findAll());
        assertEquals(10_000, all.size());
    }

    @Test
    void savingAGameTakesLessThanASecondWithTenThousandGames() throws Exception {
        CsvHistoryRepository repo = new CsvHistoryRepository(historyWith(10_000));
        GameRecord record = new GameRecord(0, LocalDateTime.now(), Difficulty.HARD, 1500, List.of("Aya", "Lama"));
        GameRecord saved = assertTimeout(Duration.ofSeconds(1), () -> repo.save(record));
        assertEquals(10_001, saved.id());
    }

    @Test
    void aBankOfAThousandQuestionsIsReadAndSavedQuickly() throws Exception {
        // The first time SQLite is opened, its driver unpacks and loads its own small program
        // (once per run of Java; on Windows the virus scanner may check it first, which can take
        // seconds). That happens before the game window opens, so it is done here before the
        // clock starts: the limits below are for reading and saving the questions.
        DriverManager.getConnection("jdbc:sqlite::memory:").close();
        // a thousand questions in the old file, moved into a new database on the first start
        EncryptedQuestionRepository old = new EncryptedQuestionRepository(dir.resolve("questions.dat"));
        List<Question> bank = new ArrayList<>();
        for (int i = 1; i <= 999; i++) {
            bank.add(new Question(i, QuestionLevel.values()[i % 3], "Testing", "Question number " + i + "?",
                    List.of("A", "B", "C", "D"), i % 4));
        }
        old.write(bank);
        SqliteQuestionRepository repo = new SqliteQuestionRepository(dir.resolve("questions.db"), dir.resolve("questions.dat"));
        assertTimeout(Duration.ofSeconds(3), repo::createIfMissing);
        assertEquals(999, assertTimeout(Duration.ofSeconds(1), repo::findAll).size());
        Question added = assertTimeout(Duration.ofSeconds(1),
                () -> repo.save(new Question(0, QuestionLevel.EASY, "Testing", "The 1000th?", List.of("A", "B", "C", "D"), 0)));
        assertEquals(1000, added.id());
    }

    @Test
    void aWholeGameIsPlayedQuickly() {
        // the rules themselves never slow the game down: a full 4-player Hard game in well under a second
        assertTimeout(Duration.ofSeconds(1), () -> {
            Random random = new Random(11);
            GameConfig config = GameConfig.builder().difficulty(Difficulty.HARD)
                    .seat("Aya", PlayerColor.RED, true).seat("Nour", PlayerColor.GREEN, true)
                    .seat("Lama", PlayerColor.YELLOW, true).seat("Sleeman", PlayerColor.BLUE).build();
            Game game = new Game(config, BoardFactory.create(Difficulty.HARD, random), random);
            game.useQuestions(new QuestionDeck(DefaultQuestions::all, random));
            ComputerPlayer bot = new ComputerPlayer(random);
            game.start();
            while (game.phase() != TurnPhase.GAME_OVER) {
                switch (game.phase()) {
                    case ROLL -> game.roll();
                    case CHOOSE_MOVE -> game.play(bot.chooseMove(game, game.legalMoves()));
                    case ANSWER_QUESTION -> game.answer(bot.answer(game.currentQuestion()));
                    case CHOOSE_PUSH_TARGET -> game.pushBack(bot.choosePushTarget(game.pushTargets()));
                    default -> throw new IllegalStateException(game.phase().toString());
                }
            }
            assertEquals(4, game.ranking().size());
        });
    }
}
