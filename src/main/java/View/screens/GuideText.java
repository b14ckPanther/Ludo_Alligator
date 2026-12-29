package View.screens;

import View.ui.Theme;
import View.ui.Words;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The text of one chapter of the guide, in its column on the right of the
 * page. It is laid out once per size and drawn in blocks: the kicker with
 * the big number, the headline, the lead and the three steps. Each block is
 * painted once into a picture with the pixels of the screen, and then only
 * copied; a step is drawn again only while its light comes or goes.
 */
final class GuideText {
    /** Blocks before the steps: the kicker with the number, the headline and the lead. */
    static final int STEPS_FROM = 3;

    private final GuideChapter of;
    private final double x;
    private final double width;
    private final int h;
    private final double scale;
    private final float k;
    private final Font kicker;
    private final Font headline;
    private final Font lead;
    private final Font stepTitle;
    private final Font stepText;
    private final Font number;
    private final Font badgeFont;
    private final FontMetrics hm;
    private final FontMetrics lm;
    private final FontMetrics tm;
    private final FontMetrics sm;
    private final List<String> headLines;
    private final List<String> leadLines;
    private final List<List<String>> stepLines = new ArrayList<>();
    private final double badge;
    private final double indent;
    /** Where each block starts (y of its first line, before it is drawn). */
    private final double[] tops;
    private final Rectangle2D[] bounds;
    /** The pictures: [block][0] with the step dark, [block][1] with it lit (only for steps). */
    private final BufferedImage[][] pictures;
    private final Rectangle[] places;

    /**
     * @param x     where the column starts in the page
     * @param width how wide it is
     * @param h     how high the page is
     * @param scale screen pixels per unit
     */
    GuideText(GuideChapter of, double x, double width, int h, double scale) {
        this.of = of;
        this.x = x;
        this.width = width;
        this.h = h;
        this.scale = scale;
        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(scratch.createGraphics());
        // bigger letters in a big window; smaller ones if the text would not fit
        float size = (float) Math.max(0.85, Math.min(1.2, Math.min(width / 440.0, h / 470.0)));
        while (size > 0.7f && textHeight(g, of, width, size) > h - 30) {
            size -= 0.05f;
        }
        k = size;
        kicker = Theme.spaced(Theme.ui(700, size(13f * k)), 0.1f);
        headline = headlineFont(k);
        lead = leadFont(k);
        stepTitle = stepTitleFont(k);
        stepText = stepTextFont(k);
        number = Theme.display(900, size(150f * k));
        badgeFont = Theme.display(700, size(13f * k));
        hm = g.getFontMetrics(headline);
        lm = g.getFontMetrics(lead);
        tm = g.getFontMetrics(stepText);
        sm = g.getFontMetrics(stepTitle);
        badge = 32 * k;
        indent = badge + 14 * k;
        headLines = wrap(Words.say(of.headline()), hm, width);
        leadLines = wrap(Words.say(of.lead()), lm, width);
        for (GuideChapter.Step step : of.steps()) {
            stepLines.add(wrap(Words.say(step.text()), tm, width - indent - 12 * k));
        }
        g.dispose();

        int blocks = STEPS_FROM + of.steps().size();
        tops = new double[blocks];
        bounds = new Rectangle2D[blocks];
        pictures = new BufferedImage[blocks][2];
        places = new Rectangle[blocks];
        double y = Math.max(22, (h - textHeight(Theme.quality(scratch.createGraphics()), of, width, k)) / 2 + 4);
        placeBlocks(y);
    }

    /** Finds the place of every block, one under the other from y down. */
    private void placeBlocks(double y) {
        double right = x + width + 44;
        tops[0] = y;
        bounds[0] = new Rectangle2D.Double(x - (Words.rightToLeft() ? 24 * k : 4), y - 40 * k - 10,
                right - x + (Words.rightToLeft() ? 28 * k : 4), 170 * k + 20);
        y += 20 * k;
        tops[1] = y;
        double headH = headLines.size() * hm.getHeight() * 0.92;
        bounds[1] = new Rectangle2D.Double(x - 4, y - hm.getHeight() * 0.4, width + 8, headH + hm.getHeight() * 0.6);
        y += headH + 12 * k;
        tops[2] = y;
        double leadH = leadLines.size() * lm.getHeight();
        bounds[2] = new Rectangle2D.Double(x - 4, y - 4, width + 8, leadH + lm.getHeight() * 0.4 + 4);
        y += leadH + 22 * k;
        for (int i = 0; i < of.steps().size(); i++) {
            tops[STEPS_FROM + i] = y;
            double rowH = rowHeight(i);
            bounds[STEPS_FROM + i] = new Rectangle2D.Double(x - (Words.rightToLeft() ? 0 : 12 * k) - 3, y - 2 * k - 3, width + 12 * k + 6, rowH + 6);
            y += rowH + 8 * k;
        }
    }

