package View.game;

import Model.Piece;
import Model.PlayerColor;
import Model.Square;
import View.ui.Anim;
import View.ui.DrawnOnce;
import View.ui.GlowAtlas;
import View.ui.Memory;
import View.ui.Quality;
import View.ui.Settings;
import View.ui.Theme;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

/**
 * The Damascus night: the board on a table in an old courtyard, seen at an
 * angle. The courtyard and the board are one picture, put together once for
 * every size of the window; what lives on it is drawn over it in every
 * frame: lantern light, gold dust, a gleam that runs over the brass, the
 * pieces, and the camera that moves in on big moments.
 */
final class DamascusBoard {
    private static final Color NIGHT = new Color(0x070404);
    private static final Color FLAME = new Color(0xFFA64A);
    /** One grain of the golden dust, in every strength. */
    private static final GlowAtlas GRAIN = GlowAtlas.of(glowPicture(new Color(0xFFD27A), 64));
    /** The room the side panel needs on the right, in pixels. */
    private static final int SIDE = 418;
    /** Flames that flicker on every table: x, y and radius in the picture, from 0 to 1. */
    private static final double[][] COURTYARD_FLAMES = {{0.172, 0.26, 0.10}, {0.463, 0.23, 0.10}, {0.035, 0.19, 0.13},
            {0.366, 0.17, 0.12}, {0.0, 0.36, 0.09}, {0.69, 0.17, 0.12}};
    private static final double[][] SUNSET_FLAMES = {{0.196, 0.055, 0.16}, {0.914, 0.30, 0.13}};
    private static final double[][] COFFEEHOUSE_FLAMES = {{0.049, 0.04, 0.09}, {0.316, 0.035, 0.09}, {0.602, 0.03, 0.09},
            {0.945, 0.05, 0.09}, {0.306, 0.23, 0.05}, {0.662, 0.24, 0.05}, {0.592, 0.225, 0.04}, {0.849, 0.235, 0.05}};
    /** Size of the picture of a piece in squares, and where its foot is in it. */
    private static final double SPRITE = 2.5;
    private static final double FOOT = 0.785;
    private static final int GLEAMS = 9;

    private final StandingPieces standing = new StandingPieces();
    private final BoardView view;
    private final Settings.Board look;
    private final double[][] flames;
    private final Camera camera = new Camera();
    private final Random random = new Random();
    private final double[][] dust = new double[46][];
    /** The big pictures the room is made of. They are let go soon after, and read again if the window changes its size. */
    private Map<String, BufferedImage> pictures;
    private final Timer letGo = new Timer(4000, e -> {
        pictures = null;
        Memory.tidy(200);
    });
    private BufferedImage room;
    /** The room in more detail, for the film camera; null when the window shows every detail anyway. */
    private BufferedImage sharp;
    private FilmCamera film;
    /** While it is seen, the room and the pieces are glass; null in a normal game. */
    private Xray xray;
    private BufferedImage glass;
    /** The room this glass was made from. */
    private BufferedImage glassOf;
    private final Map<PlayerColor, BufferedImage> glassPieces = new HashMap<>();
    /** What falls over the board; null in a normal game. */
    private WeatherLayer weather;
    /** True while something else is shown first and the weather must wait. */
    private BooleanSupplier weatherWaits = () -> false;
    /** The room without weather, while it may be needed for the next one. */
    private Still plain;
    /** The room in the colors of the weather that comes, or null. */
    private Still coming;
    /** The weather whose colors the room has now. */
    private Settings.Weather worn;
    /** Counts the rooms, so colors made for an old one are thrown away. */
    private int made;

    /** The room at the size of the window, in more detail or null, and its brass. */
    private record Still(BufferedImage room, BufferedImage sharp, BufferedImage gleam) { }
    private BufferedImage gleam;
    private int roomW;
    private int roomH;
    private double roomScale;
    private Projection projection = Projection.flat(0, 0, 1);
    /** Where the picture lies on the screen: left, top and pixels per picture width. */
    private double left;
    private double top;
    private double wide;
    private final Map<Color, BufferedImage> glows = new HashMap<>();
    private final Map<PlayerColor, BufferedImage> scaled = new HashMap<>();
    private int scaledFor;
    private final DrawnOnce[] edges = {new DrawnOnce(), new DrawnOnce(), new DrawnOnce()};
    private BufferedImage shadow;
    /** The last hit: place on the board and time. Anime lines shoot out from it. */
    private Point2D.Double hitAt;
    private double hitTime = -10;

