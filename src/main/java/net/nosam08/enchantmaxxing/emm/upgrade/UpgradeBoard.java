package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * What is picked on the diamond upgrade screen, kept apart from how it is drawn. The board is a list
 * of {@link Tier}s (one per row), and each tier holds the {@link Option}s that compete for it. Picking
 * an option drops every picked option it can't be combined with.
 *
 * @param <K> what an option stands for (an enchantment holder in the game, a plain string in tests)
 */
public final class UpgradeBoard<K> {

    /** One enchantment. {@code base} is the level already on the item, 0 when it isn't there. */
    public static final class Option<K> {
        public final K key;
        public final int base;
        public final int max;
        private int level;

        public Option(K key, int base, int max) {
            this.key = key;
            this.base = Math.max(0, base);
            this.max = Math.max(this.base, max);
            this.level = this.base;
        }

        /** The picked level, or {@link #base} when nothing is picked. */
        public int level() {
            return this.level;
        }

        public boolean picked() {
            return this.level > this.base;
        }

        /** Already at its highest level on the item, so there is nothing to pick. */
        public boolean finished() {
            return this.base >= this.max;
        }
    }

    /** One row of the screen. */
    public static final class Tier<K> {
        public final List<Option<K>> options;

        public Tier(List<Option<K>> options) {
            this.options = List.copyOf(options);
        }

        /** A lone enchantment with several levels shows one diamond per level instead of one in all. */
        public boolean is_track() {
            return this.options.size() == 1 && this.options.get(0).max > 1;
        }

        public List<Option<K>> picked() {
            return this.options.stream().filter(Option::picked).toList();
        }
    }

    private final List<Tier<K>> tiers;
    private final BiPredicate<K, K> conflicts;

    /** @param conflicts whether two enchantments refuse to share an item; asked in both directions */
    public UpgradeBoard(List<Tier<K>> tiers, BiPredicate<K, K> conflicts) {
        this.tiers = List.copyOf(tiers);
        this.conflicts = conflicts;
    }

    public List<Tier<K>> tiers() {
        return this.tiers;
    }

    public boolean conflict(Option<K> a, Option<K> b) {
        return a != b && (this.conflicts.test(a.key, b.key) || this.conflicts.test(b.key, a.key));
    }

    /**
     * Picks an option at a level (held between one above its base and its max) and unpicks whatever
     * it can't be combined with. Does nothing to an option that is already finished on the item.
     */
    public boolean pick(Option<K> option, int level) {
        if (option.finished()) return false;
        for (Option<K> other : this.all()) {
            if (other.picked() && this.conflict(option, other)) this.clear(other);
        }
        option.level = Math.max(option.base + 1, Math.min(option.max, level));
        return true;
    }

    public void clear(Option<K> option) {
        option.level = option.base;
    }

    public void clear_all() {
        this.all().forEach(this::clear);
    }

    /** One level down; the lowest pick steps down to nothing. */
    public void lower(Option<K> option) {
        if (option.picked()) option.level--;
    }

    /** Picked at the given level: unpick it. Anything else: pick it there. Returns true if it ends up picked. */
    public boolean toggle(Option<K> option, int level) {
        if (option.picked() && option.level == level) {
            this.clear(option);
            return false;
        }
        return this.pick(option, level);
    }

    /** True while a picked option elsewhere rules this one out. Picking it anyway swaps them. */
    public boolean blocked(Option<K> option) {
        return !option.picked() && this.all().stream().anyMatch(o -> o.picked() && this.conflict(option, o));
    }

    /** Everything on the board this option can't be combined with. */
    public List<Option<K>> rivals(Option<K> option) {
        return this.all().stream().filter(o -> this.conflict(option, o)).toList();
    }

    /** Every option, in board order. */
    public List<Option<K>> all() {
        var out = new ArrayList<Option<K>>();
        for (Tier<K> tier : this.tiers) out.addAll(tier.options);
        return out;
    }

    /** Every picked option, in board order. */
    public List<Option<K>> picked() {
        return this.all().stream().filter(Option::picked).toList();
    }

    /**
     * Orders a tier so that enchantments which go together sit next to each other: Loyalty and
     * Channeling side by side, then Riptide, which excludes both. Keeps the given order otherwise.
     */
    public static <K> List<K> chain(List<K> keys, BiPredicate<K, K> conflicts) {
        if (keys.size() < 3) return List.copyOf(keys);
        BiPredicate<K, K> clash = (a, b) -> conflicts.test(a, b) || conflicts.test(b, a);
        var left = new ArrayList<>(keys);
        var out = new ArrayList<K>();
        while (!left.isEmpty()) {
            K next = left.get(0);
            if (out.isEmpty()) {
                // Start with whichever has the most partners, so a pair isn't split by a loner.
                long best = -1;
                for (K key : left) {
                    long partners = left.stream().filter(o -> o != key && !clash.test(key, o)).count();
                    if (partners > best) {
                        best = partners;
                        next = key;
                    }
                }
            } else {
                K last = out.get(out.size() - 1);
                next = left.stream().filter(o -> !clash.test(last, o)).findFirst().orElse(next);
            }
            left.remove(next);
            out.add(next);
        }
        return List.copyOf(out);
    }

    /**
     * The levels a track shows as diamonds: every level up to {@code limit} of them. Modded
     * enchantments can go to 100 and beyond; those get evenly spaced stops that always end on the max.
     */
    public static List<Integer> track_levels(int max, int limit) {
        var out = new ArrayList<Integer>();
        int stops = Math.min(max, Math.max(1, limit));
        for (int i = 1; i <= stops; i++) out.add((int) Math.ceil(i * (double) max / stops));
        return out;
    }
}
