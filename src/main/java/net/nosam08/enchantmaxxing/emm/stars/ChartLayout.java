package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;

/**
 * Where everything on one page of the star chart goes, in GUI pixels. Each star has a ray running
 * out from the item; levels are evenly spaced along it, so a maxed star always sits on the rim.
 * Names stand around the rim, spread out so none overlap.
 */
public final class ChartLayout {

    /** Radius where rays begin, just clear of the item. */
    public static final int INNER = 25;
    private static final int MIN_RIM = 56;
    private static final int MAX_RIM = 130;
    /** Gap between the rim and the names. */
    private static final int LABEL_GAP = 13;
    public static final int LABEL_HEIGHT = 9;
    private static final int LABEL_STEP = 11;
    private static final int EDGE = 4;
    /** Space between two families, as a share of the space between two rays. */
    private static final double FAMILY_GAP = 0.6;
    /** How far to the side of a ray the mouse still counts as on it. */
    private static final double REACH = 7;

    /** A rectangle the names have to stay out of, such as a corner button bar. */
    public record Box(int x, int y, int width, int height) {
        boolean overlaps(Box other) {
            return this.x < other.x + other.width && other.x < this.x + this.width
                && this.y < other.y + other.height && other.y < this.y + this.height;
        }

        boolean contains(double px, double py) {
            return px >= this.x && px < this.x + this.width && py >= this.y && py < this.y + this.height;
        }
    }

    public static final class Ray {
        public final Star star;
        public final double angle, cos, sin;
        /** The name's place; its width may be cut short when the screen is small. */
        public Box label;

        Ray(Star star, double angle) {
            this.star = star;
            this.angle = angle;
            this.cos = Math.cos(angle);
            this.sin = Math.sin(angle);
        }

        public boolean rightSide() {
            return this.cos >= -1e-9;
        }
    }

    /** What the mouse is on: a ray and the level it points at, or a name (level -1). */
    public record Hit(Ray ray, int level) {
        public boolean onName() {
            return this.level < 0;
        }
    }

    public final int cx, cy, rim;
    public final List<Ray> rays;

    private ChartLayout(int cx, int cy, int rim, List<Ray> rays) {
        this.cx = cx;
        this.cy = cy;
        this.rim = rim;
        this.rays = rays;
    }

    public static ChartLayout of(StarChart.Page page, int width, int height, ToIntFunction<Star> nameWidth, List<Box> keepClear) {
        List<Ray> rays = rays(page);
        int cx = width / 2, cy = height / 2;
        int rim = Math.max(MIN_RIM, Math.min(MAX_RIM, height / 2 - LABEL_GAP - EDGE - LABEL_HEIGHT));
        // Names decide how big the circle can be: shrink it until they all fit beside it.
        while (!placeNames(rays, cx, cy, rim, width, height, nameWidth, keepClear) && rim > MIN_RIM) rim--;
        return new ChartLayout(cx, cy, rim, rays);
    }

    private static List<Ray> rays(StarChart.Page page) {
        List<Star> stars = page.stars();
        int n = stars.size();
        double[] at = new double[n];
        double cursor = 0;
        for (int i = 0; i < n; i++) {
            at[i] = cursor;
            boolean lastOfFamily = !StarChart.sameFamily(stars.get(i), stars.get((i + 1) % n));
            cursor += lastOfFamily ? 1 + FAMILY_GAP : 1;
        }
        double unit = cursor == 0 ? 0 : 2 * Math.PI / cursor;

        // The first star points up, unless there are curses to centre on the top or the bottom.
        double turn = -Math.PI / 2;
        if (page.curseCount() > 0) {
            double middle = (at[0] + at[page.curseCount() - 1]) / 2;
            turn = (page.curses() == StarChart.Curses.BOTTOM ? Math.PI / 2 : -Math.PI / 2) - middle * unit;
        }
        List<Ray> rays = new ArrayList<>(n);
        for (int i = 0; i < n; i++) rays.add(new Ray(stars.get(i), turn + at[i] * unit));
        return rays;
    }

