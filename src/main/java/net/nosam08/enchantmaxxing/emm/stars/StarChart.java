package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * What the star chart menu knows, with no drawing and no Minecraft types: every enchantment is a
 * star with a level already on the item, a highest level and a chosen goal. Stars that can't be
 * combined are rivals, and lighting one puts its rivals out.
 */
public final class StarChart {

    /** The most stars shown around the item at once. A book's worth spreads over several pages. */
    public static final int PAGE_SIZE = 22;

    /** Where curses sit on the ring. */
    public enum Curses { TOP, BOTTOM, MIXED }

    /** One enchantment, before the chart works out who its rivals are. */
    public record Seed(String id, int base, int max, boolean curse) {}

    public static final class Star {
        public final String id;
        /** The level already on the item, 0 if it isn't there. */
        public final int base;
        public final int max;
        public final boolean curse;
        /** Only its highest level can be picked by hand, so its ray has one point. */
        public final boolean maxOnly;
        final List<Star> rivals = new ArrayList<>();
        int family = -1;
        int goal = 0;

        Star(Seed seed, boolean maxOnly) {
            this.id = seed.id();
            this.base = seed.base();
            this.max = Math.max(seed.base(), seed.max()); // A command can go past the usual highest level.
            this.curse = seed.curse();
            this.maxOnly = maxOnly;
        }

        /** The chosen level, or 0 when nothing beyond the item's own level is chosen. */
        public int goal() {
            return this.goal;
        }

        /** The level the finished item would have. */
        public int level() {
            return Math.max(this.goal, this.base);
        }

        public boolean chosen() {
            return this.goal > 0;
        }

        public List<Star> rivals() {
            return this.rivals;
        }

        /** True while a rival is part of the build, so choosing this one would push it out. */
        public boolean eclipsed() {
            if (this.chosen()) return false;
            for (Star rival : this.rivals) if (rival.level() > 0) return true;
            return false;
        }
    }

    /** One turn of the sky: its stars clockwise, and how far the ring is turned from the top. */
    public record Page(List<Star> stars, int curseCount, Curses curses) {}

    private final List<Star> stars = new ArrayList<>();
    private final Map<String, Star> byId = new HashMap<>();
    private final List<Page> pages = new ArrayList<>();

    /**
     * @param seeds in the order they should appear
     * @param rivals whether two enchantment ids refuse to be on the same item
     * @param maxOnly whether rays have one point, the highest level (Toggle Max Level)
     */
    public StarChart(List<Seed> seeds, BiPredicate<String, String> rivals, Curses curses, boolean maxOnly) {
        for (Seed seed : seeds) {
            if (this.byId.containsKey(seed.id())) continue;
            Star star = new Star(seed, maxOnly);
            this.stars.add(star);
            this.byId.put(star.id, star);
        }
        for (int i = 0; i < this.stars.size(); i++) {
            for (int j = i + 1; j < this.stars.size(); j++) {
                Star a = this.stars.get(i), b = this.stars.get(j);
                if (rivals.test(a.id, b.id)) {
                    a.rivals.add(b);
                    b.rivals.add(a);
                }
            }
        }
        this.fillPages(this.families(), curses);
    }

    /** Groups stars that are rivals, directly or through one another, so they sit side by side. */
    private List<List<Star>> families() {
        List<List<Star>> families = new ArrayList<>();
        for (Star start : this.stars) {
            if (start.family >= 0) continue;
            List<Star> family = new ArrayList<>();
            start.family = families.size();
            family.add(start);
            for (int i = 0; i < family.size(); i++) {
                for (Star rival : family.get(i).rivals) {
                    if (rival.family >= 0) continue;
                    rival.family = start.family;
                    family.add(rival);
                }
            }
            families.add(family);
        }
        return families;
    }

    private static boolean cursed(List<Star> family) {
        for (Star star : family) if (star.curse) return true;
        return false;
    }

    private void fillPages(List<List<Star>> families, Curses curses) {
        List<List<Star>> ordered = new ArrayList<>(families);
        if (curses != Curses.MIXED) {
            // Stable, so everything else keeps the order it came in.
            Comparator<List<Star>> cursesFirst = Comparator.comparing(family -> !cursed(family));
            ordered.sort(curses == Curses.TOP ? cursesFirst : cursesFirst.reversed());
        }

        List<List<Star>> open = new ArrayList<>();
        int size = 0;
        for (List<Star> family : ordered) {
            if (size > 0 && size + family.size() > PAGE_SIZE) {
                this.pages.add(page(open, curses));
                open = new ArrayList<>();
                size = 0;
            }
            open.add(family);
            size += family.size();
        }
        if (size > 0) this.pages.add(page(open, curses));
    }

    /** Puts a page's curses first in the ring; the layout then turns them to the top or bottom. */
    private static Page page(List<List<Star>> families, Curses curses) {
        List<Star> cursed = new ArrayList<>(), rest = new ArrayList<>();
        for (List<Star> family : families) {
            (curses != Curses.MIXED && cursed(family) ? cursed : rest).addAll(family);
        }
        int count = cursed.size();
        cursed.addAll(rest);
        return new Page(List.copyOf(cursed), count, curses);
    }

    // ---------------------------------------------------------------- reading

    public List<Star> stars() {
        return this.stars;
    }

    public List<Page> pages() {
        return this.pages;
    }

    public Star star(String id) {
        return this.byId.get(id);
    }

    /** Whether two stars belong to the same family of rivals. */
    public static boolean sameFamily(Star a, Star b) {
        return a.family == b.family;
    }

    public int chosenCount() {
        int count = 0;
        for (Star star : this.stars) if (star.chosen()) count++;
        return count;
    }

    /** True once nothing is left to gain: every star is at its highest level or ruled out by a rival. Curses don't count. */
    public boolean complete() {
        if (this.chosenCount() == 0) return false;
        for (Star star : this.stars) {
            if (star.eclipsed() || (star.curse && star.level() == 0)) continue;
            if (star.level() < star.max) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- choosing

    /**
     * Sets a goal. A level the item already has clears it, and a real goal clears every rival's.
     * Returns whether anything changed.
     */
    public boolean choose(Star star, int level) {
        int goal = Math.min(level, star.max);
        if (goal <= star.base) goal = 0;
        if (goal == star.goal) return false;
        star.goal = goal;
        if (goal > 0) for (Star rival : star.rivals) rival.goal = 0;
        return true;
    }

    public void clear() {
        for (Star star : this.stars) star.goal = 0;
    }
}