    DamascusBoard(BoardView view, Settings.Board look) {
        this.view = view;
        this.look = look;
        this.flames = switch (look) {
            case COURTYARD -> COURTYARD_FLAMES;
            case SUNSET -> SUNSET_FLAMES;
            case COFFEEHOUSE -> COFFEEHOUSE_FLAMES;
        };
        letGo.setRepeats(false);
        for (int i = 0; i < dust.length; i++) {
            dust[i] = new double[]{random.nextDouble(), random.nextDouble(), 0.3 + random.nextDouble(),
                    random.nextDouble() * 10, 0.4 + random.nextDouble() * 0.6};
        }
    }

    // ------------------------------------------------------------------ layout

    /** The screen area the courtyard fills: everything behind the board and the side panel. */
    private Component stage() {
        Component parent = view.getParent();
        return parent == null ? view : parent;
    }

    Projection projection() {
        Component stage = stage();
        place(stage.getWidth(), stage.getHeight());
        Point at = offset();
        double[] q = new double[8];
        for (int i = 0; i < 8; i += 2) {
            q[i] = left + DamascusArt.CORNERS[i] * wide - at.x;
            q[i + 1] = top + DamascusArt.CORNERS[i + 1] * wide / 1.6 - at.y;
        }
        projection = Projection.through(q, view.n);
        return projection;
    }

    /** The camera of the picture, for things that stand up from the board. */
    double[][] camera3D() {
        return projection.withHeight(top + wide * 0.3125 - offset().y);
    }

    private Point offset() {
        Component stage = stage();
        return stage == view ? new Point() : SwingUtilities.convertPoint(view, 0, 0, stage);
    }

    /** The picture covers the screen, but never so big that the board goes under the side panel. */
    private void place(int w, int h) {
        double cover = Math.max(w, h * 1.6);
        double fits = (w - SIDE) / (DamascusArt.CORNERS[4] + 0.012);
        wide = Math.max(200, Math.min(cover, fits));
        left = 0;
        top = Math.min(0, (h - wide / 1.6) * 0.75);
        if (wide / 1.6 < h) {
            top = (h - wide / 1.6) * 0.5;
        }
    }

    // ------------------------------------------------------------------ the still picture

    private void prepare(int w, int h, double scale) {
        if (room != null && w == roomW && h == roomH && scale == roomScale) {
            return;
        }
        if (pictures == null) {
            pictures = DamascusArt.kinds(view.board).parallelStream()
                    .collect(Collectors.toMap(k -> k, k -> DamascusArt.board(look, view.n, k)));
        }
        place(w, h);
        room = still(w, h, scale);
        double finer = Math.min(2, pictures.get("normal").getWidth() / (wide * scale));
        sharp = film != null && finer > 1.3 ? still(w, h, scale * finer) : null;
        gleam = brassOnly(room);
        made++;
        coming = null;
        if (weather != null) {
            plain = new Still(room, sharp, gleam);
            if (worn != null) {
                wear(dress(plain, worn, scale)); // the window has another size: no fade
            }
        }
        roomW = w;
        roomH = h;
        roomScale = scale;
        letGo.restart();
    }

