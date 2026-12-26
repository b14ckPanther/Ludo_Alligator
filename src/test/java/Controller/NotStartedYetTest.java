package Controller;

import Model.BoardFactory;
import Model.ComputerPlayer;
import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.GameListener;
import Model.Player;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Keys that are pressed while the game screen still slides in must not play for anybody. */
class NotStartedYetTest {
    @Test
    void aRollBeforeTheGameRunsDoesNothing() {
        Random random = new Random(2);
        Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                .seat("Nour", PlayerColor.GREEN).build(), BoardFactory.create(Difficulty.EASY, random), random);
        int[] rolls = {0};
        game.addListener(new GameListener() {
            @Override
            public void rolled(Player player, DiceRoll roll) {
                rolls[0]++;
            }
        });
        GameController controller = new GameController(game, new ComputerPlayer(random), () -> { }, g -> { });
        controller.roll();
        controller.timeUp();
        assertEquals(0, rolls[0]);
        game.start();
        controller.roll();
        assertEquals(1, rolls[0]);
    }
}
