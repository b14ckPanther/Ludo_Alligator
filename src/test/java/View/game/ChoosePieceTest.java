package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.Move;
import Model.Piece;
import Model.PlayerColor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Choosing a piece with the arrow keys, also an opponent's piece that is pushed back. */
class ChoosePieceTest {
    private BoardView view;
    private Piece green;
    private Piece blue;

    @BeforeEach
    void twoPiecesOfOpponentsGlow() {
        System.setProperty("java.awt.headless", "true");
        GameConfig config = GameConfig.builder().difficulty(Difficulty.MEDIUM).seat("Lama", PlayerColor.RED, false)
                .seat("Aya", PlayerColor.GREEN, false).seat("Nour", PlayerColor.BLUE, false).build();
        Random random = new Random(3);
        Game game = new Game(config, BoardFactory.create(Difficulty.MEDIUM, random), random);
        view = new BoardView(game);
        green = game.players().get(1).pieces().get(2);
        blue = game.players().get(2).pieces().get(0);
        view.setMovable(List.of(new Move(blue, 5, 5), new Move(green, 9, 9)));
    }

    @Test
    void nothingIsChosenBeforeAnArrow() {
        assertNull(view.chosen());
    }

    @Test
    void theArrowsGoRoundThePiecesThatGlow() {
        view.chooseNext(1);
        Piece first = view.chosen();
        view.chooseNext(1);
        Piece second = view.chosen();
        view.chooseNext(1);
        assertSame(first, view.chosen(), "after the last comes the first");
        assertSame(first == green ? blue : green, second);
        view.chooseNext(-1);
        assertSame(second, view.chosen());
    }

    @Test
    void theChosenPieceIsShownLikeUnderTheMouse() {
        view.chooseNext(1);
        assertSame(view.chosen(), view.hovered);
    }

    @Test
    void theChoiceEndsWithTheMove() {
        view.chooseNext(1);
        view.clearMovable();
        assertNull(view.chosen());
        view.chooseNext(1);
        assertNull(view.chosen(), "nothing glows");
    }
}
