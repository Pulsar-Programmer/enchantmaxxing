package net.nosam08.enchantmaxxing.emm.afterfuse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * The Afterfuse menu's picks, kept per enchantment instead of per bucket.
 *
 * <p>The old menu remembered which bucket you were picking in, and picking in another bucket cleared
 * everything, including enchantments both buckets share. Here a pick only ever drops the picks that really
 * conflict with it, so a shared enchantment stays picked whichever bucket you move to. The picks are
 * always mutually compatible, so they always fit in at least one bucket.
 */
public final class AfterfuseSelection<T> {

    private final BiPredicate<? super T, ? super T> incompatible;
    private final Map<T, Integer> picks = new LinkedHashMap<>();

    /** {@code incompatible} is read in both directions. */
    public AfterfuseSelection(BiPredicate<? super T, ? super T> incompatible) {
        this.incompatible = incompatible;
    }

    private boolean clash(T a, T b) {
        return !a.equals(b) && (incompatible.test(a, b) || incompatible.test(b, a));
    }

    /** Current picks and their levels, in the order they were made. */
    public Map<T, Integer> picks() {
        return Collections.unmodifiableMap(picks);
    }

    public boolean isPicked(T item) {
        return picks.containsKey(item);
    }

    /** The picks that would have to go if {@code item} were picked. */
    public List<T> conflictsWith(T item) {
        List<T> out = new ArrayList<>();
        for (T picked : picks.keySet()) {
            if (clash(item, picked)) out.add(picked);
        }
        return out;
    }

    /** Whether picking {@code item} would replace something already picked. */
    public boolean blocked(T item) {
        return !picks.containsKey(item) && !conflictsWith(item).isEmpty();
    }

    /**
     * Picks {@code item} at {@code level} (or changes its level) and drops whatever conflicts with it.
     *
     * @return the picks that were dropped
     */
    public List<T> pick(T item, int level) {
        List<T> dropped = conflictsWith(item);
        for (T d : dropped) picks.remove(d);
        picks.put(item, level);
        return dropped;
    }

    /** Removes a pick. Returns whether it was picked. */
    public boolean unpick(T item) {
        return picks.remove(item) != null;
    }

    public void clear() {
        picks.clear();
    }
}
