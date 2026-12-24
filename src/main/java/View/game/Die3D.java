package View.game;

import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Draws a die as a real cube that can turn in every direction. When it lies
 * still ({@code spin} is 0) the rolled number is on top, seen from above, with
 * a little of two sides showing.
 */
final class Die3D {
    /** Each side: the direction it faces, then its own right and down directions. */
    private static final double[][][] SIDES = {
            {{0, -1, 0}, {1, 0, 0}, {0, 0, 1}},
            {{0, 1, 0}, {1, 0, 0}, {0, 0, -1}},
            {{1, 0, 0}, {0, 0, -1}, {0, 1, 0}},
            {{-1, 0, 0}, {0, 0, 1}, {0, 1, 0}},
            {{0, 0, 1}, {1, 0, 0}, {0, 1, 0}},
            {{0, 0, -1}, {-1, 0, 0}, {0, 1, 0}}};
    private static final double REST_X = -0.92;
    private static final double REST_Y = -0.62;

    private Die3D() { }

    /** The numbers on the six sides when this number is on top; opposite sides add up to 7. */
    static int[] numbers(int up) {
        int right = up == 2 || up == 5 ? 3 : 2;
        int front = up == 1 || up == 6 ? 4 : 6;
        return new int[]{up, 7 - up, right, 7 - right, front, 7 - front};
    }

    /**
     * @param number the number on top, or 0 for a die that shows "?"
     * @param size   the length of an edge
     * @param spin   how far the die still has to turn, in whole turns; 0 is lying still
     */
    static void paint(Graphics2D g0, double cx, double cy, double size, int number, Color tint, double spin) {
        double ax = REST_X + spin * Math.PI * 2;
        double ay = REST_Y - spin * Math.PI * 2 * 0.7;
        double az = spin * Math.PI * 0.6;
        int[] numbers = number == 0 ? new int[6] : numbers(number);
        double[][][] turned = new double[6][3][];
        for (int i = 0; i < 6; i++) {
            for (int k = 0; k < 3; k++) {
                turned[i][k] = turn(SIDES[i][k], ax, ay, az);
            }
        }
        for (int i = 0; i < 6; i++) {
            if (turned[i][0][2] > 0.01) {
                paintSide(g0, cx, cy, size, turned[i], numbers[i], tint);
            }
        }
    }

    private static void paintSide(Graphics2D g0, double cx, double cy, double size, double[][] side, int number, Color tint) {
        double h = size / 2;
        double[] n = side[0];
        double[] r = side[1];
        double[] d = side[2];
        Graphics2D g = (Graphics2D) g0.create();
        // from here on the side is a flat square from -h to h
        g.transform(new AffineTransform(r[0], r[1], d[0], d[1], cx + n[0] * h, cy + n[1] * h));
        // the light comes from the upper left, in front of the die
        double light = Math.max(0, -0.38 * n[0] - 0.62 * n[1] + 0.68 * n[2]);
        Color base = Theme.mix(Theme.mix(tint, Color.BLACK, 0.55f), Theme.mix(tint, Color.WHITE, 0.16f), (float) Math.min(1, light));
        g.setColor(Theme.mix(base, Color.BLACK, 0.16f));
        Path2D square = new Path2D.Double();
        square.moveTo(-h, -h);
        square.lineTo(h, -h);
        square.lineTo(h, h);
        square.lineTo(-h, h);
        square.closePath();
        g.fill(square);
        RoundRectangle2D face = new RoundRectangle2D.Double(-h * 0.96, -h * 0.96, h * 1.92, h * 1.92, size * 0.26, size * 0.26);
        g.setPaint(new GradientPaint((float) -h, (float) -h, Theme.mix(base, Color.WHITE, 0.22f), (float) h, (float) h, base));
        g.fill(face);
        g.setColor(new Color(255, 255, 255, (int) (30 + 70 * Math.min(1, light))));
        g.setStroke(new BasicStroke((float) (size * 0.018)));
        g.draw(face);
        if (number == 0) {
            g.setFont(Theme.display(900, (float) (size * 0.56)));
            g.setColor(new Color(255, 255, 255, 170));
            var fm = g.getFontMetrics();
            g.drawString("?", -fm.stringWidth("?") / 2f, (fm.getAscent() - fm.getDescent()) / 2f);
        } else {
            double pip = size * 0.092;
            for (double[] p : pips(number, size * 0.26)) {
                g.setColor(new Color(0, 0, 0, 70));
                g.fill(new Ellipse2D.Double(p[0] - pip, p[1] - pip * 0.8, pip * 2, pip * 2));
                g.setColor(Theme.mix(new Color(0xFFFDF6), Color.BLACK, (float) (0.35 * (1 - Math.min(1, light + 0.2)))));
                g.fill(new Ellipse2D.Double(p[0] - pip, p[1] - pip, pip * 2, pip * 2));
            }
        }
        g.dispose();
    }

    static double[][] pips(int number, double o) {
        return switch (number) {
            case 1 -> new double[][]{{0, 0}};
            case 2 -> new double[][]{{-o, -o}, {o, o}};
            case 3 -> new double[][]{{-o, -o}, {0, 0}, {o, o}};
            case 4 -> new double[][]{{-o, -o}, {o, -o}, {-o, o}, {o, o}};
            case 5 -> new double[][]{{-o, -o}, {o, -o}, {0, 0}, {-o, o}, {o, o}};
            default -> new double[][]{{-o, -o}, {o, -o}, {-o, 0}, {o, 0}, {-o, o}, {o, o}};
        };
    }

    private static double[] turn(double[] v, double ax, double ay, double az) {
        double x = v[0] * Math.cos(az) - v[1] * Math.sin(az);
        double y = v[0] * Math.sin(az) + v[1] * Math.cos(az);
        double z = v[2];
        double x2 = x * Math.cos(ay) + z * Math.sin(ay);
        double z2 = -x * Math.sin(ay) + z * Math.cos(ay);
        double y3 = y * Math.cos(ax) - z2 * Math.sin(ax);
        double z3 = y * Math.sin(ax) + z2 * Math.cos(ax);
        return new double[]{x2, y3, z3};
    }
}
