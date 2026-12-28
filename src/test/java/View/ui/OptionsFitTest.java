package View.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every switch in the options is seen whole and lies on no text, in every language and text size. */
class OptionsFitTest {

    @AfterEach
    void asBefore() {
        Settings.setTextSize(Settings.TextSize.NORMAL);
        Settings.setLanguage(Settings.Language.ENGLISH);
    }

    /** What a window does when a wrapped text has found out how many lines it needs. */
    private static void forgetSizes(Container c) {
        c.invalidate();
        for (Component child : c.getComponents()) {
            child.invalidate();
            if (child instanceof Container inside) {
                forgetSizes(inside);
            }
        }
    }

    private static void layOut(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container inside) {
                layOut(inside);
            }
        }
    }

    private static void collect(Container c, List<Component> texts, List<Component> switches) {
        for (Component child : c.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            if (child instanceof Segmented<?>) {
                switches.add(child);
            } else if (child instanceof JLabel || child instanceof JTextComponent) {
                texts.add(child);
            } else if (child instanceof Container inside) {
                collect(inside, texts, switches);
            }
        }
    }

    private static Rectangle place(Component c, Component top) {
        return SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), top);
    }

    private static List<String> problems(int height) {
        List<String> found = new ArrayList<>();
        for (Settings.Language language : Settings.Language.values()) {
            for (Settings.TextSize size : Settings.TextSize.values()) {
                Settings.setLanguage(language);
                Settings.setTextSize(size);
                OptionsCard options = new OptionsCard();
                options.setSize(1512, height);
                options.setVisible(true);
                for (OptionsCard.Section section : OptionsCard.Section.values()) {
                    options.show(section);
                    for (int i = 0; i < 3; i++) { // wrapped text knows its height only after it got a width
                        forgetSizes(options);
                        layOut(options);
                    }
                    List<Component> texts = new ArrayList<>();
                    List<Component> switches = new ArrayList<>();
                    collect(options, texts, switches);
                    String where = language + " " + size + " " + section + ": ";
                    for (Component s : switches) {
                        Rectangle at = place(s, options);
                        String name = where + s.getAccessibleContext().getAccessibleName();
                        for (Container p = s.getParent(); p != options; p = p.getParent()) {
                            Rectangle room = place(p, options);
                            if (at.x < room.x || at.x + at.width > room.x + room.width) {
                                found.add(name + " is cut off");
                                break;
                            }
                        }
                        for (Component t : texts) {
                            if (place(t, options).intersects(at)) {
                                found.add(name + " lies on a text");
                            }
                        }
                    }
                    for (Component t : texts) {
                        if (t.getHeight() < t.getPreferredSize().height || t instanceof JLabel && t.getWidth() < t.getPreferredSize().width) {
                            found.add(where + "a text is cut: " + (t instanceof JLabel l ? l.getText() : ((JTextComponent) t).getText()));
                        }
                    }
                }
            }
        }
        return found;
    }

    @Test
    void everySwitchIsSeenWholeAndLiesOnNoText() {
        assertEquals(List.of(), problems(949));
    }

    @Test
    void theSwitchesFitNextToTheScrollBarOfALowWindow() {
        assertEquals(List.of(), problems(700));
    }
}
