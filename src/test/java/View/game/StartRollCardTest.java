package View.game;

import Model.Player;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The texts and the die of "Who starts first". */
class StartRollCardTest {

    @Test
    void everyDieHasSixDifferentSidesAndOppositesAddUpToSeven() {
        for (int front = 1; front <= 6; front++) {
            int[] n = Die3D.numbers(front);
            assertEquals(front, n[0]);
            for (int i = 0; i < 6; i += 2) {
                assertEquals(7, n[i] + n[i + 1]);
            }
            assertArrayEquals(new int[]{1, 2, 3, 4, 5, 6}, Arrays.stream(n).sorted().toArray());
            assertEquals(front, Die3D.pips(front, 1).length);
        }
    }

    @Test
    void tiedPlayersAreNamed() {
        Player a = new Player("Aya", PlayerColor.RED);
        Player b = new Player("Nour", PlayerColor.GREEN);
        Player c = new Player("Lama", PlayerColor.BLUE);
        assertEquals("Aya and Nour", StartRollCard.names(List.of(a, b)));
        assertEquals("Aya, Nour and Lama", StartRollCard.names(List.of(a, b, c)));
    }

    @Test
    void theDieTurnsInTheAirAndLiesOnItsNumber() {
        assertEquals("die-0", StartRollCard.dieName(0, 0));
        assertEquals("die-6", StartRollCard.dieName(0, 6));
        for (double left = 0.07; left <= 1; left += 0.01) {
            String name = StartRollCard.dieName(left, 6);
            assertEquals(0, name.indexOf("die-roll-"), name);
            DamascusArt.small(name); // throws if the picture is missing
        }
    }
}