    /** The courtyard and the board as one picture. */
    private BufferedImage still(int w, int h, double scale) {
        BufferedImage still = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = still.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(scale, scale);
        g.setColor(NIGHT);
        g.fillRect(0, 0, w, h);
        draw(g, "normal");
        double[] q = DamascusArt.CORNERS.clone();
        for (int i = 0; i < 8; i += 2) {
            q[i] = left + q[i] * wide;
            q[i + 1] = top + q[i + 1] * wide / 1.6;
        }
        Projection onStage = Projection.through(q, view.n);
        for (Square sq : view.board.squares()) {
            String kind = DamascusArt.kind(sq);
            if (!kind.equals("normal")) {
                Shape old = g.getClip();
                g.clip(onStage.lay(new Rectangle2D.Double(sq.col(), sq.row(), 1, 1)));
                draw(g, kind);
                g.setClip(old);
            }
        }
        // the edges of the picture sink into the dark, and so does the side of the panel
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.40, h * 0.58), (float) (Math.hypot(w, h) * 0.62),
                new float[]{0.5f, 1f}, new Color[]{new Color(5, 3, 4, 0), new Color(5, 3, 4, 215)}));
        g.fillRect(0, 0, w, h);
        g.setPaint(new java.awt.GradientPaint(w - SIDE - 60, 0, new Color(5, 3, 4, 0), w - SIDE + 120, 0, new Color(5, 3, 4, 150)));
        g.fillRect(w - SIDE - 60, 0, SIDE + 60, h);
        g.dispose();
        return still;
    }

    private void draw(Graphics2D g, String kind) {
        BufferedImage picture = pictures.get(kind);
        double s = wide / picture.getWidth();
        g.drawImage(picture, new AffineTransform(s, 0, 0, s, left, top), null);
    }

    /** Only the brass of the board, brighter and clear everywhere else, at half size. The gleam is drawn with it. */
    private static BufferedImage brassOnly(BufferedImage from) {
        int w = from.getWidth() / 2;
        int h = from.getHeight() / 2;
        // read a copy: a picture whose pixels were taken directly is never kept on the graphics card again
        BufferedImage copy = new BufferedImage(from.getWidth(), from.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D c = copy.createGraphics();
        c.drawImage(from, 0, 0, null);
        c.dispose();
        int[] in = ((DataBufferInt) copy.getRaster().getDataBuffer()).getData();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = in[y * 2 * from.getWidth() + x * 2];
                int r = p >> 16 & 255;
                int gr = p >> 8 & 255;
                int b = p & 255;
                // warm yellow and not too dark: brass
                double brass = Anim.clamp01((gr - b - 22) / 60.0) * Anim.clamp01((r - 50) / 90.0)
                        * Anim.clamp01((gr * 2.2 - r) / 60.0);
                if (brass > 0.03) {
                    out.setRGB(x, y, (int) (brass * 235) << 24 | 0xFFE7AE);
                }
            }
        }
        // a fresh copy, so the picture can stay in the memory of the graphics card
        BufferedImage kept = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = kept.createGraphics();
        g.drawImage(out, 0, 0, null);
        g.dispose();
        return kept;
    }

    /** The camera goes back at once, for a board that will stand still. */
    void rest() {
        camera.rest();
        if (film != null) {
            film.rest();
        }
    }

    /** Where the whole picture of the board lies in a window of this size; a part of it can be outside. */
    Rectangle2D.Double pictureIn(int w, int h) {
        place(w, h);
        return new Rectangle2D.Double(left, top, wide, wide / 1.6);
    }

    /** The free wall over the board in a window of this size: its middle, and how high it is. */
    Rectangle2D.Double wallIn(int w, int h) {
        Rectangle2D.Double picture = pictureIn(w, h);
        double left = picture.x + DamascusArt.CORNERS[0] * picture.width;
        double right = picture.x + DamascusArt.CORNERS[2] * picture.width;
        return new Rectangle2D.Double(left, 0, right - left, picture.y + DamascusArt.CORNERS[1] * picture.height);
    }

    /** Moves the graphics as the camera moves the room, for something that hangs on the wall. */
    void followCamera(Graphics2D g) {
        camera.apply(g, 0, 0);
    }

    void paintRoom(Graphics2D g, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        double scale = g.getTransform().getScaleX();
        prepare(w, h, scale);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        filmed(g, new Point());
        camera.apply(g, 0, 0);
        if (sharp != null && isNear()) {
            double s = scale * sharp.getWidth() / room.getWidth();
            g.scale(1 / s, 1 / s);
            g.drawImage(sharp, 0, 0, null);
            fadeIn(g, coming == null ? null : coming.sharp);
            g.scale(s, s);
            paintLight(g, w, h);
            return;
        }
        g.scale(1 / scale, 1 / scale);
        g.drawImage(room, 0, 0, null);
        fadeIn(g, coming == null ? null : coming.room);
        paintGlass(g, w, h, scale);
        g.scale(scale, scale);
        paintLight(g, w, h);
    }

    // ------------------------------------------------------------------ X-ray

    void setXray(Xray xray) {
        this.xray = xray;
    }

    /** The glass over the room, up to the line that goes over it. It is made beside the game and comes when it is ready. */
    private void paintGlass(Graphics2D g, int w, int h, double scale) {
        if (xray == null || !xray.isOn() && !xray.isSeen()) {
            glass = null;
            glassOf = null;
            return;
        }
        if (glassOf != room) {
            glassOf = room;
            BufferedImage from = room;
            Polygon corners = new Polygon();
            for (int i = 0; i < 8; i += 2) {
                corners.addPoint((int) ((left + DamascusArt.CORNERS[i] * wide) * scale),
                        (int) ((top + DamascusArt.CORNERS[i + 1] * wide / 1.6) * scale));
            }
            Polygon frame = wider(corners, 0.07);
            Thread painter = new Thread(() -> {
                BufferedImage made = GlassLook.room(from, frame, (int) ((w - SIDE - 30) * scale), (int) ((w - SIDE + 60) * scale));
                SwingUtilities.invokeLater(() -> {
                    if (glassOf == from) {
                        glass = made;
                        stage().repaint();
                    }
                });
            }, "xray-glass");
            painter.setDaemon(true);
            painter.start();
        }
        if (glass != null) {
            Shape old = g.getClip();
            if (!xray.isWhole()) {
                g.clip(AffineTransform.getScaleInstance(scale, scale).createTransformedShape(
                        xray.half(view.getWidth(), view.getHeight(), true)));
            }
            g.drawImage(glass, 0, 0, null);
            g.setClip(old);
        }
    }

    /** The same shape, bigger around its middle: the frame of the board lies outside of the squares. */
    private static Polygon wider(Polygon from, double by) {
        double x = IntStream.of(from.xpoints).limit(4).average().orElse(0);
        double y = IntStream.of(from.ypoints).limit(4).average().orElse(0);
        Polygon to = new Polygon();
        for (int i = 0; i < 4; i++) {
            to.addPoint((int) (from.xpoints[i] + (from.xpoints[i] - x) * by * 2), (int) (from.ypoints[i] + (from.ypoints[i] - y) * by * 2));
        }
        return to;
    }

    private boolean isGlass() {
        return xray != null && glass != null && xray.isWhole();
    }

    // ------------------------------------------------------------------ weather

    void setWeather(WeatherLayer weather) {
        this.weather = weather;
        if (weather != null && room != null && plain == null && worn == null) {
            plain = new Still(room, sharp, gleam); // it comes in the middle of a game: the room is there already
        }
    }

    void weatherWaitsFor(BooleanSupplier other) {
        weatherWaits = other;
    }

    /** The sounds of the weather die away while the board rests. */
    void quiet() {
        if (weather != null) {
            weather.fadeSounds();
        }
    }

    private void fadeIn(Graphics2D g, BufferedImage next) {
        if (next != null) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.SrcOver.derive((float) weather.there()));
            g.drawImage(next, 0, 0, null);
            g.setComposite(old);
        }
    }

    private void paintLight(Graphics2D g, int w, int h) {
        if (weather != null) {
            weather.paintLight(g, w, h, left, top, wide);
        }
    }

    private void wear(Still still) {
        room = still.room;
        sharp = still.sharp;
        gleam = still.gleam;
        if (!weather.isChanging()) {
            plain = null;
        }
    }

    /** The colors of this weather on the room. It takes a moment, so it is done beside the game. */
    private Still dress(Still from, Settings.Weather kind, double scale) {
        double finer = from.sharp == null ? 1 : scale * from.sharp.getWidth() / from.room.getWidth();
        BufferedImage dressed = new WeatherLook(from.room, kind, look, left * scale, top * scale, wide * scale).picture();
        return new Still(dressed,
                from.sharp == null ? null
                        : new WeatherLook(from.sharp, kind, look, left * finer, top * finer, wide * finer).picture(),
                brassOnly(dressed));
    }

    private void updateWeather(double dt) {
        if (weather == null || plain == null && worn == null
                || !weather.mayStart(dt, weatherWaits.getAsBoolean())) {
            return;
        }
        boolean next = weather.update(dt);
        if (coming != null && weather.there() >= 1) {
            wear(coming);
            coming = null;
            stage().repaint();
        }
        if (next || worn != weather.now()) {
            Settings.Weather kind = weather.now();
            worn = kind;
            int forRoom = made;
            Still from = plain;
            double scale = roomScale;
            Thread painter = new Thread(() -> {
                if (kind == Settings.Weather.THUNDER) {
                    weather.makeBolts(from.room, left * scale, top * scale, wide * scale);
                }
                Still dressed = kind == null ? from : dress(from, kind, scale);
                SwingUtilities.invokeLater(() -> {
                    if (forRoom == made && worn == kind) {
                        coming = dressed;
                        weather.begin();
                    }
                });
            }, "weather");
            painter.setDaemon(true);
            painter.start();
        }
        if (weather.isBusy()) {
            stage().repaint();
        }
    }

    /** With this camera the board can be seen from close; null for a board without it. */
    void setFilm(FilmCamera film) {
        this.film = film;
    }

    private void filmed(Graphics2D g, Point o) {
        if (film != null) {
            film.apply(g, o.x, o.y, view.getWidth(), stage().getWidth(), stage().getHeight());
        }
    }

    /** The film camera is so near that the pictures need more detail. */
    private boolean isNear() {
        return film != null && film.zoom() > 1.25;
    }

    /** Where this place on the board is in the window, as the board lies there without a camera. */
    Point2D.Double onStage(Point2D.Double at) {
        Point2D.Double p = projection.at(at.x, at.y);
        Point o = offset();
        return new Point2D.Double(p.x + o.x, p.y + o.y - projection.cell(at.x, at.y) * 0.5);
    }

    // ------------------------------------------------------------------ what lives

    /** Moves the camera and the dust on. The whole screen is painted again while the camera moves. */
    void update(double dt) {
        boolean moved = !camera.atRest() || film != null && !film.atRest();
        camera.update(dt);
        updateWeather(dt);
        if (film != null) {
            film.update(dt);
        }
        if (moved) {
            stage().repaint();
        }
        for (double[] d : dust) {
            d[1] -= dt * 0.012 * d[2];
            d[0] += dt * 0.006 * Math.sin(view.time() * 0.4 + d[3]);
            if (d[1] < -0.02) {
                d[0] = random.nextDouble();
                d[1] = 1.02;
            }
        }
    }

    boolean busy() {
        return !camera.atRest() || film != null && !film.atRest() || view.time() - hitTime < 0.7;
    }

    /** A hit at this place of the board: the camera moves in and lines shoot out from it. */
    void hit(Point2D.Double at, double zoom, double seconds) {
        if (!Quality.particles()) {
            return;
        }
        hitAt = at;
        hitTime = view.time();
        look(at, zoom, seconds);
    }

    /** The camera moves in on a place of the board. */
    void look(Point2D.Double at, double zoom, double seconds) {
        if (Quality.particles() && (film == null || !film.isClose())) {
            Point2D.Double p = projection.at(at.x, at.y);
            Point o = offset();
            camera.push(p.x + o.x, p.y + o.y, zoom, seconds);
            view.wake();
        }
    }

    /** The light on the board, under the pieces. */
    void paintUnder(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Point o = offset();
        filmed(g, o);
        camera.apply(g, o.x, o.y);
        double t = view.time();
        boolean live = view.lively();
        if (live && !isGlass()) {
            for (int i = 0; i < flames.length; i++) {
                if (i == 0 && look == Settings.Board.SUNSET && worn != null && worn != Settings.Weather.SAND) {
                    continue; // no sun behind these clouds
                }
                double[] f = flames[i];
                double beat = 0.55 + 0.2 * Math.sin(t * 2.1 + i * 2) + 0.15 * Math.sin(t * 7.3 + i * 5) + 0.1 * Math.sin(t * 13.7 + i);
                double r = f[2] * wide * (0.92 + 0.12 * beat);
                glow(g, FLAME, left + f[0] * wide - o.x, top + f[1] * wide / 1.6 - o.y, r, r, 0.42 * beat);
            }
            paintGleam(g, t, o);
            if (weather != null) {
                weather.paintUnder(g, left - o.x, top - o.y, wide);
            }
        }
        if (view.turn != null) {
            paintCastleLight(g, view.turn, live ? t : 0.65);
        }
    }

    /** A band of light that runs over the brass of the board every few seconds. */
    private void paintGleam(Graphics2D g, double t, Point o) {
        double u = (t % 5.5) / 2.2;
        if (u >= 1 || gleam == null) {
            return;
        }
        double x0 = (DamascusArt.CORNERS[6] - 0.10 + u * 0.95) * wide + left;
        double strip = wide * 0.022;
        double k = gleam.getWidth() / (double) roomW;
        Composite old = g.getComposite();
        for (int i = 0; i < GLEAMS; i++) {
            float a = (float) (0.85 * Math.pow(Math.sin((i + 0.5) / GLEAMS * Math.PI), 2));
            double x = x0 + (i - GLEAMS / 2.0) * strip;
            int sx = (int) (x * k);
            int sw = (int) Math.ceil(strip * k);
            if (sx < 0 || sx + sw > gleam.getWidth()) {
                continue;
            }
            g.setComposite(AlphaComposite.SrcOver.derive(a));
            double dx = sx / k - o.x;
            g.drawImage(gleam, (int) dx, -o.y, (int) (dx + sw / k), roomH - o.y, sx, 0, sx + sw, gleam.getHeight(), null);
        }
        g.setComposite(old);
    }

    /** The castle of the player whose turn it is burns at its edges. */
    private void paintCastleLight(Graphics2D g, PlayerColor color, double t) {
        int off = view.off;
        Point2D.Double a = view.rot(off, off, color.quadrant());
        Point2D.Double b = view.rot(off + 6, off + 6, color.quadrant());
        double x = Math.min(a.x, b.x);
        double y = Math.min(a.y, b.y);
        double beat = 0.5 + 0.5 * Math.sin(t * 2.6);
        Color c = Theme.mix(Theme.player(color), Color.WHITE, 0.25f);
        Point2D.Double mid = projection.at(x + 3, y + 3);
        double cell = projection.cell(x + 3, y + 3);
        glow(g, c, mid.x, mid.y, cell * 5.2, cell * 3.6, 0.20 + 0.16 * beat);
        for (int i = 0; i < 3; i++) {
            double grow = 0.02 + i * 0.09;
            double seen = (0.95 - i * 0.32) * (0.45 + 0.55 * beat);
            Shape line = projection.lay(new RoundRectangle2D.Double(x - grow, y - grow, 6 + grow * 2, 6 + grow * 2, 0.3, 0.3));
            BasicStroke wide = new BasicStroke((float) (cell * (0.05 + i * 0.05)));
            Rectangle2D area = line.getBounds2D();
            area.setRect(area.getX() - cell, area.getY() - cell, area.getWidth() + cell * 2, area.getHeight() + cell * 2);
            edges[i].paint(g, view.atRest(), List.of(area, c), area, seen, p -> {
                p.setColor(c);
                p.setStroke(wide);
                p.draw(line);
            });
        }
    }

    void paintPieces(Graphics2D g, PiecePainter pieces) {
        if (glass == null || xray == null || !xray.isSeen() || xray.isWhole()) {
            paintPieces(g, pieces, isGlass());
            return;
        }
        for (boolean asGlass : new boolean[]{false, true}) {
            Graphics2D side = (Graphics2D) g.create();
            side.clip(xray.half(view.getWidth(), view.getHeight(), asGlass));
            paintPieces(side, pieces, asGlass);
            side.dispose();
        }
    }

    private void paintPieces(Graphics2D g, PiecePainter pieces, boolean asGlass) {
        double scale = g.getTransform().getScaleX();
        pieces.paint(g, (gp, piece, x, y, d, alpha, lift) -> {
            if (alpha <= 0) {
                return;
            }
            double cell = d / PiecePainter.PIECE_SIZE;
            boolean thrown = piece == view.walking() && view.spin() != 0;
            BufferedImage picture = asGlass ? glassPieces.computeIfAbsent(piece.color(), c -> GlassLook.piece(sprite(c, scale)))
                    : isNear() ? DamascusArt.piece(piece.color()) : sprite(piece.color(), scale);
            if (thrown || alpha < 1 || lift != 0) {
                paintPiece(gp, picture, x, y, d, alpha, lift, thrown ? view.spin() : 0);
                return;
            }
            double w = cell * SPRITE;
            Rectangle2D area = new Rectangle2D.Double(x - w / 2, y - w * FOOT, w, w);
            area.add(shadowOf(x, y, cell, 1));
            standing.paint(gp, piece, List.of(picture, x, y, d), area, p -> paintPiece(p, picture, x, y, d, 1, 0, 0));
        });
    }

    /** One piece and its shadow; {@code spin} is not 0 while it is thrown. */
    private void paintPiece(Graphics2D g, BufferedImage picture, double x, double y, double d, float alpha, double lift,
                            double spin) {
        Composite old = g.getComposite();
        double cell = d / PiecePainter.PIECE_SIZE;
        double near = 1 / (1 + lift / d * 0.8);
        if (shadow == null) {
            shadow = glowPicture(new Color(3, 1, 2), 96);
        }
        Rectangle2D dark = shadowOf(x, y, cell, near);
        g.setComposite(AlphaComposite.SrcOver.derive((float) (Math.min(1, alpha) * (0.45 + 0.5 * near))));
        drawLight(g, shadow, dark.getCenterX(), dark.getCenterY(), dark.getWidth(), dark.getHeight());
        g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1, alpha)));
        // a thrown piece flies towards the camera
        double w = cell * SPRITE * (spin != 0 ? 1 + Math.min(1.1, lift / d * 0.28) : 1);
        AffineTransform at = new AffineTransform();
        if (spin != 0) {
            // a thrown piece turns round its own middle
            at.rotate(spin * Math.PI * 2, x, y - lift - w * 0.32);
        }
        at.concatenate(new AffineTransform(w / picture.getWidth(), 0, 0, w / picture.getWidth(),
                x - w / 2, y - lift - w * FOOT));
        g.drawImage(picture, at, null);
        g.setComposite(old);
    }

    /** The place of the shadow of a piece; it gets wider and weaker when the piece is high. */
    private static Rectangle2D shadowOf(double x, double y, double cell, double near) {
        double wide = cell * (0.62 + 0.25 * (1 - near)) * 2.1;
        return new Rectangle2D.Double(x + cell * 0.22 - wide / 2, y + cell * 0.02 - wide / 4, wide, wide / 2);
    }

    /** The picture of a piece, near the size it has in the middle of the board, so small pieces stay smooth. */
    private BufferedImage sprite(PlayerColor color, double scale) {
        int size = (int) Math.round(projection.cell(view.n / 2.0, view.n * 0.8) * SPRITE * view.getGraphicsConfiguration()
                .getDefaultTransform().getScaleX());
        if (size != scaledFor) {
            scaled.clear();
            glassPieces.clear();
            scaledFor = size;
        }
        return scaled.computeIfAbsent(color, c -> smaller(DamascusArt.piece(c), size));
    }

    /** Halves the picture until it is near the size, then scales the rest: smoother than one big step. */
    static BufferedImage smaller(BufferedImage from, int size) {
        BufferedImage now = from;
        while (now.getWidth() > size) {
            int next = Math.max(size, now.getWidth() / 2);
            BufferedImage out = new BufferedImage(next, Math.max(1, next * now.getHeight() / now.getWidth()),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(now, 0, 0, out.getWidth(), out.getHeight(), null);
            g.dispose();
            now = out;
        }
        return now;
    }

    /** The piece under the mouse. Pieces stand up, so their body counts and not only their foot. */
    Piece pieceAt(int x, int y, Collection<Piece> all) {
        Piece best = null;
        double nearest = Double.NEGATIVE_INFINITY;
        for (Piece piece : all) {
            Point2D.Double on = view.pointOf(piece);
            Point2D.Double p = projection.at(on.x, on.y);
            double cell = projection.cell(on.x, on.y) * view.scaleOf(piece);
            boolean body = Math.abs(x - p.x) < cell * 0.40 && y < p.y + cell * 0.28 && y > p.y - cell * 1.5;
            // of two pieces that overlap, the one in front
            if (body && on.y > nearest) {
                nearest = on.y;
                best = piece;
            }
        }
        return best;
    }

    /** Dust in the light, and the lines and the dark edges of a big moment. */
    void paintOver(Graphics2D g) {
        double t = view.time();
        Point o = offset();
        if (view.lively()) {
            double w = view.getWidth();
            double h = view.getHeight();
            for (double[] d : dust) {
                double twinkle = 0.5 + 0.5 * Math.sin(t * 1.6 * d[4] + d[3] * 3);
                double r = 2.2 + 4.2 * d[2] * d[2];
                GRAIN.drawExactly(g, d[0] * w - r, d[1] * h - r, r * 2, r * 2, 0.75 * twinkle * d[4]);
            }
        }
        if (weather != null && view.lively()) {
            boolean whole = film != null && film.wide() > 0;
            weather.paintOver(g, whole ? stage().getWidth() : view.getWidth(), view.getHeight(),
                    top - o.y + wide / 1.6 * WeatherLook.WALL, wide / 1328);
        }
        double k = (t - hitTime) / 0.55;
        if (hitAt != null && k < 1) {
            paintSpeedLines(g, k);
        }
        if (view.intro < 1) {
            // the scene comes out of the dark
            g.setColor(new Color(4, 2, 3, (int) (255 * (1 - view.intro))));
            g.fillRect(-o.x, -o.y, stage().getWidth() + o.x, stage().getHeight() + o.y);
        }
    }

    /** Sharp lines that shoot out from the hit, as in a fight scene. A picture that grows, so it costs next to nothing. */
    private void paintSpeedLines(Graphics2D g, double k) {
        Point2D.Double c = projection.at(hitAt.x, hitAt.y);
        BufferedImage lines = CaptureCutIn.rays();
        double s = Math.hypot(view.getWidth(), view.getHeight()) / lines.getWidth()
                * (0.75 + 1.1 * Anim.Ease.OUT_CUBIC.apply(k));
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) (0.9 * (1 - k * k))));
        g.drawImage(lines, new AffineTransform(s, 0, 0, s, c.x - lines.getWidth() * s / 2, c.y - lines.getHeight() * s / 2), null);
        g.setComposite(old);
    }

    // ------------------------------------------------------------------ soft light

    /** Soft light as a stretched picture: much cheaper than a gradient in every frame. */
    private void glow(Graphics2D g, Color color, double x, double y, double rx, double ry, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        BufferedImage picture = glows.computeIfAbsent(color, c -> glowPicture(c, 128));
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, alpha)));
        drawLight(g, picture, x, y, rx * 2, ry * 2);
        g.setComposite(old);
    }

    /** Makes the light of every castle, so the first turn does not wait for it. */
    void warm(Graphics2D g) {
        for (PlayerColor color : PlayerColor.values()) {
            glow(g, Theme.mix(Theme.player(color), Color.WHITE, 0.25f), 0, 0, 40, 30, 0.5);
        }
    }

    private static void drawAt(Graphics2D g, BufferedImage picture, double x, double y, double w, double h) {
        g.drawImage(picture, new AffineTransform(w / picture.getWidth(), 0, 0, h / picture.getHeight(), x - w / 2, y - h / 2), null);
    }

    /** The same for a soft light or shadow. */
    private static void drawLight(Graphics2D g, BufferedImage picture, double x, double y, double w, double h) {
        Object before = GlowAtlas.asItIs(g);
        drawAt(g, picture, x, y, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, before);
    }

    private static BufferedImage glowPicture(Color c, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = img.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(size / 2.0, size / 2.0), size / 2f, new float[]{0f, 0.35f, 1f},
                new Color[]{Theme.alpha(c, 1f), Theme.alpha(c, 0.42f), Theme.alpha(c, 0f)}));
        g.fillRect(0, 0, size, size);
        g.dispose();
        return img;
    }
}
