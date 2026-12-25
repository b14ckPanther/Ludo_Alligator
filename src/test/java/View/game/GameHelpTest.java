package View.game;

import Model.Board;
import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Move;
import Model.Piece;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What helps the player during a turn: whose turn it is, which pieces can move and where to (P-DIC-1, P-DIC-8, P-CTL-3). */
class GameHelpTest {

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    private static Game game(Difficulty level) {
        GameConfig config = GameConfig.builder().difficulty(level)
                .seat("Lama", PlayerColor.RED).seat("Aya", PlayerColor.GREEN).build();
        return new Game(config, BoardFactory.create(level, new Random(4)), new Random(4));
    }

    private static BufferedImage card(Player player) {
        TurnCard card = new TurnCard(() -> player);
        card.setSize(360, 96);
        BufferedImage image = new BufferedImage(360, 96, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        card.paint(g);
        g.dispose();
        return image;
    }

    private static boolean differ(BufferedImage a, BufferedImage b, Rectangle where) {
        for (int y = where.y; y < where.y + where.height; y++) {
            for (int x = where.x; x < where.x + where.width; x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Player player(String name, PlayerColor color) {
        PlayerColor other = color == PlayerColor.BLUE ? PlayerColor.RED : PlayerColor.BLUE;
        GameConfig config = GameConfig.builder().difficulty(Difficulty.EASY).seat(name, color).seat("Other", other).build();
        return new Game(config, BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1)).players().stream()
                .filter(p -> p.color() == color).findFirst().orElseThrow();
    }

    @Test
    void theTurnCardShowsTheNameAndTheColor() {
        BufferedImage lama = card(player("Lama", PlayerColor.RED));
        Rectangle name = new Rectangle(100, 42, 240, 22);
        Rectangle edge = new Rectangle(8, 20, 8, 50);
        assertFalse(differ(lama, card(player("Lama", PlayerColor.RED)), new Rectangle(360, 96)), "the same player");
        BufferedImage nour = card(player("Nour", PlayerColor.RED));
        assertTrue(differ(lama, nour, name), "another name");
        assertFalse(differ(lama, nour, edge), "but the same color");
        int red = lama.getRGB(110, 11);
        int blue = card(player("Lama", PlayerColor.BLUE)).getRGB(110, 11);
        assertTrue((red >> 16 & 255) > (blue >> 16 & 255), "more red on the card of Red");
        assertTrue((blue & 255) > (red & 255), "more blue on the card of Blue");
    }

    /** Only the rings and the way, on an empty picture. */
    private static BufferedImage hints(BoardView view) {
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        new HintPainter(view).paintHighlights(g);
        g.dispose();
        return image;
    }

    private static boolean painted(BufferedImage image, Shape where) {
        Rectangle r = where.getBounds().intersection(new Rectangle(image.getWidth(), image.getHeight()));
        for (int y = r.y; y < r.y + r.height; y++) {
            for (int x = r.x; x < r.x + r.width; x++) {
                if (image.getRGB(x, y) >>> 24 > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void aPieceThatCanMoveGlowsAndShowsWhereItGoes() {
        Game game = game(Difficulty.EASY);
        BoardView view = new BoardView(game);
        view.setSize(1000, 800);
        // the first mouse move finds the places of the squares
        view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0, 0, 1, 1, 0, false));
        Piece piece = game.players().get(0).pieces().get(0);
        Piece still = game.players().get(0).pieces().get(1);
        Move move = new Move(piece, -1, 6);
        Point2D.Double from = view.pointOf(piece);
        Point2D.Double to = view.routePoint(piece, 6);
        Shape target = view.disc(to.x, to.y, 0.36);

        assertFalse(painted(hints(view), new Rectangle(1000, 800)), "nothing glows before the roll");
        view.setMovable(List.of(move));
        BufferedImage glow = hints(view);
        assertTrue(painted(glow, view.disc(from.x, from.y, 0.3)), "the piece glows");
        Point2D.Double other = view.pointOf(still);
        assertFalse(painted(glow, view.disc(other.x, other.y, 0.1)), "a piece that can't move doesn't");
        assertFalse(painted(glow, target), "the target waits until a piece is chosen");
        view.chooseNext(1);
        assertTrue(painted(hints(view), target), "the square it goes to is marked");
    }

    @Test
    void everySquareOfEveryLevelIsExplained() {
        for (Difficulty level : Difficulty.values()) {
            Board board = BoardFactory.create(level, new Random(4));
            for (Square square : board.track()) {
                assertFalse(SquareGuide.title(square).isBlank(), level + " " + square.type());
                assertFalse(SquareGuide.text(square).isBlank(), level + " " + square.type());
            }
        }
        int easy = new BoardKey(Difficulty.EASY).getPreferredSize().height;
        int hard = new BoardKey(Difficulty.HARD).getPreferredSize().height;
        assertEquals(2 * 40, hard - easy, "questions and surprises have two more lines in the key");
    }
}