    /** Places every name for this rim size. Returns whether they all fit without being cut or covering anything. */
    private static boolean placeNames(List<Ray> rays, int cx, int cy, int rim, int width, int height,
                                      ToIntFunction<Star> nameWidth, List<Box> keepClear) {
        boolean fits = true;
        int ring = rim + LABEL_GAP;
        for (boolean right : new boolean[] { true, false }) {
            List<Ray> side = new ArrayList<>();
            for (Ray ray : rays) if (ray.rightSide() == right) side.add(ray);
            side.sort(Comparator.comparingDouble(ray -> ray.sin));

            int[] y = new int[side.size()];
            int top = EDGE, bottom = height - EDGE - LABEL_HEIGHT;
            for (int i = 0; i < y.length; i++) {
                int wanted = (int) Math.round(cy + ring * side.get(i).sin - LABEL_HEIGHT / 2.0);
                y[i] = Math.max(wanted, i == 0 ? top : y[i - 1] + LABEL_STEP);
            }
            for (int i = y.length - 1; i >= 0; i--) {
                y[i] = Math.min(y[i], i == y.length - 1 ? bottom : y[i + 1] - LABEL_STEP);
            }

            for (int i = 0; i < y.length; i++) {
                Ray ray = side.get(i);
                double dy = y[i] + LABEL_HEIGHT / 2.0 - cy;
                // Follow the circle at the height the name ended up at.
                int dx = (int) Math.max(5, Math.sqrt(Math.max(0, (double) ring * ring - dy * dy)));
                int wanted = nameWidth.applyAsInt(ray.star);
                int room = Math.max(0, (right ? width - cx : cx) - dx - EDGE);
                int w = Math.min(wanted, room);
                ray.label = new Box(right ? cx + dx : cx - dx - w, y[i], w, LABEL_HEIGHT);
                fits &= w == wanted && y[i] >= top;
                for (Box box : keepClear) fits &= !box.overlaps(ray.label);
            }
        }
        return fits;
    }

    /** Whether a box would sit on top of any name. */
    public boolean coversName(Box box) {
        for (Ray ray : this.rays) if (box.overlaps(ray.label)) return true;
        return false;
    }

    /** How far from the centre a level sits on a star's ray. */
    public double radius(Star star, double level) {
        return INNER + (this.rim - INNER) * level / star.max;
    }

    public double x(Ray ray, double radius) {
        return this.cx + ray.cos * radius;
    }

    public double y(Ray ray, double radius) {
        return this.cy + ray.sin * radius;
    }

    /** The level nearest to the mouse along a ray, wherever the mouse is. */
    public int levelAt(Ray ray, double mouseX, double mouseY) {
        double along = (mouseX - this.cx) * ray.cos + (mouseY - this.cy) * ray.sin;
        long level = Math.round((along - INNER) / (this.rim - INNER) * ray.star.max);
        return (int) Math.max(0, Math.min(ray.star.max, level));
    }

    /** What the mouse is on, or null for empty sky. */
    public Hit hit(double mouseX, double mouseY) {
        for (Ray ray : this.rays) {
            Box l = ray.label;
            if (new Box(l.x() - 2, l.y() - 1, l.width() + 4, l.height() + 2).contains(mouseX, mouseY)) return new Hit(ray, -1);
        }
        Ray best = null;
        double nearest = REACH;
        double dx = mouseX - this.cx, dy = mouseY - this.cy;
        for (Ray ray : this.rays) {
            double along = dx * ray.cos + dy * ray.sin;
            if (along < INNER - 3 || along > this.rim + REACH) continue;
            double beside = Math.abs(dx * ray.sin - dy * ray.cos);
            if (beside < nearest) {
                nearest = beside;
                best = ray;
            }
        }
        return best == null ? null : new Hit(best, this.levelAt(best, mouseX, mouseY));
    }
}
