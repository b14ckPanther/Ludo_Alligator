package View.screens;

import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * The lit stand on a seat of the Setup screen: where it is on the card, how
 * big the pawn is, and how the lamp and the stand are drawn.
 */
record SetupStand(double cx, double gy, double foot, double rx, double ry, double thick) {

    /** The stand for a card of this width, whose stage ends at stageBottom. */
    static SetupStand of(int w, int stageBottom) {
        double room = stageBottom - 36;
        double foot = Math.max(16, Math.min(Math.min(SetupScreen.PAWN_FOOT, w * 0.17), room / 3.95));
        double rx = foot * 1.8;
        double ry = rx * 0.46;
        double thick = foot * 0.36;
        // the stand sits low on the stage; on a tall card the pawn and the stand move to the middle
        double spare = Math.max(0, room - foot * 3.95);
        return new SetupStand(w / 2.0, stageBottom - 8 - thick - ry - spare * 0.42, foot, rx, ry, thick);
    }

    /** The lamp over the seat and the stand under it, in the color of the player. */
    void paint(Graphics2D g, Color c) {
        Color light = Theme.mix(c, Color.WHITE, 0.45f);

        // the lamp: a cone of light from above and a glow behind the pawn
        Path2D.Double cone = new Path2D.Double();
        cone.moveTo(cx - foot * 0.5, -2);
        cone.lineTo(cx + foot * 0.5, -2);
        cone.lineTo(cx + rx * 1.05, gy + ry * 0.4);
        cone.lineTo(cx - rx * 1.05, gy + ry * 0.4);
        cone.closePath();
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(light, 0.26f), 0, (float) gy, Theme.alpha(light, 0.03f)));
        g.fill(cone);
        double halo = foot * 3.3;
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(cx, gy - foot * 1.25), (float) halo,
                new float[]{0f, 1f}, new Color[]{Theme.alpha(c, 0.44f), Theme.alpha(c, 0f)}));
        g.fill(new Ellipse2D.Double(cx - halo, gy - foot * 1.25 - halo, halo * 2, halo * 2));

        // light on the floor round the stand
        double fx = rx * 1.55;
        double fyr = ry * 1.9;
        g.setPaint(new RadialGradientPaint(new Rectangle2D.Double(cx - fx, gy + thick - fyr, fx * 2, fyr * 2),
                new float[]{0.3f, 1f}, new Color[]{Theme.alpha(c, 0.56f), Theme.alpha(c, 0f)},
                RadialGradientPaint.CycleMethod.NO_CYCLE));
        g.fill(new Ellipse2D.Double(cx - fx, gy + thick - fyr, fx * 2, fyr * 2));

        // the stand: a low round block with a strip of light round it
        Path2D.Double side = new Path2D.Double();
        side.moveTo(cx - rx, gy);
        side.lineTo(cx - rx, gy + thick);
        side.append(new Arc2D.Double(cx - rx, gy + thick - ry, rx * 2, ry * 2, 180, 180, Arc2D.OPEN), true);
        side.lineTo(cx + rx, gy);
        side.closePath();
        Color deep = Theme.mix(c, Theme.INK, 0.72f);
        g.setPaint(new LinearGradientPaint((float) (cx - rx), 0, (float) (cx + rx), 0, new float[]{0f, 0.3f, 1f},
                new Color[]{Theme.mix(c, Theme.INK, 0.6f), Theme.mix(c, Theme.INK, 0.42f), Theme.mix(deep, Color.BLACK, 0.35f)}));
        g.fill(side);
        Arc2D.Double strip = strip();
        g.setStroke(new BasicStroke((float) Math.max(3, thick * 0.5), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(c, 0.4f));
        g.draw(strip);
        g.setStroke(new BasicStroke((float) Math.max(1.4, thick * 0.16), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.6f), 0.85f));
        g.draw(strip);

        // its top, lit from above, with a ring where the pawn stands
        Ellipse2D.Double top = new Ellipse2D.Double(cx - rx, gy - ry, rx * 2, ry * 2);
        g.setPaint(new RadialGradientPaint(new Rectangle2D.Double(cx - rx, gy - ry, rx * 2, ry * 2),
                new float[]{0f, 1f}, new Color[]{Theme.mix(c, Theme.INK, 0.25f), Theme.mix(c, Theme.INK, 0.74f)},
                RadialGradientPaint.CycleMethod.NO_CYCLE));
        g.fill(top);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.55f), 0.9f));
        g.draw(top);
        g.setColor(Theme.alpha(Theme.mix(c, Color.WHITE, 0.5f), 0.35f));
        g.draw(new Ellipse2D.Double(cx - rx * 0.74, gy - ry * 0.74, rx * 1.48, ry * 1.48));
    }

    /** The strip of light round the front of the stand. */
    Arc2D.Double strip() {
        return new Arc2D.Double(cx - rx, gy + thick * 0.5 - ry, rx * 2, ry * 2, 180, 180, Arc2D.OPEN);
    }
}