    boolean fits(GuideChapter chapter, double atX, double atWidth, int atH, double atScale) {
        return chapter == of && atX == x && atWidth == width && atH == h && atScale == scale;
    }

    /** Draws all the pictures now (any thread), so the first frame of the page doesn't have to. */
    GuideText warm() {
        for (int b = 0; b < tops.length; b++) {
            pictures[b][0] = picture(b, 0);
            if (b >= STEPS_FROM) {
                pictures[b][1] = picture(b, 1);
            }
        }
        return this;
    }

    int blocks() {
        return tops.length;
    }

    /** Where a block is in the page; a little bigger than what it draws. */
    Rectangle2D bounds(int block) {
        return bounds[block];
    }

    private double rowHeight(int step) {
        return sm.getHeight() + stepLines.get(step).size() * tm.getHeight() + 14 * k;
    }

    /**
     * Draws one block, dx to the side.
     *
     * @param on how lit the step is (0 to 1); only for the steps
     */
    void paint(Graphics2D g, int block, double on, double dx) {
        Rectangle clip = g.getClipBounds();
        Rectangle2D box = bounds[block];
        if (clip != null && !clip.intersects(box.getX() + dx, box.getY(), box.getWidth(), box.getHeight())) {
            return;
        }
        boolean step = block >= STEPS_FROM;
        if (step && on > 0.004 && on < 0.996) {
            // the light is coming or going: drawn as it is now
            Graphics2D gl = (Graphics2D) g.create();
            gl.translate(dx, 0);
            draw(gl, block, on);
            gl.dispose();
            return;
        }
        int lit = step && on >= 0.996 ? 1 : 0;
        BufferedImage picture = pictures[block][lit];
        if (picture == null) {
            picture = picture(block, lit);
            pictures[block][lit] = picture;
        }
        Rectangle place = places[block];
        AffineTransform at = g.getTransform();
        if (at.getShearX() == 0 && at.getShearY() == 0 && Math.abs(at.getScaleX() - scale) < 1e-6
                && Math.abs(at.getScaleY() - scale) < 1e-6) {
            Point2D.Double corner = new Point2D.Double(dx, 0);
            at.transform(corner, corner);
            Graphics2D gd = (Graphics2D) g.create();
            gd.setTransform(new AffineTransform());
            gd.drawImage(picture, (int) Math.round(corner.x) + place.x, (int) Math.round(corner.y) + place.y, null);
            gd.dispose();
        } else {
            AffineTransform put = AffineTransform.getTranslateInstance(dx + place.x / scale, place.y / scale);
            put.scale(1 / scale, 1 / scale);
            g.drawImage(picture, put, null);
        }
    }

