package net.nosam08.enchantmaxxing.checklist;

import java.util.Collection;

/**
 * The pure decision logic behind the item checklists (issue #106), kept free of Minecraft classes
 * so it can be reasoned about and tested on its own.
 *
 * Given an enchantment an item still needs ({@link Need}), where matching books have been seen
 * ({@link Sighting}) and what the player ticked by hand ({@link Mark}), it decides whether that
 * enchantment is covered.
 */
public final class ChecklistPlan {

    private ChecklistPlan() {}

    /** Where a book for a needed enchantment was found. Earlier constants are preferred on a tie. */
    public enum Source {
        /** In the player's own inventory right now. */
        INVENTORY,
        /** Seen in a chest, barrel, shulker box, anvil or other container. */
        STORAGE,
        /** Sold by a villager the player traded with. */
        VILLAGER,
        /** The enchanting table: never seen there, only where to get one. */
        TABLE
    }

    /** What the player set by hand for one enchantment. Absent means "work it out automatically". */
    public enum Mark {
        /** "I have it", whatever the scans say. */
        HAVE,
        /** "I have part of it", whatever the scans say. */
        PARTIAL,
        /** "I still need it", ignoring any book the scans found. */
        NEED
    }

    /** Whether a needed enchantment is covered. */
    public enum Status {
        /** Nothing found at the level the item needs. */
        NEEDED,
        /** A book was found at a lower level than the item needs, or the player marked it partial. */
        PARTIAL,
        /** Covered: a book at the needed level (or better) was found, or the player ticked it. */
        READY
    }

    /**
     * One enchantment an item still needs.
     *
     * @param id    the enchantment's registry id, e.g. {@code minecraft:sharpness}
     * @param level the level the item needs
     * @param table whether the enchanting table can roll it (not a treasure enchantment)
     * @param weight how common the game makes it: 10 is common, 1 is very rare
     */
    public record Need(String id, int level, boolean table, int weight) {}

    /** A book for {@code id} at {@code level}, found at {@code source}. */
    public record Sighting(String id, Source source, int level) {}

    /**
     * The checklist's verdict for one need.
     *
     * @param source where the best book was seen; null when none was, or for hand marks
     */
    public record Row(Need need, Status status, Source source) {
        public boolean done() {
            return status == Status.READY;
        }
    }

    /** Decides one need's row from its hand mark, or failing that, from the best sighting. */
    public static Row resolve(Need need, Collection<Sighting> sightings, Mark mark) {
        if (mark == Mark.NEED) {
            return new Row(need, Status.NEEDED, null);
        }
        if (mark == Mark.HAVE) {
            return new Row(need, Status.READY, null);
        }
        if (mark == Mark.PARTIAL) {
            return new Row(need, Status.PARTIAL, null);
        }

        Sighting best = null;
        for (Sighting s : sightings) {
            if (!s.id().equals(need.id())) continue;
            if (best == null || better(s, best)) best = s;
        }

        if (best == null) {
            return new Row(need, Status.NEEDED, null);
        }
        Status status = best.level() >= need.level() ? Status.READY : Status.PARTIAL;
        return new Row(need, status, best.source());
    }

    /**
     * The constraint: the weight of the rarest enchantments still open, which hold the build up and
     * so should be targeted first. 0 when every row is done.
     */
    public static int constraint(Collection<Row> rows) {
        return rows.stream().filter(row -> !row.done()).mapToInt(row -> row.need().weight()).min().orElse(0);
    }

    /** A higher level wins; on equal levels the closer source (inventory, then storage, then villager) wins. */
    private static boolean better(Sighting a, Sighting b) {
        if (a.level() != b.level()) return a.level() > b.level();
        return a.source().ordinal() < b.source().ordinal();
    }

    /**
     * The next hand mark when the player toggles a row to {@code target} (READY or PARTIAL), or back
     * off it when it is already there. Returns null to clear the mark when the scans alone will do.
     */
    public static Mark toggle(Row row, Row automatic, Status target) {
        boolean scanned = automatic.status() == target;
        if (row.status() == target) return scanned ? Mark.NEED : null;
        if (scanned) return null;
        return target == Status.READY ? Mark.HAVE : Mark.PARTIAL;
    }
}
