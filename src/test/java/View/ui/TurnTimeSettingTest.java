package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The turn timer is off until somebody chooses a time, and the choice is kept. */
class TurnTimeSettingTest {
    private static final String NODE = "/ludo-alligator-tests/turn-time";
    private String before;

    @BeforeEach
    void freshPlace() throws Exception {
        before = System.getProperty("ludo.prefs");
        System.setProperty("ludo.prefs", NODE);
        Preferences.userRoot().node(NODE).clear();
        Settings.reload();
    }

    @AfterEach
    void cleanUp() throws Exception {
        Preferences.userRoot().node(NODE).removeNode();
        if (before == null) {
            System.clearProperty("ludo.prefs");
        } else {
            System.setProperty("ludo.prefs", before);
        }
        Settings.reload();
    }

    @Test
    void offAtFirstAndKeptAfterwards() {
        assertEquals(Settings.TurnTime.OFF, Settings.turnTime());
        assertEquals(0, Settings.turnTime().seconds());
        Settings.setTurnTime(Settings.TurnTime.SEC_30);
        Settings.reload();
        assertEquals(30, Settings.turnTime().seconds());
        Settings.node().put("turnTime", "SEC_7");
        Settings.reload();
        assertEquals(Settings.TurnTime.OFF, Settings.turnTime(), "an unknown value is like no choice");
    }
}
