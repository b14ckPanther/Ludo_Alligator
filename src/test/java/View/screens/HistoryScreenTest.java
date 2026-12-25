package View.screens;

import Model.CsvHistoryRepository;
import Model.Difficulty;
import Model.GameRecord;
import Model.PlayerColor;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.accessibility.AccessibleContext;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The game history (P-HIS-1, PER-3): the numbers on top, the filter, the list and its speed. */
class HistoryScreenTest {
    private static boolean effectsWereOn;
    private int back;

    @BeforeAll
    static void quiet() {
        System.setProperty("java.awt.headless", "true");
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
    }

    @AfterAll
    static void soundBack() {
        Sfx.get().setEffectsOn(effectsWereOn);
    }

    private static GameRecord game(int id, Difficulty level, long seconds, String... places) {
        List<PlayerColor> colors = new ArrayList<>();
        List<Boolean> computers = new ArrayList<>();
        for (int i = 0; i < places.length; i++) {
            colors.add(PlayerColor.values()[i]);
            computers.add(places[i].startsWith("Computer"));
        }
        return new GameRecord(id, LocalDateTime.of(2026, 12, 1, 12, 0).plusDays(id), level, seconds,
                List.of(places), colors, computers);
    }

    /** Four games, newest first: Aya wins two, the shortest is 5 minutes. */
    private static List<GameRecord> few() {
        return List.of(
                game(4, Difficulty.HARD, 1800, "Aya", "Computer 1"),
                game(3, Difficulty.EASY, 300, "Lama", "Aya", "Nour"),
                game(2, Difficulty.MEDIUM, 1200, "Aya", "Lama", "Nour", "Sleeman"),
                game(1, Difficulty.EASY, 900, "Nour", "Aya"));
    }

    private HistoryScreen screen(List<GameRecord> records) {
        HistoryScreen s = new HistoryScreen(records, () -> back++);
        s.setSize(1400, 870);
        layOut(s);
        return s;
    }

    private static void layOut(java.awt.Container c) {
        c.doLayout();
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof java.awt.Container kc) {
                layOut(kc);
            }
        }
    }

    @Test
    void statsCountGamesAverageWinnerAndFastest() {
        HistoryStats s = HistoryStats.of(few());
        assertEquals(4, s.games());
        assertEquals((1800 + 300 + 1200 + 900) / 4, s.average());
        assertEquals("Aya", s.topWinner());
        assertEquals(2, s.topWins());
        assertEquals(PlayerColor.RED, s.winnerColor());
        assertEquals(300, s.fastest());
    }

    @Test
    void statsWithoutGamesAreEmpty() {
        HistoryStats s = HistoryStats.of(List.of());
        assertEquals(0, s.games());
        assertNull(s.topWinner());
        assertEquals(-1, s.fastest());
    }

    @Test
    void aTieInWinsGoesToWhoGotThereFirst() {
        List<GameRecord> tie = List.of(
                game(2, Difficulty.EASY, 60, "Lama", "Aya"),
                game(1, Difficulty.EASY, 60, "Aya", "Lama"));
        assertEquals("Aya", HistoryStats.of(tie).topWinner());
    }

    @Test
    void tilesAndListFollowTheFilter() {
        HistoryScreen s = screen(few());
        assertEquals(4, s.rowCount());
        assertEquals("4", s.tileText(0));
        assertEquals("Aya, 2 wins", s.tileText(2));
        assertEquals("05:00", s.tileText(3));
        assertEquals("Showing all 4 games", s.statusLine());

        s.filterBy(Optional.of(Difficulty.EASY));
        assertEquals(2, s.rowCount());
        assertEquals("2", s.tileText(0));
        assertEquals("Showing 2 easy games of 4", s.statusLine());

        s.filterBy(Optional.empty());
        assertEquals(4, s.rowCount());
    }

    @Test
    void statusLineSaysHowManyGamesAreShown() {
        assertEquals("No games saved yet", HistoryScreen.statusText(0, 0, Optional.empty()));
        assertEquals("Showing the only game", HistoryScreen.statusText(1, 1, Optional.empty()));
        assertEquals("No hard games out of 3", HistoryScreen.statusText(0, 3, Optional.of(Difficulty.HARD)));
        assertEquals("Showing 1 medium game of 3", HistoryScreen.statusText(1, 3, Optional.of(Difficulty.MEDIUM)));
        assertEquals("Showing all 10,000 games", HistoryScreen.statusText(10_000, 10_000, Optional.empty()));
        assertEquals("10,000", HistoryScreen.count(10_000));
    }

    @Test
    void emptyHistoryShowsDashes() {
        HistoryScreen s = screen(List.of());
        assertEquals(0, s.rowCount());
        assertEquals("0", s.tileText(0));
        assertEquals("-", s.tileText(1));
        assertEquals("-", s.tileText(2));
        paint(s); // the empty picture paints without trouble
    }

    @Test
    void everyGameHasAnAccessibleNameWithTheWinnerFirst() {
        HistoryScreen s = screen(few());
        assertTrue(s.rowName(0).startsWith("Game 4, won by Aya."), s.rowName(0));
        assertTrue(s.rowName(0).contains("Hard"));
        assertTrue(s.rowName(0).contains("2nd Computer 1 (computer)"));
        AccessibleContext list = s.listComponent().getAccessibleContext();
        assertEquals(4, list.getAccessibleChildrenCount());
        assertEquals(s.rowName(1), list.getAccessibleChild(1).getAccessibleContext().getAccessibleName());
        assertNotNull(Find.named(s, "Filter by difficulty").stream().findFirst().orElse(null));
    }

    @Test
    void theNewestGameIsOnTop(@TempDir Path folder) {
        CsvHistoryRepository history = new CsvHistoryRepository(folder.resolve("history.csv"));
        for (int day : new int[] {2, 3, 1}) { // not saved in the order of their dates
            history.save(game(day, Difficulty.EASY, 60, "Day" + day, "Aya"));
        }
        HistoryScreen s = screen(history.findAll());
        assertEquals(3, s.rowCount());
        for (int row = 0; row < 3; row++) {
            assertTrue(s.rowName(row).contains("won by Day" + (3 - row)), s.rowName(row));
        }
    }

    @Test
    void escapeGoesBack() {
        HistoryScreen s = screen(few());
        Object key = s.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ESCAPE"));
        assertNotNull(key);
        s.getActionMap().get(key).actionPerformed(null);
        assertEquals(1, back);
    }

    @Test
    void tenThousandGamesOpenAndPaintWellUnderTwoSeconds() {
        List<GameRecord> many = new ArrayList<>();
        Difficulty[] levels = Difficulty.values();
        for (int i = 10_000; i >= 1; i--) {
            many.add(game(i, levels[i % 3], 600 + i % 900, "Aya", "Lama", "Nour", "Computer 1"));
        }
        HistoryScreen s = assertTimeout(Duration.ofSeconds(2), () -> {
            HistoryScreen made = screen(many);
            paint(made);
            return made;
        });
        assertEquals(10_000, s.rowCount());
        // scrolling to the end and painting again stays fast too
        assertTimeout(Duration.ofSeconds(1), () -> {
            for (int i = 0; i < 20; i++) {
                s.scrollPane().getVerticalScrollBar().setValue(i * 40_000);
                paint(s);
            }
        });
    }

    private static void paint(HistoryScreen s) {
        BufferedImage img = new BufferedImage(s.getWidth(), s.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        s.paint(g);
        g.dispose();
    }
}
