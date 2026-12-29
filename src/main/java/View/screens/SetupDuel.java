package View.screens;

import Model.Alligator;
import Model.GameConfig;
import Model.PlayerColor;
import Model.PlayerName;
import View.game.DamascusArt;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Field;
import View.ui.Icons.Icon;
import View.ui.Kept;
import View.ui.Limit;
import View.ui.Segmented;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * The Hunt with a player as the alligator: the team stands at the gate in front of it. It is a still picture; only
 * when it opens the players step in one after the other. The seats keep the names, and this only shows them.
 */
final class SetupDuel extends JPanel {
    private static final Color RED = new Color(0xEB403A);
    /** The part of the painting that is seen: left, top, width and height. */
    private static final int[] VIEW = {380, 0, 1670, 1044};
    private static final int PLATE_W = 540;
    private static final int PLATE_H = 144;
    private static final int CARD_H = 56;

    private final SetupScreen screen;
    final JTextField name = Field.text("Name of the alligator");
    final Segmented<Boolean> who;
    /** 0 = nobody is there, 1 = everybody stands in place. */
    private double arrived = 1;

    SetupDuel(SetupScreen screen, Alligator before) {
        super(null);
        this.screen = screen;
        setOpaque(false);
        setVisible(false);
        name.setText(before == null ? Words.plain("Alligator") : before.name());
        Limit.put(name, PlayerName.MAX_LENGTH, PlayerName::takes, full -> screen.refuse(null, name, full));
        name.setFont(Theme.ui(700, 16f));
        name.setHorizontalAlignment(JTextField.CENTER);
        name.getAccessibleContext().setAccessibleName(Words.say("Name of the alligator"));
        name.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { typed(); }
            @Override public void removeUpdate(DocumentEvent e) { typed(); }
            @Override public void changedUpdate(DocumentEvent e) { }
        });
        name.addActionListener(e -> screen.tryStart());
        who = new Segmented<>(java.util.List.of(false, true), c -> c ? "Computer" : "Person", before != null && before.computer())
                .icons(c -> c ? Icon.BOT : Icon.USER);
        who.getAccessibleContext().setAccessibleName(Words.say("The alligator is played by"));
        who.onChange(c -> screen.refreshStatus());
        add(name);
        add(who);
    }

    private void typed() {
        Field.flagError(name, false);
        screen.forgetProblem();
    }

    Alligator alligator() {
        return new Alligator(name.getText(), who.value());
    }

    /** For the status line. */
    String line() {
        return who.value() ? "The computer is the alligator" : "One of you is the alligator";
    }

    void open() {
        setVisible(true);
        arrived = 0;
        Anim.run(900, Anim.Ease.LINEAR, t -> {
            arrived = t;
            screen.repaint();
        });
    }

    void close() {
        setVisible(false);
    }

    private int plateX() {
        return Math.max(getWidth() / 2, getWidth() - PLATE_W);
    }

    private int plateW() {
        return getWidth() - plateX();
    }

    @Override
    public void doLayout() {
        int y = getHeight() - PLATE_H + 50;
        int half = (plateW() - 64) / 2;
        name.setBounds(plateX() + 24, y, half, 42);
        who.setBounds(plateX() + 40 + half, y, half, 42);
    }

    /** The gate and the alligator, over the whole screen. */
    void paintRoom(Graphics2D g0, int w, int h) {
        Graphics2D g = (Graphics2D) g0.create();
        BufferedImage room = Kept.get("duel/room", SetupDuel::makeRoom);
        double k = Math.max(w / (double) room.getWidth(), h / (double) room.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int wide = (int) Math.ceil(room.getWidth() * k);
        int high = (int) Math.ceil(room.getHeight() * k);
        g.drawImage(room, w - wide, 0, wide, high, null);
        double dark = Anim.clamp01(1 - arrived * 2);
        if (dark > 0) {
            g.setColor(Theme.alpha(Color.BLACK, (float) dark));
            g.fillRect(0, 0, w, h);
        }
        paintTeam(g);
        g.dispose();
    }

    /** The men are part of the picture behind, so the edge of this panel cuts nobody. */
    private void paintTeam(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        g.translate(getX(), getY());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for (int i = screen.playerCount() - 1; i >= 0; i--) { // the first player stands in front
            paintMan(g, screen.seats().get(i), i, each() * (i + 0.5), feet(), each());
        }
        g.dispose();
    }

    private int feet() {
        return getHeight() - CARD_H - 22;
    }

    /** The place of one man. */
    private double each() {
        return Math.min(plateX() - 20, getWidth() * 0.46) / GameConfig.MAX_PLAYERS;
    }

    private static BufferedImage makeRoom() {
        BufferedImage raw = DamascusArt.room("room-sunset.jpg").getSubimage(VIEW[0], VIEW[1], VIEW[2], VIEW[3]);
        BufferedImage img = new BufferedImage(VIEW[2], VIEW[3], BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.drawImage(raw, 0, 0, null);
        Color night = new Color(8, 4, 2);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(night, 0.65f), 0, VIEW[3] * 0.14f, Theme.alpha(night, 0)));
        g.fillRect(0, 0, VIEW[2], VIEW[3]);
        g.setPaint(new GradientPaint(0, VIEW[3] * 0.70f, Theme.alpha(night, 0), 0, VIEW[3] * 0.92f, Theme.alpha(night, 0.88f)));
        g.fillRect(0, 0, VIEW[2], VIEW[3]);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(night, 0.35f), VIEW[2] * 0.45f, 0, Theme.alpha(night, 0)));
        g.fillRect(0, 0, VIEW[2], VIEW[3]);
        g.dispose();
        return img;
    }

    /** The man as in the gate, with more light, and the evening sun on his edge. */
    private static BufferedImage lit(PlayerColor color) {
        return Kept.get("duel/" + color, () -> {
            BufferedImage man = DamascusArt.man(color);
            int w = man.getWidth();
            int h = man.getHeight();
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int p = man.getRGB(x, y);
                    int alpha = p >>> 24;
                    // only at the outline: a small hole in the picture is not an edge
                    int beside = Math.max(alphaAt(man, x + 5, y - 2), alphaAt(man, x + 16, y - 6));
                    double rim = Math.max(0, alpha - beside) / 255.0;
                    out.setRGB(x, y, alpha << 24 | light(p >> 16, rim * 190) << 16 | light(p >> 8, rim * 105) << 8
                            | light(p, rim * 34));
                }
            }
            return out;
        });
    }

    private static int alphaAt(BufferedImage man, int x, int y) {
        return x < man.getWidth() && y >= 0 ? man.getRGB(x, y) >>> 24 : 0;
    }

    private static int light(int part, double rim) {
        return (int) Math.min(255, (part & 255) * 1.55 + rim);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        for (int i = 0; i < screen.playerCount(); i++) {
            paintCard(g, screen.seats().get(i), each() * (i + 0.5), feet() + 20, each() - 10);
        }
        paintPlate(g);
        g.dispose();
    }

    private void paintMan(Graphics2D g0, SetupSeat seat, int place, double x, int feet, double each) {
        double here = 1 - Math.pow(1 - Anim.clamp01(arrived * 2.4 - (GameConfig.MAX_PLAYERS - 1 - place) * 0.4), 3);
        if (here <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        SetupScreen.fade(g, here);
        Color color = Theme.player(seat.color);
        g.setColor(new Color(0, 0, 0, 130));
        g.fill(new Ellipse2D.Double(x - each * 0.5, feet - 17, each, 32));
        for (int layer = 0; layer < 2; layer++) {
            g.setStroke(new BasicStroke(layer == 0 ? 8 : 2.5f));
            g.setColor(Theme.alpha(color, layer == 0 ? 0.25f : 1f));
            g.draw(new Ellipse2D.Double(x - each * 0.46, feet - 14, each * 0.92, 27));
        }
        BufferedImage man = lit(seat.color);
        // everybody has the size of his picture, so nobody is a giant
        double k = Math.min(feet * 0.98, each * 3.2) / DamascusArt.man(PlayerColor.RED).getHeight();
        double wide = man.getWidth() * k;
        double high = man.getHeight() * k;
        g.drawImage(man, (int) (x - wide / 2 - (1 - here) * 70), (int) (feet - high + 4), (int) wide, (int) high, null);
        g.dispose();
    }

    private void paintCard(Graphics2D g, SetupSeat seat, double middle, double y, double wide) {
        g.setColor(new Color(18, 11, 7, 240));
        g.fill(DamascusCard.plate(middle - wide / 2, y, wide, CARD_H, 9));
        g.setColor(Theme.player(seat.color));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(DamascusCard.plate(middle - wide / 2, y, wide, CARD_H, 9));
        String who = seat.name.getText().strip();
        centered(g, who, Text.shrink(g, Theme.ui(700, 16f), who, (float) wide - 16), Theme.CHALK, middle, y + 24, true);
        centered(g, seat.who.value() ? "Computer" : "Person", Theme.ui(500, 13f), Theme.CHALK_DIM, middle, y + 44, false);
    }

    private void paintPlate(Graphics2D g) {
        int x = plateX();
        int y = getHeight() - PLATE_H;
        int w = plateW();
        g.setColor(new Color(44, 10, 8, 238));
        g.fill(DamascusCard.plate(x, y, w - 2, PLATE_H - 2, 12));
        g.setColor(RED);
        g.setStroke(new BasicStroke(2f));
        g.draw(DamascusCard.plate(x, y, w - 2, PLATE_H - 2, 12));
        g.setFont(Theme.display(900, 18f));
        Words.draw(g, "The alligator", Words.rightToLeft() ? x + w - 24 - Words.width(g.getFontMetrics(), "The alligator") : x + 24,
                y + 33);
        String line = "Alone against the team. After every round: bite, walk or dive.";
        g.setFont(Text.shrink(g, Theme.ui(600, 14.5f), line, w - 48));
        g.setColor(new Color(0xF0CDB9));
        Words.draw(g, line, Words.rightToLeft() ? x + w - 24 - Words.width(g.getFontMetrics(), line) : x + 24, y + 121);
    }

    private static void centered(Graphics2D g, String text, Font font, Color color, double middle, double y, boolean asIs) {
        g.setFont(font);
        g.setColor(color);
        double x = middle - Words.width(g.getFontMetrics(), text) / 2.0;
        if (asIs) {
            Words.drawAsIs(g, text, x, y);
        } else {
            Words.draw(g, text, x, y);
        }
    }
}
