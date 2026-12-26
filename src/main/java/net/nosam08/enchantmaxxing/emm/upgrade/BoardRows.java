package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

import net.nosam08.enchantmaxxing.emm.slots.Slots;

/** Turns a group from {@link Slots} into rows of the board. */
final class BoardRows {
    private BoardRows() {}

    /**
     * One row per slot. The slots of one share the last row: they all go together, which is just what
     * the lines between them say.
     */
    static <K> List<List<K>> of(List<List<K>> slots, BiPredicate<K, K> conflicts) {
        if (slots.size() == 1) return List.of(UpgradeBoard.chain(slots.getFirst(), conflicts));
        var rows = new ArrayList<List<K>>();
        var together = new ArrayList<K>();
        for (var slot : slots) {
            if (slot.size() > 1) rows.add(slot);
            else together.addAll(slot);
        }
        if (!together.isEmpty()) rows.add(List.copyOf(together));
        return rows;
    }
}