    private BufferedImage picture(int block, int lit) {
        Rectangle2D box = bounds[block];
        int x0 = (int) Math.floor(box.getMinX() * scale);
        int y0 = (int) Math.floor(box.getMinY() * scale);
        int x1 = (int) Math.ceil(box.getMaxX() * scale);
        int y1 = (int) Math.ceil(box.getMaxY() * scale);
        places[block] = new Rectangle(x0, y0, x1 - x0, y1 - y0);
        BufferedImage image = new BufferedImage(Math.max(1, x1 - x0), Math.max(1, y1 - y0),
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D raw = image.createGraphics();
        Graphics2D g = Theme.quality(raw);
        g.translate(-x0, -y0);
        g.scale(scale, scale);
        draw(g, block, lit);
        g.dispose();
        raw.dispose();
        return image;
    }

    /** Draws a block straight, in the coordinates of the page. */
    private void draw(Graphics2D g, int block, double on) {
        if (Words.rightToLeft()) {
            g.translate(2 * x, 0);
            Words.turn(g, width);
        }
        double y = tops[block];
        switch (block) {
            case 0 -> {
                // the chapter number, very big and very faint, behind the text
                g.setFont(number);
                g.setColor(Theme.alpha(of.accent(), 0.09f));
                String n = "0" + of.number();
                Words.draw(g, n, (float) (x + width - Words.width(g.getFontMetrics(), n) + 16 * k), (float) (y + 96 * k));
                g.setFont(kicker);
                g.setColor(Theme.mix(of.accent(), Color.WHITE, 0.2f));
                Words.draw(g, Words.say("CHAPTER " + of.number()) + "  /  " + (Words.rightToLeft() ? Words.say(of.title()) : of.title().toUpperCase()), (float) x, (float) (y + 13 * k));
            }
            case 1 -> {
                g.setFont(headline);
                g.setColor(Theme.CHALK);
                for (String line : headLines) {
                    y += hm.getHeight() * 0.92;
                    Words.draw(g, line, (float) x, (float) (y - hm.getDescent() * 0.6));
                }
            }
            case 2 -> {
                g.setFont(lead);
                g.setColor(Theme.mix(Theme.CHALK, Theme.CHALK_DIM, 0.35f));
                for (String line : leadLines) {
                    y += lm.getHeight();
                    Words.draw(g, line, (float) x, (float) (y - lm.getDescent()));
                }
            }
            default -> drawStep(g, block - STEPS_FROM, y, on);
        }
    }

    private void drawStep(Graphics2D g, int i, double y, double on) {
        GuideChapter.Step step = of.steps().get(i);
        List<String> lines = stepLines.get(i);
        double rowH = rowHeight(i);
        if (on > 0) {
            RoundRectangle2D row = new RoundRectangle2D.Double(x - 12 * k, y - 2 * k, width + 12 * k, rowH, 20 * k, 20 * k);
            g.setColor(Theme.alpha(of.accent(), (float) (0.13 * on)));
            g.fill(row);
            g.setColor(Theme.alpha(of.accent(), (float) (0.45 * on)));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(row);
        }

        double by = y + 6 * k;
        Ellipse2D circle = new Ellipse2D.Double(x, by, badge, badge);
        g.setColor(Theme.mix(Theme.alpha(of.accent(), 0.2f), of.accent(), (float) on));
        g.fill(circle);
        g.setColor(Theme.alpha(of.accent(), 0.8f));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(circle);
        g.setFont(badgeFont);
        g.setColor(Theme.mix(Theme.mix(of.accent(), Color.WHITE, 0.45f), Theme.INK, (float) on));
        String n = String.valueOf(i + 1);
        Words.draw(g, n, (float) (x + badge / 2 - Words.width(g.getFontMetrics(), n) / 2.0),
                (float) (by + badge / 2 + g.getFontMetrics().getAscent() * 0.36));

        g.setFont(stepTitle);
        g.setColor(Theme.CHALK);
        double ty = y + 4 * k + sm.getAscent();
        Words.draw(g, step.title(), (float) (x + indent), (float) ty);
        g.setFont(stepText);
        g.setColor(Theme.mix(Theme.CHALK_DIM, Theme.CHALK, (float) (0.45 * on)));
        ty += sm.getDescent();
        for (String line : lines) {
            ty += tm.getHeight();
            Words.draw(g, line, (float) (x + indent), (float) (ty - tm.getDescent()));
        }
    }

    /** Graphics that draw a block with this much of it seen. */
    static Graphics2D faded(Graphics2D g, double alpha) {
        Graphics2D copy = (Graphics2D) g.create();
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, alpha))));
        return copy;
    }

    /** The sign the font has for this, or the plain one if it has none. */
    static String sign(Font font, char wanted, String plain) {
        return font.canDisplay(wanted) ? String.valueOf(wanted) : plain;
    }

    private static Font headlineFont(float k) {
        return Theme.display(900, size(36f * k));
    }

    private static Font leadFont(float k) {
        return Theme.ui(500, size(16.5f * k));
    }

    private static Font stepTitleFont(float k) {
        return Theme.ui(700, size(16.5f * k));
    }

    private static Font stepTextFont(float k) {
        return Theme.ui(500, size(14.5f * k));
    }

    /** How high the text of a chapter is in a column of this width, with letters k times the normal size. */
    private static double textHeight(Graphics2D g, GuideChapter of, double width, float k) {
        FontMetrics hm = g.getFontMetrics(headlineFont(k));
        FontMetrics lm = g.getFontMetrics(leadFont(k));
        FontMetrics tm = g.getFontMetrics(stepTextFont(k));
        FontMetrics sm = g.getFontMetrics(stepTitleFont(k));
        double indent = 46 * k;
        double height = 20 * k + wrap(Words.say(of.headline()), hm, width).size() * hm.getHeight() * 0.92 + 12 * k
                + wrap(Words.say(of.lead()), lm, width).size() * lm.getHeight() + 22 * k;
        for (GuideChapter.Step step : of.steps()) {
            height += sm.getHeight() + wrap(Words.say(step.text()), tm, width - indent - 12 * k).size() * tm.getHeight() + 22 * k;
        }
        return height;
    }

    /** Font sizes in half points, so a window that is dragged bigger doesn't make hundreds of fonts. */
    private static float size(float wanted) {
        return Math.round(wanted * 2) / 2f;
    }

    /** Breaks a text into lines that fit the width. */
    static List<String> wrap(String text, FontMetrics fm, double width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (Words.width(fm, longer) > width && !line.isEmpty()) {
                lines.add(line);
                line = word;
            } else {
                line = longer;
            }
        }
        if (!line.isEmpty()) {
            lines.add(line);
        }
        return lines;
    }
}
