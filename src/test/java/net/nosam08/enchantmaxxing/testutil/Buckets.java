package net.nosam08.enchantmaxxing.testutil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.ds.Bucket;
import net.nosam08.enchantmaxxing.emm.ds.BucketGroup;

/**
 * Letter shorthand for the menu-building tests: "A" is an enchantment named A, "ABC" a bucket of
 * A, B and C, and "A|BC" a group of two buckets. Mirrors the helpers in the mod's own Tests class.
 */
public final class Buckets {
    private static final Map<String, Enchantment> CACHE = new HashMap<>();

    private Buckets() {}

    public static synchronized Enchantment e(String name) {
        return CACHE.computeIfAbsent(name, Mc::bare);
    }

    /** Recovers the letter from an enchantment made by {@link #e}. */
    public static String name(Enchantment enchantment) {
        return enchantment.description().getString();
    }

    public static ArrayList<Enchantment> list(String letters) {
        var out = new ArrayList<Enchantment>();
        letters.chars().forEach(c -> out.add(e(Character.toString(c))));
        return out;
    }

    public static Bucket bucket(String letters) {
        return new Bucket(list(letters));
    }

    public static BucketGroup group(String spec) {
        var g = new BucketGroup();
        for (var part : spec.split("\\|", -1)) g.inner.add(bucket(part));
        return g;
    }

    /** A bucket as a sorted letter string, e.g. {C,A} -> "AC". */
    public static String letters(Iterable<Enchantment> bucket) {
        var names = new ArrayList<String>();
        for (var x : bucket) names.add(name(x));
        names.sort(null);
        return String.join("", names);
    }

    /** A group as a set of sorted letter strings, ignoring bucket order. */
    public static Set<String> shape(BucketGroup g) {
        return g.inner.stream().map(b -> letters(b.inner)).collect(Collectors.toSet());
    }

    public static Set<String> set(String... buckets) {
        return new HashSet<>(List.of(buckets));
    }
}
