package View.screens;

import Model.BotStyle;
import Model.PlayerColor;
import Model.PlayerName;
import Model.Power;
import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Limit;
import View.ui.PowerArt;
import View.ui.Segmented;
import View.ui.Sfx;
import View.ui.Skin;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Transparency;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.VolatileImage;
import java.util.List;

/**
 * One of the four seats on the Setup screen. A taken seat shows the player's
 * man in front of the gate, the name, the four colors and Person / Computer. A free
 * seat is one big button that adds a player.
 */
final class SetupSeat extends JPanel {
    private static final int PAD = 14;
    private final SetupScreen screen;
    final int index;
    final JTextField name;
    final SetupSwatches swatches;
    final Segmented<Boolean> who;
    final SetupStyle style;
    final GameButton remove;
    final SetupJoin join;
    PlayerColor color;
    /** True while a player sits here. */
    boolean taken;
    /** 0 = hidden, 1 = in place. Used when a player sits down or gets up. */
    double appear = 1;
    /** 0 = the man is still in the dark, 1 = he stands in his place. */
    double drop = 1;
    /** Goes from 0 to 1 after a color or Person/Computer change: the man steps forward and the dot pops. */
    double pop = 1;
    /** Goes from 0 to 1 while the seat shakes its head at a mistake. */
    double shake = 1;
    boolean flagged;
    /** Counts sit/leave calls, so an older animation can't overwrite a newer one. */
    private int motion;
    /** Where the stage with the man ends and the fields begin. */
    private int stageBottom;
    private final Skin skin = new Skin();
    private final Skin badge = new Skin();
    private final SetupMan man = new SetupMan();

