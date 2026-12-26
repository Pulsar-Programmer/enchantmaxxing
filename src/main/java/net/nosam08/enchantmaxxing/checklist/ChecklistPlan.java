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
        /** Ticked by hand; no book was seen. */
        MANUAL
    }

    /** What the player set by hand for one enchantment. Absent means "work it out automatically". */
    public enum Mark {
        /** "I have it", whatever the scans say. */
        HAVE,
        /** "A villager sells it", whatever the scans say. */
        VILLAGER,
        /** "I still need it", ignoring any book the scans found. */
        NEED
    }

    /** Whether a needed enchantment is covered. */
    public enum Status {
        /** Nothing found at the level the item needs. */
        NEEDED,
        /** A book was found, but at a lower level than the item needs. */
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
     */
    public record Need(String id, int level, boolean table) {}

    /** A book for {@code id} at {@code level}, found at {@code source}. */
    public record Sighting(String id, Source source, int level) {}

    /**
     * The checklist's verdict for one need.
     *
     * @param source    where the covering (or best partial) book is; null when nothing was found
     * @param haveLevel the level of that book (the needed level for hand ticks); 0 when nothing was found
     */
    public record Row(Need need, Status status, Source source, int haveLevel) {
        public boolean done() {
            return status == Status.READY;
        }
    }

    /** Decides one need's row from its hand mark, or failing that, from the best sighting. */
    public static Row resolve(Need need, Collection<Sighting> sightings, Mark mark) {
        if (mark == Mark.NEED) {
            return new Row(need, Status.NEEDED, null, 0);
        }
        if (mark == Mark.HAVE) {
            return new Row(need, Status.READY, Source.MANUAL, need.level());
        }
        if (mark == Mark.VILLAGER) {
            return new Row(need, Status.READY, Source.VILLAGER, need.level());
        }

        Sighting best = null;
        for (Sighting s : sightings) {
            if (!s.id().equals(need.id())) continue;
            if (best == null || better(s, best)) best = s;
        }

        if (best == null) {
            return new Row(need, Status.NEEDED, null, 0);
        }
        Status status = best.level() >= need.level() ? Status.READY : Status.PARTIAL;
        return new Row(need, status, best.source(), best.level());
    }

    /** A higher level wins; on equal levels the closer source (inventory, then storage, then villager) wins. */
    private static boolean better(Sighting a, Sighting b) {
        if (a.level() != b.level()) return a.level() > b.level();
        return a.source().ordinal() < b.source().ordinal();
    }

    /**
     * The next hand mark when the player toggles "have it" on a row: a covered row becomes needed,
     * anything else becomes had. Returns null to clear the mark when that already matches what the
     * scans say on their own, so hand marks never linger without reason.
     */
    public static Mark toggleHave(Row row, Row automatic) {
        Mark next = row.done() ? Mark.NEED : Mark.HAVE;
        return matches(next, automatic) ? null : next;
    }

    /** The next hand mark when the player toggles "a villager sells it" on a row. */
    public static Mark toggleVillager(Row row, Row automatic) {
        Mark next = (row.done() && row.source() == Source.VILLAGER) ? Mark.NEED : Mark.VILLAGER;
        return matches(next, automatic) ? null : next;
    }

    /** Whether the scans alone already give the result this mark would. */
    private static boolean matches(Mark mark, Row automatic) {
        return switch (mark) {
            case NEED -> automatic.status() != Status.READY;
            case HAVE -> automatic.done() && automatic.source() != Source.VILLAGER;
            case VILLAGER -> automatic.done() && automatic.source() == Source.VILLAGER;
        };
    }
}
