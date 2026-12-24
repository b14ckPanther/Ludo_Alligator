package View.screens;

import Model.PlayerColor;
import View.game.Piece3D;
import View.ui.Anim;
import View.ui.Field;
import View.ui.GameButton;
import View.ui.Icons;
import View.ui.Icons.Icon;
import View.ui.Segmented;
import View.ui.Sfx;
import View.ui.Theme;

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
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * One of the four seats on the Setup screen. A taken seat shows the player's
 * pawn on a lit stand, the name, the four colors and Person / Computer. A free
 * seat is one big button that adds a player.
 */
final class SetupSeat extends JPanel {
    private static final int PAD = 14;
    private final SetupScreen screen;
    final int index;
    final JTextField name;
    final SetupSwatches swatches;
    final Segmented<Boolean> who;
    final GameButton remove;
    final SetupJoin join;
    PlayerColor color;
    /** True while a player sits here. */
    boolean taken;
    /** 0 = hidden, 1 = in place. Used when a player sits down or gets up. */
    double appear = 1;
    /** 0 = the pawn is still in the air, 1 = it stands on the stand. */
    double drop = 1;
    /** Goes from 0 to 1 after a color or Person/Computer change: the pawn hops and the dot pops. */
    double pop = 1;
    /** Goes from 0 to 1 while the seat shakes its head at a mistake. */
    double shake = 1;
    boolean flagged;
    /** Counts sit/leave calls, so an older animation can't overwrite a newer one. */
    private int motion;
    /** Where the stage with the pawn ends and the fields begin. */
    private int stageBottom;
    private final Skin skin = new Skin();

    SetupSeat(SetupScreen screen, int index, String initialName, PlayerColor color, boolean computer) {
        super(null);
        this.screen = screen;
        this.index = index;
        this.color = color;
        setOpaque(false);
        swatches = new SetupSwatches(this);
        join = new SetupJoin(index, this::joined);

        name = Field.text("Player name");
        name.setText(initialName);
        name.setFont(Theme.ui(700, 16f));
        name.setHorizontalAlignment(JTextField.CENTER);
        name.getAccessibleContext().setAccessibleName("Name of player " + (index + 1));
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
        who.getAccessibleContext().setAccessibleName("Player " + (index + 1) + " is played by");
        who.onChange(c -> {
            hop();
            screen.refreshStatus();
        });

        remove = new GameButton("", Icon.CLOSE, GameButton.Variant.GHOST).size(30, 12f);
        remove.getAccessibleContext().setAccessibleName("Remove player " + (index + 1));
        remove.setToolTipText("Remove this player");
        remove.onClick(() -> screen.setPlayerCount(index));

        add(name);
        add(swatches);
        add(who);
        add(remove);
        add(join);
    }

    private void typed() {
        Field.flagError(name, false);
        flag(false);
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
        remove.setBounds(w - 10 - 30, 10, 30, 30);
    }

    /** Puts the seat in its first state, without any motion. */
    void place(boolean nowTaken) {
        taken = nowTaken;
        name.setVisible(nowTaken);
        swatches.setVisible(nowTaken);
        who.setVisible(nowTaken);
        join.setVisible(!nowTaken);
    }

    /** A player sits down: the card comes up and the pawn lands on its stand. */
    void sit(int delay) {
        place(true);
        enter(delay);
    }

