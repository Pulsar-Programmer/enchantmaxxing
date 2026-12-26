package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

import net.nosam08.enchantmaxxing.emm.slots.Slots;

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
        int family;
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

        /** True when choosing this one would put out a star from another family. A drag round the item leaves those alone. */
        boolean reachesOut() {
            for (Star rival : this.rivals) if (rival.chosen() && !sameFamily(this, rival)) return true;
            return false;
        }
    }

    /** One turn of the sky: its stars clockwise, and how far the ring is turned from the top. */
    public record Page(List<Star> stars, int curseCount, Curses curses) {}

    private final List<Star> stars = new ArrayList<>();
    private final Map<String, Star> byId = new HashMap<>();
    private final List<Page> pages = new ArrayList<>();
    private final boolean afterfuse;

    /**
     * @param seeds in the order they should appear
     * @param rivals whether two enchantment ids refuse to be on the same item
     * @param maxOnly whether rays have one point, the highest level (Toggle Max Level)
     * @param afterfuse whether a tangle of rivals is split into families that each are one choice, see {@link Slots}
     */
    public StarChart(List<Seed> seeds, BiPredicate<String, String> rivals, Curses curses, boolean maxOnly, boolean afterfuse) {
        this.afterfuse = afterfuse;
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
        List<List<List<Star>>> groups = Slots.of(this.stars, (a, b) -> a.rivals.contains(b), afterfuse);
        int family = 0;
        for (List<List<Star>> group : groups) {
            for (List<Star> members : group) {
                for (Star star : members) star.family = family;
                family++;
            }
        }
        this.fillPages(groups, curses);
    }

    /** Only a family of nothing but curses moves; a modded one doesn't take its rivals along. */
    private static boolean cursed(List<Star> family) {
        for (Star star : family) if (!star.curse) return false;
        return true;
    }

    /**
     * Families fill the pages in order. A group of several families that is too big for a page gets
     * pages of its own, ahead of the rest; only what is left over at the end shares one.
     */
    private void fillPages(List<List<List<Star>>> groups, Curses curses) {
        List<List<List<Star>>> ordered = new ArrayList<>();
        for (List<List<Star>> group : groups) {
            if (this.afterfuse && group.stream().mapToInt(List::size).sum() > PAGE_SIZE) {
                List<List<List<Star>>> own = PagePacker.pack(group, PAGE_SIZE);
                ordered.add(own.removeLast());
                for (List<List<Star>> families : own) this.pages.add(page(families, curses));
            } else ordered.add(group);
        }
        if (curses != Curses.MIXED) {
            // Stable, so everything else keeps the order it came in.
            Comparator<List<List<Star>>> cursesFirst = Comparator.comparing(group -> !group.stream().allMatch(StarChart::cursed));
            ordered.sort(curses == Curses.TOP ? cursesFirst : cursesFirst.reversed());
        }

        List<List<Star>> open = new ArrayList<>();
        int size = 0;
        for (List<List<Star>> group : ordered) {
            int more = group.stream().mapToInt(List::size).sum();
            if (size > 0 && size + more > PAGE_SIZE) {
                this.pages.add(page(open, curses));
                open = new ArrayList<>();
                size = 0;
            }
            open.addAll(group);
            size += more;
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

    /** Whether two stars sit side by side as rivals. With Afterfuse on, some rivals are in other families. */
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
