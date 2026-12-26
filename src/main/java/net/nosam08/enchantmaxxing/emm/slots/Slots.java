package net.nosam08.enchantmaxxing.emm.slots;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Afterfuse for the DRG and Star Chart menus. It splits a tangle of conflicting enchantments into
 * <em>slots</em>: sets where everything excludes everything else, so each slot is one choice.
 *
 * <p>The classic Afterfuse grid has a column for every combination that works. A few enchantment mods
 * together make one group of 67 for a sword, with over 100,000 such combinations, but the same group is
 * only a couple of dozen slots with few conflicts between them. Those that are left are not laid out at
 * all: picking an enchantment drops whatever it clashes with, wherever that is.
 *
 * <p>The split is greedy, largest slot first. Finding the fewest slots possible is NP-hard, and the
 * result only decides what is shown together, never what can be picked.
 */
public final class Slots {

    /** Below this, one row can show who goes with whom by itself, like Riptide, Loyalty and Channeling. */
    static final int SPLIT_FROM = 4;

    private Slots() {}

    /**
     * Groups items that conflict, directly or through one another, and splits each group into slots.
     *
     * @param items in display order, which also settles ties
     * @param conflict whether two items exclude each other; asked in both directions
     * @param split whether to split at all; if not, every group is a single slot
     * @return the groups, each a list of slots. In a split group the slots with a choice come first,
     *         and the slots of one that follow all go together.
     */
    public static <T> List<List<List<T>>> of(List<T> items, BiPredicate<? super T, ? super T> conflict, boolean split) {
        int n = items.size();
        BitSet[] rivals = new BitSet[n];
        for (int i = 0; i < n; i++) rivals[i] = new BitSet(n);
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (!conflict.test(items.get(i), items.get(j)) && !conflict.test(items.get(j), items.get(i))) continue;
                rivals[i].set(j);
                rivals[j].set(i);
            }
        }

        List<List<List<T>>> groups = new ArrayList<>();
        BitSet seen = new BitSet(n);
        for (int start = 0; start < n; start++) {
            if (seen.get(start)) continue;
            List<Integer> group = new ArrayList<>(List.of(start));
            seen.set(start);
            for (int i = 0; i < group.size(); i++) {
                BitSet next = rivals[group.get(i)];
                for (int j = next.nextSetBit(0); j >= 0; j = next.nextSetBit(j + 1)) {
                    if (seen.get(j)) continue;
                    seen.set(j);
                    group.add(j);
                }
            }
            boolean mixed = group.stream().anyMatch(i -> rivals[i].cardinality() < group.size() - 1);
            List<List<Integer>> slots = split && mixed && group.size() >= SPLIT_FROM ? split(group, rivals) : List.of(group);
            groups.add(slots.stream().map(slot -> slot.stream().<T>map(items::get).toList()).toList());
        }
        return groups;
    }

    private static List<List<Integer>> split(List<Integer> group, BitSet[] rivals) {
        BitSet left = new BitSet(rivals.length);
        group.forEach(left::set);
        List<List<Integer>> slots = new ArrayList<>();
        while (!left.isEmpty()) {
            BitSet best = null;
            int fewest = 0;
            for (int i = left.nextSetBit(0); i >= 0; i = left.nextSetBit(i + 1)) {
                BitSet slot = slotAround(i, left, rivals);
                // Of equal ones, take the one that leaves the fewest conflicts with the rest.
                int outside = -slot.cardinality() * (slot.cardinality() - 1);
                for (int m = slot.nextSetBit(0); m >= 0; m = slot.nextSetBit(m + 1)) outside += shared(rivals[m], left);
                int bigger = best == null ? 1 : slot.cardinality() - best.cardinality();
                if (bigger > 0 || bigger == 0 && outside < fewest) {
                    best = slot;
                    fewest = outside;
                }
            }
            slots.add(best.stream().boxed().toList());
            left.andNot(best);
        }
        return slots;
    }

    /** Grows a slot from one item, always adding the rival that keeps the most others possible. */
    private static BitSet slotAround(int start, BitSet left, BitSet[] rivals) {
        BitSet slot = new BitSet(rivals.length);
        slot.set(start);
        BitSet open = (BitSet) rivals[start].clone();
        open.and(left);
        while (!open.isEmpty()) {
            int next = -1, most = -1;
            for (int i = open.nextSetBit(0); i >= 0; i = open.nextSetBit(i + 1)) {
                int keeps = shared(rivals[i], open);
                if (keeps > most) {
                    most = keeps;
                    next = i;
                }
            }
            slot.set(next);
            open.and(rivals[next]);
        }
        return slot;
    }

    private static int shared(BitSet a, BitSet b) {
        BitSet both = (BitSet) a.clone();
        both.and(b);
        return both.cardinality();
    }
}