    /** The card rises into place and the pawn drops onto the stand. Used when the screen opens too. */
    void enter(int delay) {
        if (Anim.reducedMotion()) {
            return;
        }
        int mine = ++motion;
        appear = 0;
        drop = taken ? 0 : 1;
        repaint();
        Anim.delay(delay, () -> {
            Anim.run(460, Anim.Ease.OUT_EXPO, t -> {
                if (mine == motion) {
                    appear = t;
                    repaint();
                }
            });
            if (taken) {
                Anim.delay(120, () -> Anim.run(520, Anim.Ease.OUT_BACK, t -> {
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
        if (appear >= 1 && dx == 0) {
            super.paint(g0);
            return;
        }
        // the card grows the last bit into its place, so it never leaves the seat
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(appear)));
        double k = 0.93 + 0.07 * appear;
        g.translate(getWidth() / 2.0 + dx, getHeight() / 2.0);
        g.scale(k, k);
        g.translate(-getWidth() / 2.0, -getHeight() / 2.0);
        super.paint(g);
        g.dispose();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (!name.isVisible()) {
            return; // a free seat: the Join button paints it
        }
        Graphics2D g = Theme.quality(g0);
        Color c = Theme.player(color);
        SetupStand s = SetupStand.of(getWidth(), stageBottom);
        // the card and the lit stand stay the same from frame to frame, so they are kept as a picture
        skin.paint(g, getWidth(), getHeight(), color + "/" + flagged + "/" + who.value(), gs -> paintCard(gs, c, s));
        paintLive(g, c, s);
        g.dispose();
    }

    /** The card: dark glass in the color of the player, the lamp, the stand and the label. */
    private void paintCard(Graphics2D g, Color c, SetupStand s) {
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D card = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 26, 26);
        g.setColor(new Color(27, 13, 7, 214));
        g.fill(card);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(c, 0.36f), 0, h * 0.7f, Theme.alpha(c, 0.04f)));
        g.fill(card);

        Graphics2D gs = (Graphics2D) g.create();
        gs.clip(card);
        s.paint(gs, c);
        gs.dispose();

        // "PLAYER 1" in the corner
        g.setFont(SetupScreen.spaced(Theme.ui(800, 12f), 0.12));
        g.setColor(Theme.mix(c, Color.WHITE, 0.55f));
        String label = "PLAYER " + (index + 1);
        g.drawString(label, 18, 29);
        if (who.value()) {
            // a computer seat says so next to its number
            float x = 18 + g.getFontMetrics().stringWidth(label) + 10;
            g.setColor(Theme.alpha(Theme.CHALK, 0.6f));
            g.drawString("\u00B7  COMPUTER", x, 29);
        }

        g.setColor(flagged ? Theme.DANGER : Theme.alpha(Theme.mix(c, Color.WHITE, 0.15f), 0.75f));
        g.setStroke(new BasicStroke(flagged ? 2.2f : 1.5f));
        g.draw(card);
    }

    /** What moves on the card: the strip of light, the small lights in the lamp, the pawn and the badge. */
    private void paintLive(Graphics2D g, Color c, SetupStand s) {
        double cx = s.cx();
        double gy = s.gy();
        double foot = s.foot();
        if (screen.live()) {
            double t = screen.time() + index * 1.3;
            // the strip of light breathes
            float breath = (float) (0.5 + 0.5 * Math.sin(t * 1.5));
            g.setStroke(new BasicStroke((float) Math.max(1.4, s.thick() * 0.16), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.alpha(Color.WHITE, 0.55f * breath));
            g.draw(s.strip());
            // small lights rise in the lamp
            for (int i = 0; i < 4; i++) {
                double life01 = (t * 0.22 + i * 0.25 + index * 0.13) % 1.0;
                double sx = cx + Math.sin(i * 2.4 + index + t * 0.6) * s.rx() * 0.62;
                double sy = gy - life01 * foot * 3.2;
                float a = (float) (Math.sin(life01 * Math.PI) * 0.75);
                double d = 2 + (i % 2);
                g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.7f), a));
                g.fill(new Ellipse2D.Double(sx - d / 2, sy - d / 2, d, d));
            }
        }

        // the pawn: it drops in when the player sits down and hops once after a change
        Piece3D.Sprite sprite = screen.pawn(color);
        double fall = (1 - drop) * foot * 2.6;
        double lift = pop < 1 ? Math.abs(Math.sin(pop * Math.PI)) * foot * 0.6 * (1 - pop * 0.4) : 0;
        double up = fall + lift;
        double near = 1 / (1 + up / (foot * 0.9));
        g.setColor(new Color(0, 0, 0, (int) (120 * near)));
        g.fill(new Ellipse2D.Double(cx - foot * 1.12 * near, gy - foot * 0.36 * near, foot * 2.24 * near, foot * 0.72 * near));
        if (sprite != null) {
            Graphics2D gp = (Graphics2D) g.create();
            SetupScreen.fade(gp, drop * 2.2);
            Piece3D.draw(gp, sprite, cx, gy - up, foot);
            gp.dispose();
        }

        // person or computer, on a round badge at the foot of the stand
        double b = Math.max(26, foot * 0.72);
        double grow = pop < 1 ? 0.6 + 0.4 * Anim.Ease.OUT_BACK.apply(pop) : 1;
        Graphics2D gb = (Graphics2D) g.create();
        gb.translate(cx + s.rx() * 0.80, gy + s.thick() * 0.4);
        gb.scale(grow, grow);
        gb.setColor(new Color(0, 0, 0, 90));
        gb.fill(new Ellipse2D.Double(-b / 2, -b / 2 + 2, b, b));
        gb.setColor(Theme.INK);
        gb.fill(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
        gb.setColor(Theme.mix(c, Color.WHITE, 0.3f));
        gb.setStroke(new BasicStroke(1.8f));
        gb.draw(new Ellipse2D.Double(-b / 2, -b / 2, b, b));
        Icons.draw(gb, who.value() ? Icon.BOT : Icon.USER, -b * 0.3, -b * 0.3, b * 0.6, Theme.CHALK);
        gb.dispose();
    }
}
