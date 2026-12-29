package View.game;

import Model.BotStyle;
import Model.Player;
import View.ui.Anim;
import View.ui.BotLook;
import View.ui.DamascusCard;
import View.ui.Icons;
import View.ui.OldLook;
import View.ui.StillFrame;
import View.ui.Text;
import View.ui.Theme;
import View.ui.Words;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** Shows whose turn it is, with the player's name and color (P-DIC-1). */
final class TurnCard extends JComponent {
    /** How strong the color of the player is at the start and at the end of the card. */
    private static final float COLORED = 0.42f;
    private static final float COLOR_LEFT = 0.04f;
    /** How much stronger its start gets when a turn begins. */
    private static final float FLASH = 0.3f;
    private static final int COATS = 24;
    /** The round picture of the man: its size and its place from the side. */
    private static final double MAN = 68;
    private static final double MAN_X = 16;

    private final Supplier<Player> shown;
    private TurnTimer timer;
    /** The name of the player of the alligator while it is its turn, or null. */
    private String alligator;
    private double flash;
    private final StillFrame still = new StillFrame();
    /** The parts of the card, for the moment when it lights up. */
    private final StillFrame ground = new StillFrame();
    private final StillFrame light = new StillFrame();
    private final StillFrame front = new StillFrame();
    /** The guardian of a player who has a power, or null in a normal game. */
    private PowerButton power;
    private String hint = "Roll the dice";

    /** The card asks for the player each time it is drawn. */
    TurnCard(Supplier<Player> shown) {
        this.shown = shown;
        setPreferredSize(new Dimension(360, 96));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
    }

    /** The ring of this timer is drawn on the card while it runs. */
    void setTimer(TurnTimer turnTimer) {
        timer = turnTimer;
    }

    /** The game has powers: the guardian stands at the end of the card. */
    void setPower(PowerButton button) {
        power = button;
        add(button);
    }

    @Override
    public void doLayout() {
        if (power != null) {
            int x = Words.rightToLeft() ? 6 : getWidth() - PowerButton.SIZE - 6;
            power.setBounds(x, (getHeight() - PowerButton.SIZE) / 2, PowerButton.SIZE, PowerButton.SIZE);
        }
    }

    /** The room at the end of the card that the clock and the guardian take. */
    private int taken(boolean timed) {
        return (timed ? 66 : 20) + (power != null && power.isVisible() ? PowerButton.SIZE - 8 : 0);
    }

    /** It is the turn of the alligator, or not when the name is null. */
    void setAlligator(String name) {
        alligator = name;
        repaint();
    }

    /** The character of a computer, next to the words "Yellow's turn". */
    private static void paintStyle(Graphics2D g, BotStyle style, double x, double y, double end) {
        Icons.draw(g, BotLook.icon(style), x, y - 12, 15, BotLook.color(style));
        g.setFont(Text.shrink(g, Theme.ui(700, 13.5f), style.displayName(), (float) (end - x - 20)));
        g.setColor(Theme.mix(BotLook.color(style), Color.WHITE, 0.3f));
        Words.draw(g, style.displayName(), x + 20, y);
    }

    /** Short help text under the name of the player. */
    void setHint(String text) {
        hint = text;
        repaint();
    }

    void flash() {
        Anim.run(700, Anim.Ease.OUT_CUBIC, t -> {
            flash = 1 - t;
            repaint();
        });
    }

    @Override
    protected void paintComponent(Graphics g0) {
        boolean timed = timer != null && timer.isShown();
        Player p = shown.get();
        boolean powered = power != null && power.isVisible();
        List<Object> now = Arrays.asList(p.color(), p.name(), p.style(), alligator, hint, timed, powered);
        if (flash > 0) {
            // only the strength of the light and the size of the man change, so the rest is drawn once
            Graphics2D g = Theme.quality(g0.create());
            ground.paint(g, getWidth(), getHeight(), now, this::paintGround);
            Composite whole = g.getComposite();
            g.setComposite(AlphaComposite.SrcOver.derive((float) flash));
            light.paint(g, getWidth(), getHeight(), now, this::paintLight);
            g.setComposite(whole);
            front.paint(g, getWidth(), getHeight(), now, this::paintFront);
            paintMan(g);
            g.dispose();
        } else {
            still.paint(g0, getWidth(), getHeight(), now, g -> {
                paintGround(g);
                paintFront(g);
                paintMan(g);
            });
        }
        if (timed) {
            Graphics2D g = Theme.quality(g0);
            Words.turn(g, getWidth());
            timer.paint(g, getWidth() + 28 - taken(true), 36, 20);
            g.dispose();
        }
    }

