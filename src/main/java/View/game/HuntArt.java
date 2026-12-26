package View.game;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/** The pictures of The Hunt. They are read when a hunt opens and are not kept after it. */
public final class HuntArt {
    private HuntArt() {
    }

    /** The 3D alligator with an open mouth, seen from low in front of it. Its nose is on the right. */
    public static BufferedImage alligator() {
        double size = 100;
        double sin = Math.sin(Math.toRadians(38));
        double cos = Math.cos(Math.toRadians(38));
        double[][] camera = {{size, 0, 0, 0}, {0, size * sin, -size * cos, 0},
            {-0.055, -0.035 * cos, -0.035 * sin, 1}};
        AlligatorPainter painter = new AlligatorPainter(AlligatorModel.load());
        painter.draw(new AlligatorPainter.Pose(u -> new Point2D.Double(u, 0.16 * Math.sin(u * 0.9)),
                AlligatorModel.LENGTH, 1, 0, 1, 0.7, 0.07, 0.5, 0, 0), camera, 1.6);
        return painter.cutOut();
    }

    /** The ending that only a perfect hunt shows. */
    static BufferedImage secretEnding() {
        return DamascusArt.read("hunt/ending.jpg");
    }
}
