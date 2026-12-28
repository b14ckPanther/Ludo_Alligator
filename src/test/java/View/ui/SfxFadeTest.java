package View.ui;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SfxFadeTest {
    /** A long even sound; when it fades it gets quieter, and it is gone after half a second. */
    @Test
    void aClipDiesAwayInHalfASecond() throws ReflectiveOperationException {
        Class<?> type = Class.forName("View.ui.Sfx$Voice");
        Constructor<?> make = type.getDeclaredConstructor(float[].class, float.class, float.class);
        make.setAccessible(true);
        float[] even = new float[200_000];
        Arrays.fill(even, 0.5f);
        Object voice = make.newInstance(even, 1f, 1f);
        Method mixInto = type.getDeclaredMethod("mixInto", float[].class);
        mixInto.setAccessible(true);

        float[] before = new float[512];
        mixInto.invoke(voice, before);
        assertEquals(0.5f, before[511], 1e-6);

        Field fading = type.getDeclaredField("fading");
        fading.setAccessible(true);
        fading.set(voice, true);
        float[] after = new float[44_100];
        assertEquals(true, mixInto.invoke(voice, after), "it is over");
        assertEquals(0.25f, after[11_025], 0.01);
        assertTrue(after[1000] > after[20_000]);
        assertEquals(0f, after[23_000]);
    }
}