    private Color color() {
        return alligator == null ? Theme.player(shown.get().color()) : new Color(0xEB403A);
    }

    private Shape plate() {
        return DamascusCard.plate(1, 1, getWidth() - 2, getHeight() - 2, 14);
    }

    /** The dark card with the color of the player on it. */
    private void paintGround(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        g.setColor(OldLook.or(new Color(6, 23, 27, 160), new Color(27, 13, 6, 190)));
        g.fill(plate());
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(color(), COLORED), getWidth(), 0, Theme.alpha(color(), COLOR_LEFT)));
        g.fill(plate());
        g.dispose();
    }

    /**
     * A second coat of the same color. Over the first one it gives exactly the color of a single coat that is
     * {@link #FLASH} stronger at its start.
     */
    private void paintLight(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        float[] places = new float[COATS + 1];
        Color[] colors = new Color[COATS + 1];
        for (int i = 0; i <= COATS; i++) {
            float x = i / (float) COATS;
            float first = COLORED + (COLOR_LEFT - COLORED) * x;
            places[i] = x;
            colors[i] = Theme.alpha(color(), FLASH * (1 - x) / (1 - first));
        }
        g.setPaint(new LinearGradientPaint(0, 0, getWidth(), 0, places, colors));
        g.fill(plate());
        g.dispose();
    }

    /** The man who plays now; he comes a little closer when his turn starts. */
    private void paintMan(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        if (alligator == null) {
            DamascusArt.medallion(g, shown.get().color(), MAN_X + MAN / 2, getHeight() / 2.0, MAN / 2 + flash * 4);
        } else {
            HuntArt.medallion(g, MAN_X + MAN / 2, getHeight() / 2.0, MAN / 2 + flash * 4);
        }
        g.dispose();
    }

    /** The lines and the words of the card. */
    private void paintFront(Graphics2D g0) {
        Graphics2D g = Theme.quality(g0);
        Words.turn(g, getWidth());
        Player p = shown.get();
        Color c = color();
        boolean timed = timer != null && timer.isShown();
        int w = getWidth();
        int h = getHeight();
        Shape shape = plate();
        g.setColor(OldLook.or(Theme.alpha(c, 0.7f), DamascusCard.BRASS));
        g.setStroke(new BasicStroke(OldLook.on() ? 1.2f : 1.8f));
        g.draw(shape);
        g.setStroke(new BasicStroke(1f));
        if (!OldLook.on()) {
            g.setColor(Theme.alpha(DamascusCard.BRASS, 0.35f));
            g.draw(DamascusCard.plate(5, 5, w - 10, h - 10, 12));
        }

        double y = (h - 56) / 2.0;
        float tx = (float) (MAN_X + MAN + 16);
        g.setFont(Theme.ui(600, 12.5f));
        g.setColor(Theme.alpha(Theme.CHALK, 0.75f));
        String turn = alligator == null ? p.color().displayName() + "'s turn" : "The alligator's turn";
        Words.draw(g, turn, tx, (float) (y + 16));
        if (alligator == null && p.style() != BotStyle.NORMAL) {
            paintStyle(g, p.style(), tx + Words.width(g.getFontMetrics(), turn) + 12, y + 16, w - taken(timed));
        }
        g.setFont(Theme.display(900, 21f));
        g.setColor(Theme.CHALK);
        FontMetrics fm = g.getFontMetrics();
        String name = alligator == null ? p.name() : alligator;
        while (Words.width(fm, name) > w - tx - taken(timed) && name.length() > 3) {
            name = name.substring(0, name.length() - 1);
        }
        Words.drawAsIs(g, name, tx, (float) (y + 40));
        g.setFont(Text.shrink(g, Theme.ui(500, 13.5f), hint, w - tx - (power != null && power.isVisible() ? PowerButton.SIZE + 4 : 8)));
        g.setColor(Theme.CHALK_DIM);
        Words.draw(g, hint, tx, (float) (y + 60));
        g.dispose();
    }
}
