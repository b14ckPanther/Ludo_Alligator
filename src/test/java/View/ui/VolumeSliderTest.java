package View.ui;

import View.ui.Icons.Icon;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The arrow keys on a volume bar: every press goes one step on from where the bar is. */
class VolumeSliderTest {
    private final List<Float> heard = new ArrayList<>();
    private final VolumeSlider bar = new VolumeSlider(Icon.GEAR, "Music", 0.5f, heard::add);

    private void press(int key) {
        for (KeyListener listener : bar.getKeyListeners()) {
            listener.keyPressed(new KeyEvent(bar, KeyEvent.KEY_PRESSED, 0, 0, key, KeyEvent.CHAR_UNDEFINED));
        }
    }

    @Test
    void everyPressGoesOneStepOn() {
        press(KeyEvent.VK_RIGHT);
        press(KeyEvent.VK_RIGHT);
        press(KeyEvent.VK_RIGHT);
        assertEquals(List.of(0.6f, 0.7f, 0.8f), heard);
        press(KeyEvent.VK_LEFT);
        assertEquals(0.7f, bar.value());
    }

    @Test
    void theBarStopsAtItsEnds() {
        for (int i = 0; i < 12; i++) {
            press(KeyEvent.VK_LEFT);
        }
        assertEquals(0f, bar.value());
        assertEquals(5, heard.size());
    }
}
