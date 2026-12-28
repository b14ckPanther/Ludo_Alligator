package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import View.ui.Settings;
import View.ui.Settings.Board;
import View.ui.Settings.Weather;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The weather over the board: only a look, off at first, and nothing falls inside the coffeehouse. */
class WeatherTest {
    private boolean effectsWereOn;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void quiet() {
        effectsWereOn = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
    }

    @AfterEach
    void back() {
        Sfx.get().setEffectsOn(effectsWereOn);
        Settings.setWeather(Weather.OFF);
        Settings.setBoard(Board.COURTYARD);
    }

    private static BufferedImage grey() {
        BufferedImage picture = new BufferedImage(400, 250, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setColor(new Color(130, 120, 110));
        g.fillRect(0, 0, 400, 250);
        g.dispose();
        return picture;
    }

    private static Color middle(Weather weather, Board room, int x, int y) {
        return new Color(new WeatherLook(grey(), weather, room, 0, 0, 400).picture().getRGB(x, y));
    }

    @Test
    void rainIsBlueAndSandIsOrange() {
        Color rain = middle(Weather.RAIN, Board.COURTYARD, 300, 30);
        assertTrue(rain.getBlue() > rain.getRed());
        Color sand = middle(Weather.SAND, Board.SUNSET, 300, 30);
        assertTrue(sand.getRed() > sand.getBlue() + 40);
    }

    @ParameterizedTest
    @EnumSource(value = Weather.class, names = {"RAIN", "THUNDER", "SNOW"})
    void theBoardStaysLighterThanTheWall(Weather weather) {
        for (Board room : Board.values()) {
            Color wall = middle(weather, room, 320, 30);
            Color board = middle(weather, room, 150, 170);
            assertTrue(board.getRed() > wall.getRed(), weather + " " + room);
        }
    }

    @Test
    void lightningIsNoQuickFlicker() {
        int ups = 0;
        double last = 0;
        boolean rising = false;
        for (double t = 0; t < 1.2; t += 0.01) {
            double now = WeatherLayer.flash(t);
            assertTrue(now >= 0 && now <= 1);
            boolean up = now > last + 1e-9;
            if (up && !rising) {
                ups++;
            }
            rising = up;
            last = now;
        }
        assertEquals(2, ups);
        assertEquals(0, WeatherLayer.flash(-1));
        assertEquals(0, WeatherLayer.flash(2), "and then it is dark");
    }

    @Test
    void changingGoesThroughAllOfThem() {
        WeatherLayer layer = new WeatherLayer(Weather.CHANGING, Board.COURTYARD);
        List<Weather> seen = new ArrayList<>();
        seen.add(layer.now());
        layer.begin();
        for (int i = 0; i < WeatherLayer.STAYS * WeatherLayer.ROUND.size() * 4; i++) {
            if (layer.update(0.25)) {
                assertEquals(0, layer.there());
                assertFalse(layer.isBusy(), "it waits for the colors of the room");
                layer.begin();
                assertTrue(layer.isBusy());
                seen.add(layer.now());
            }
        }
        assertEquals(WeatherLayer.ROUND, seen.subList(0, WeatherLayer.ROUND.size()));
    }

    @Test
    void theFirstWeatherWaitsForTheFlightAndTwoSecondsMore() {
        WeatherLayer layer = new WeatherLayer(Weather.RAIN, Board.COURTYARD);
        for (int i = 0; i < 100; i++) {
            assertFalse(layer.mayStart(0.1, true), "the flight is on");
        }
        double waited = 0;
        while (!layer.mayStart(0.1, false)) {
            waited += 0.1;
        }
        assertEquals(WeatherLayer.FIRST, waited, 0.15);
        assertTrue(layer.mayStart(0.1, true), "it doesn't stop again");
    }

    @Test
    void oneWeatherStays() {
        WeatherLayer layer = new WeatherLayer(Weather.SNOW, Board.SUNSET);
        layer.begin();
        for (int i = 0; i < 4000; i++) {
            assertFalse(layer.update(0.1));
        }
        assertEquals(Weather.SNOW, layer.now());
        assertEquals(1, layer.there());
    }

    private static boolean somethingFalls(Weather weather, Board room) {
        WeatherLayer layer = new WeatherLayer(weather, room);
        layer.begin();
        for (int i = 0; i < 40; i++) {
            layer.update(0.1);
        }
        BufferedImage picture = new BufferedImage(600, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        layer.paintUnder(g, 0, 0, 640);
        layer.paintOver(g, 600, 400, 130, 0.5);
        g.dispose();
        for (int y = 0; y < 400; y++) {
            for (int x = 0; x < 600; x++) {
                if (picture.getRGB(x, y) >>> 24 > 30) {
                    return true;
                }
            }
        }
        return false;
    }

    @ParameterizedTest
    @EnumSource(value = Weather.class, names = {"RAIN", "THUNDER", "SNOW", "SAND"})
    void itFallsOutsideButNotInTheCoffeehouse(Weather weather) {
        assertTrue(somethingFalls(weather, Board.COURTYARD));
        assertTrue(somethingFalls(weather, Board.SUNSET));
        assertFalse(somethingFalls(weather, Board.COFFEEHOUSE));
        assertNotNull(getClass().getResource("/sounds/" + WeatherLayer.soundOf(weather) + ".wav"));
    }

    @Test
    void itIsKeptAndOffAtFirst() {
        assertEquals(Weather.OFF, Settings.weather());
        Settings.setWeather(Weather.RAIN);
        assertEquals("RAIN", Settings.node().get("weather", ""));
    }

    /** What the board looks like after some seconds, as in a game. */
    private static int wallAfter(Weather weather, double seconds) throws Exception {
        Settings.setWeather(weather);
        BoardView[] held = {null};
        BufferedImage picture = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_RGB);
        SwingUtilities.invokeAndWait(() -> {
            Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                    .seat("Sleeman", PlayerColor.BLUE).build(), BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
            BoardView view = new BoardView(game);
            view.setWeather(Settings.weather());
            view.setSize(1280, 800);
            Graphics2D g = picture.createGraphics();
            view.paintRoom(g, 1280, 800);
            g.dispose();
            view.setAmbient(true);
            held[0] = view;
        });
        Thread.sleep((long) (seconds * 1000));
        int[] blue = {0};
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = picture.createGraphics();
            held[0].paintRoom(g, 1280, 800);
            g.dispose();
            held[0].setAmbient(false);
            for (int y = 20; y < 200; y += 10) {
                for (int x = 20; x < 800; x += 10) {
                    Color c = new Color(picture.getRGB(x, y));
                    blue[0] += c.getBlue() - c.getRed();
                }
            }
        });
        return blue[0];
    }

    @Test
    void aRealBoardTurnsBlueInTheRainAndStaysAsItIsWithout() throws Exception {
        int plain = wallAfter(Weather.OFF, 0.5);
        int rain = wallAfter(Weather.RAIN, 8);
        assertTrue(plain < 0, "the courtyard is warm");
        assertTrue(rain > plain / 4, "and blue in the rain: " + plain + " " + rain);
    }
}