    SetupSeat(SetupScreen screen, int index, String initialName, PlayerColor color, boolean computer, BotStyle character) {
        super(null);
        this.screen = screen;
        this.index = index;
        this.color = color;
        setOpaque(false);
        swatches = new SetupSwatches(this);
        join = new SetupJoin(index, this::joined);

        name = Field.text("Player name");
        name.setText(initialName);
        Limit.put(name, PlayerName.MAX_LENGTH, PlayerName::takes, full -> screen.refuse(this, name, full));
        name.setFont(Theme.ui(700, 16f));
        name.setHorizontalAlignment(JTextField.CENTER);
        name.getAccessibleContext().setAccessibleName(Words.say("Name of player " + (index + 1)));
        name.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { typed(); }

            @Override
            public void removeUpdate(DocumentEvent e) { typed(); }

            @Override
            public void changedUpdate(DocumentEvent e) { }
        });
        // Enter in a name starts the game, like on the Start button
        name.addActionListener(e -> screen.tryStart());

        // US-19: each seat is played by a person or by the computer
        who = new Segmented<>(List.of(false, true), c -> c ? "Computer" : "Person", computer)
                .icons(c -> c ? Icon.BOT : Icon.USER);
        who.getAccessibleContext().setAccessibleName(Words.say("Player " + (index + 1) + " is played by"));
        style = new SetupStyle(index, character);
        who.onChange(c -> {
            showStyle();
            hop();
            screen.refreshStatus();
        });

        remove = new GameButton("", Icon.CLOSE, GameButton.Variant.GHOST).size(30, 12f);
        remove.getAccessibleContext().setAccessibleName(Words.say("Remove player " + (index + 1)));
        remove.setToolTipText(Words.say("Remove this player"));
        remove.onClick(() -> screen.setPlayerCount(index));

        add(name);
        add(swatches);
        add(who);
        add(style);
        add(remove);
        add(join);
    }

    private void typed() {
        screen.seats().forEach(SetupSeat::repaint); // the partner shows this name
        Field.flagError(name, false);
        flag(false);
        screen.forgetProblem();
    }

    /** The Join button was pressed: every seat up to this one gets a player, and this one can type a name at once. */
    private void joined() {
        screen.setPlayerCount(index + 1);
        name.requestFocusInWindow();
        name.selectAll();
    }

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        join.setBounds(0, 0, w, h);
        int y = h - PAD - 40;
        who.setBounds(PAD, y, w - PAD * 2, 40);
        y -= 10 + 28;
        swatches.setBounds(PAD, y, w - PAD * 2, 28);
        y -= 8 + 42;
        name.setBounds(PAD, y, w - PAD * 2, 42);
        stageBottom = y - 4;
        // beside the round badge, over the feet of the man
        style.setBounds(PAD, stageBottom - 46, w - PAD - 62, SetupStyle.HIGH);
        remove.setBounds(w - 10 - 30, 10, 30, 30);
    }

    /** Puts the seat in its first state, without any motion. */
    void place(boolean nowTaken) {
        forgetMoving();
        taken = nowTaken;
        name.setVisible(nowTaken);
        swatches.setVisible(nowTaken);
        who.setVisible(nowTaken);
        showStyle();
        join.setVisible(!nowTaken);
    }

    /** Only a computer in a normal game has a character. */
    private void showStyle() {
        style.setVisible(taken && who.value() && !screen.isHunt());
    }

    /** A player sits down: the card comes up and the man steps out of the dark. */
    void sit(int delay) {
        place(true);
        enter(delay);
    }

    /** The card rises into place and the man steps forward. Used when the screen opens too. */
    void enter(int delay) {
        if (Anim.reducedMotion()) {
            return;
        }
        int mine = ++motion;
        appear = 0;
        forgetMoving();
        drop = taken ? 0 : 1;
        repaint();
        Anim.delay(delay, () -> {
            Anim.run(280, Anim.Ease.OUT_CUBIC, t -> {
                if (mine == motion) {
                    appear = t;
                    repaint();
                }
            });
            if (taken) {
                Anim.delay(290, () -> Anim.run(620, Anim.Ease.OUT_CUBIC, t -> {
                    if (mine == motion) {
                        drop = t;
                        repaint();
                    }
                }));
            }
        });
    }

    /** The player gets up: the card fades and the free seat comes back. */
    void leave() {
        if (Anim.reducedMotion()) {
            place(false);
            return;
        }
        int mine = ++motion;
        taken = false;
        forgetMoving();
        Anim.run(170, Anim.Ease.OUT_CUBIC, t -> {
            if (mine == motion) {
                appear = 1 - t;
                repaint();
            }
        }, () -> {
            if (mine == motion) {
                place(false);
                Anim.run(260, Anim.Ease.OUT_CUBIC, t -> {
                    if (mine == motion) {
                        appear = t;
                        repaint();
                    }
                });
            }
        });
    }

    /** True if another taken seat already has this color. */
    boolean takenByOther(PlayerColor c) {
        return screen.takenByOther(this, c);
    }

    void pick(PlayerColor c) {
        // P-SET-3: a color that another player has is not offered
        if (takenByOther(c)) {
            Sfx.get().play(Sfx.Sound.BLOCKED, 0.5f, 1f);
            return;
        }
        boolean changed = color != c;
        color = c;
        swatches.flagError(false);
        flag(false);
        for (SetupSeat seat : screen.seats()) {
            seat.repaint();
        }
        if (changed) {
            Sfx.get().play(Sfx.Sound.CLICK, 0.7f, 1.1f + c.ordinal() * 0.08f);
            hop();
        }
    }

    private void hop() {
        Anim.run(520, Anim.Ease.LINEAR, t -> {
            pop = t;
            repaint();
        });
    }

    /** Marks the seat that has the problem; it shakes once. */
    void flag(boolean problem) {
        if (flagged == problem) {
            return;
        }
        flagged = problem;
        if (problem) {
            Anim.run(420, Anim.Ease.LINEAR, t -> {
                shake = t;
                repaint();
            });
        }
        repaint();
    }

    /** The whole seat, with its fields, fades and moves while a player sits down or gets up. */
    @Override
    public void paint(Graphics g0) {
        double dx = shake < 1 ? Math.sin(shake * Math.PI * 6) * (1 - shake) * 7 : 0;
        if (appear >= 1 || appear <= 0) {
            forgetMoving();
        }
        if (appear >= 1 && dx == 0) {
            super.paint(g0);
            return;
        }
        if (appear <= 0) {
            return;
        }
        // the card grows the last bit into its place, so it never leaves the seat
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(appear)));
        double k = 0.93 + 0.07 * appear;
        g.translate(getWidth() / 2.0 + dx, getHeight() / 2.0);
        g.scale(k, k);
        g.translate(-getWidth() / 2.0, -getHeight() / 2.0);
        if (appear < 1 && getGraphicsConfiguration() != null) {
            g.drawImage(movingPicture(), 0, 0, null);
        } else {
            super.paint(g);
        }
        g.dispose();
    }

    /** The seat as one picture on the graphics card while it grows, so its fields are not drawn again in every size. */
    private VolatileImage moving;

    private VolatileImage movingPicture() {
        boolean fits = moving != null && moving.getWidth() == getWidth() && moving.getHeight() == getHeight();
        int state = fits ? moving.validate(getGraphicsConfiguration()) : VolatileImage.IMAGE_INCOMPATIBLE;
        if (state != VolatileImage.IMAGE_OK) {
            if (state == VolatileImage.IMAGE_INCOMPATIBLE) {
                forgetMoving();
                moving = getGraphicsConfiguration().createCompatibleVolatileImage(getWidth(), getHeight(),
                        Transparency.TRANSLUCENT);
            }
            Graphics2D g = moving.createGraphics();
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setComposite(AlphaComposite.SrcOver);
            g.setFont(getFont());
            super.paint(g);
            g.dispose();
        }
        return moving;
    }

    private void forgetMoving() {
        if (moving != null) {
            moving.flush();
            moving = null;
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (!name.isVisible()) {
            return; // a free seat: the Join button paints it
        }
        Graphics2D g = Theme.quality(g0);
        Color c = Theme.player(color);
        // the card and the wall behind the man stay the same from frame to frame, so they are kept as a picture
        skin.paint(g, getWidth(), getHeight(), color + "/" + flagged + "/" + who.value(), gs -> paintCard(gs, c));
        paintLive(g, c);
        // over the man: in a small window he reaches these words
        if (screen.withPowers() && stageBottom > 130) {
            paintPower(g);
        }
        SetupSeat partner = screen.partnerOf(this);
        if (partner != null && stageBottom > 130) {
            paintPartner(g, partner, screen.withPowers() ? 80 : 46);
        }
        g.dispose();
    }

    /** The card: dark glass, the wall by the gate in the light of the player, and the label. */
    private void paintCard(Graphics2D g, Color c) {
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D card = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 26, 26);
        g.setColor(new Color(27, 13, 7, 214));
        g.fill(card);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(c, 0.36f), 0, h * 0.7f, Theme.alpha(c, 0.04f)));
        g.fill(card);

        Graphics2D gs = (Graphics2D) g.create();
        gs.clip(card);
        SetupMan.paintPlace(gs, index, c, w, stageBottom);
        gs.dispose();

        // "PLAYER 1" in the corner
        g.setFont(SetupScreen.spaced(Theme.ui(800, 12f), 0.12));
        g.setColor(Theme.mix(c, Color.WHITE, 0.55f));
        String label = "PLAYER " + (index + 1);
        Words.draw(g, label, Words.rightToLeft() && who.value() ? 18 + Words.width(g.getFontMetrics(), "\u00B7  COMPUTER") + 10 : 18, 29);
        if (who.value()) {
            // a computer seat says so next to its number
            float x = Words.rightToLeft() ? 18 : 18 + Words.width(g.getFontMetrics(), label) + 10;
            g.setColor(Theme.alpha(Theme.CHALK, 0.6f));
            Words.draw(g, "\u00B7  COMPUTER", x, 29);
        }


        g.setColor(flagged ? Theme.DANGER : Theme.alpha(Theme.mix(c, Color.WHITE, 0.15f), 0.75f));
        g.setStroke(new BasicStroke(flagged ? 2.2f : 1.5f));
        g.draw(card);
    }

    /** "with Lama", and the color of the partner. */
    private void paintPartner(Graphics2D g, SetupSeat partner, double y) {
        String text = Words.say("with " + partner.name.getText().strip());
        g.setFont(Text.shrink(g, Theme.ui(600, 15f), text, getWidth() - 80));
        double w = Words.width(g.getFontMetrics(), text) + 40;
        boolean turned = Words.rightToLeft();
        double x = turned ? getWidth() - 16 - w : 16;
        g.setColor(new Color(16, 9, 5, 215));
        g.fill(DamascusCard.plate(x, y, w, 28, 7));
        g.setColor(Theme.alpha(DamascusCard.BRASS, 0.7f));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(DamascusCard.plate(x, y, w, 28, 7));
        g.setColor(Theme.player(partner.color));
        g.fill(new Ellipse2D.Double(turned ? x + w - 21 : x + 10, y + 8.5, 11, 11));
        g.setColor(Theme.CHALK);
        Words.draw(g, text, turned ? x + 11 : x + 28, y + 19.5);
    }

    /** What the guardian of this color gives, under the number of the player. */
    private void paintPower(Graphics2D g) {
        Power power = Power.of(color);
        boolean turned = Words.rightToLeft();
        PowerArt.sign(g, power, turned ? getWidth() - 36 : 36, 60, 17);
        g.setFont(Theme.ui(700, 13.5f));
        double w = Words.width(g.getFontMetrics(), power.title()) + 18;
        double x = turned ? getWidth() - 60 - w : 60;
        g.setColor(new Color(16, 9, 5, 200));
        g.fill(new RoundRectangle2D.Double(x, 48, w, 24, 12, 12));
        g.setColor(Theme.CHALK);
        Words.draw(g, power.title(), x + 9, 64.5);
    }

    /** What moves on the card: the man, the smoke, the lantern light and the badge. */
    private void paintLive(Graphics2D g, Color c) {
        Graphics2D gs = (Graphics2D) g.create();
        gs.clipRect(2, 2, getWidth() - 4, stageBottom + 2);
        double forward = pop < 1 ? Math.sin(pop * Math.PI) : 0;
        man.paint(gs, color, index, getWidth(), stageBottom, screen.live() ? screen.time() : -1, drop, forward);
        gs.dispose();

        // person or computer, on a round badge beside him
        double b = 34;
        double grow = pop < 1 ? 0.6 + 0.4 * Anim.Ease.OUT_BACK.apply(pop) : 1;
        Graphics2D gb = (Graphics2D) g.create();
        gb.translate(getWidth() - 34, stageBottom - 26);
        gb.scale(grow, grow);
        gb.translate(-20, -20);
        badge.paint(gb, 40, 40, color + "/" + who.value(), gs2 -> paintBadge(gs2, c, b));
        gb.dispose();
    }

    private void paintBadge(Graphics2D gb, Color c, double b) {
        gb.translate(20, 20);
        gb.setColor(Theme.INK);
        gb.fill(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
        gb.setColor(Theme.mix(c, Color.WHITE, 0.3f));
        gb.setStroke(new BasicStroke(1.8f));
        gb.draw(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
        Icons.draw(gb, who.value() ? Icon.BOT : Icon.USER, -b * 0.3, -b * 0.3, b * 0.6, Theme.CHALK);
    }
}
