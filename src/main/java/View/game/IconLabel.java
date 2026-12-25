package View.game;

import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Theme;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** A small icon next to a label (the clock). */
final class IconLabel extends JComponent {
    private final Icon icon;

    IconLabel(Icon icon) {
        this.icon = icon;
        setPreferredSize(new Dimension(20, 26));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        Icons.draw(g, icon, 0, 3, 20, Theme.CHALK_DIM);
        g.dispose();
    }
}
