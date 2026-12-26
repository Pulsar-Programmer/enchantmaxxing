package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;

/**
 * Where everything on one page of the star chart goes, in GUI pixels. Each star has a ray running
 * out from the item; levels are evenly spaced along it, so a maxed star always sits on the rim.
 * Names stand around the rim, spread out so none overlap; icons sit at the ends of their rays.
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
    private static final int ICON = 16;
    /** From the rim to the middle of the icons, clear of the brackets around rivals. */
    private static final int ICON_GAP = 20;
    /** Space between two families, as a share of the space between two rays. */
    private static final double FAMILY_GAP = 0.6;
    /** How far to the side of a ray the mouse still counts as on it. */
    private static final double REACH = 7;
    /** How far inside its beginning a ray still counts. */
    private static final double SLACK = 3;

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
        /** The name's or icon's place; a name may be cut short and an icon shrunk when the screen is small. */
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

    /** What the mouse is on: a ray and the level it points at, or a name or icon (level -1). */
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

    /** The same chart with a square icon at the end of each ray in place of its name. */
    public static ChartLayout ofIcons(StarChart.Page page, int width, int height, List<Box> keepClear) {
        List<Ray> rays = rays(page);
        int cx = width / 2, cy = height / 2;
        int rim = Math.max(MIN_RIM, Math.min(MAX_RIM, Math.min(width, height) / 2 - ICON_GAP - ICON / 2 - EDGE));
        while (!placeIcons(rays, cx, cy, rim, keepClear) && rim > MIN_RIM) rim--;
        return new ChartLayout(cx, cy, rim, rays);
    }

    /** Places every icon for this rim size. Returns whether they are all clear of the corner controls. */
    private static boolean placeIcons(List<Ray> rays, int cx, int cy, int rim, List<Box> keepClear) {
        int ring = rim + ICON_GAP;
        int size = ICON;
        for (int i = 1; i < rays.size(); i++) {
            // Two squares this far apart can't touch, whichever way they lie. One pixel is for rounding.
            double apart = 2 * ring * Math.sin(Math.min(Math.PI, rays.get(i).angle - rays.get(i - 1).angle) / 2);
            size = Math.min(size, (int) (apart / Math.sqrt(2)) - 1);
        }
        boolean clear = true;
        for (Ray ray : rays) {
            ray.label = new Box((int) Math.round(cx + ray.cos * ring - size / 2.0), (int) Math.round(cy + ray.sin * ring - size / 2.0), size, size);
            for (Box box : keepClear) clear &= !box.overlaps(ray.label);
        }
        return clear;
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
        return this.level(ray.star, along);
    }

    /** The level at the mouse's distance from the item, whichever way round it is. */
    public int levelOut(Star star, double mouseX, double mouseY) {
        double out = Math.hypot(mouseX - this.cx, mouseY - this.cy);
        return this.level(star, out);
    }

    private int level(Star star, double radius) {
        if (star.maxOnly) return radius >= INNER - SLACK ? star.max : 0;
        long level = Math.round((radius - INNER) / (this.rim - INNER) * star.max);
        return (int) Math.max(0, Math.min(star.max, level));
    }

    /** The ray pointing closest to the mouse's direction. */
    public Ray nearest(double mouseX, double mouseY) {
        Ray best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (Ray ray : this.rays) {
            double along = (mouseX - this.cx) * ray.cos + (mouseY - this.cy) * ray.sin;
            if (along > most) {
                most = along;
                best = ray;
            }
        }
        return best;
    }

    /** The rays a mouse movement crossed, in order, each with the level where it was crossed. */
    public List<Hit> crossed(double fromX, double fromY, double toX, double toY) {
        record Crossing(double when, Hit hit) {}
        List<Crossing> crossings = new ArrayList<>();
        for (Ray ray : this.rays) {
            double before = (fromX - this.cx) * ray.sin - (fromY - this.cy) * ray.cos;
            double after = (toX - this.cx) * ray.sin - (toY - this.cy) * ray.cos;
            // A movement that starts on a ray has already dealt with it.
            if (before == 0 || before * after > 0) continue;
            double when = before / (before - after);
            double x = fromX + (toX - fromX) * when, y = fromY + (toY - fromY) * when;
            if ((x - this.cx) * ray.cos + (y - this.cy) * ray.sin <= 0) continue; // The far side of the item.
            crossings.add(new Crossing(when, new Hit(ray, this.levelOut(ray.star, x, y))));
        }
        crossings.sort(Comparator.comparingDouble(Crossing::when));
        return crossings.stream().map(Crossing::hit).toList();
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
            if (along < INNER - SLACK || along > this.rim + REACH) continue;
            double beside = Math.abs(dx * ray.sin - dy * ray.cos);
            if (beside < nearest) {
                nearest = beside;
                best = ray;
            }
        }
        return best == null ? null : new Hit(best, this.levelAt(best, mouseX, mouseY));
    }
}
