package View.screens;

import View.ui.A11yComponent;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** Under the seats of The Hunt, where the levels are in a normal game: the alligator and the rules in four lines. */
final class HuntBanner extends A11yComponent {
    static final String LINE = "Answer right and you wound it. Answer wrong and it comes for you.";
    private static final String[] RULES = {
        "Roll, move one of your two pieces, answer a question",
        "Its side of the board is red: hard questions, three hits",
        "Answer wrong and it bites somebody on red. Stars protect you",
        "Three hits also bring an eaten piece back"};
    private static final Icon[] ICONS = {Icon.DICE, Icon.QUESTION, Icon.STAR, Icon.CHECK};

    private final StillFrame still = new StillFrame();
    private final BufferedImage alligator = View.game.HuntArt.alligator();

    HuntBanner() {
        super(AccessibleRole.LABEL);
        getAccessibleContext().setAccessibleName(Words.say("The Hunt") + ". " + Words.say(LINE) + " "
                + java.util.Arrays.stream(RULES).map(Words::say).collect(java.util.stream.Collectors.joining(". ")));
    }

    @Override
    protected void paintComponent(Graphics g) {
        still.paint(g, getWidth(), getHeight(), this::paintBanner);
    }

    private void paintBanner(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D plate = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 24, 24);
        g.setColor(new Color(27, 13, 7, 215));
        g.fill(plate);
        double wide = w * 0.44;
        double k = Math.min(wide / alligator.getWidth(), (h - 20.0) / alligator.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(alligator, 18, (int) ((h - alligator.getHeight() * k) / 2), (int) (alligator.getWidth() * k),
                (int) (alligator.getHeight() * k), null);
        double x = 18 + wide + 26;
        double room = w - x - 20;
        double line = (h - 24) / 5.0;
        float big = 19f;
        g.setFont(Theme.display(900, big));
        while (big > 12 && Words.width(g.getFontMetrics(), LINE) > room) {
            big -= 0.5f;
            g.setFont(Theme.display(900, big));
        }
        g.setColor(Theme.GOLD);
        Words.draw(g, LINE, (float) x, (float) (12 + line * 0.72));
        for (int i = 0; i < RULES.length; i++) {
            float size = 14f;
            g.setFont(Theme.ui(600, size));
            while (size > 10 && Words.width(g.getFontMetrics(), RULES[i]) > room - 24) {
                size -= 0.5f;
                g.setFont(Theme.ui(600, size));
            }
            FontMetrics fm = g.getFontMetrics();
            double base = 12 + line * (i + 1) + (line + fm.getAscent() - fm.getDescent()) / 2;
            Icons.draw(g, ICONS[i], x, base - 12, 14, Theme.GOLD);
            g.setColor(Theme.CHALK);
            Words.draw(g, RULES[i], (float) x + 24, (float) base);
        }
        g.setColor(Theme.alpha(Theme.GOLD, 0.7f));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(plate);
        g.dispose();
    }
}
