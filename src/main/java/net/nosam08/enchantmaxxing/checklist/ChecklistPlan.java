package net.nosam08.enchantmaxxing.checklist;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The pure decision logic behind the Enchantment Checklist (issue #106), kept free of Minecraft
 * classes so it can be reasoned about and tested on its own.
 *
 * Given what the active tasks still need ({@link Need}), where matching books have been seen
 * ({@link Sighting}) and what the player ticked by hand ({@link Mark}), it decides for every needed
 * enchantment whether it is covered, and orders the list so the thing to go and get next is on top:
 * enchantments the enchanting table can roll come first, the ones the most tasks are waiting on
 * lead, and the very first of them is flagged as "next up".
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
        /** Nothing found at the level the tasks need. */
        NEEDED,
        /** A book was found, but at a lower level than the tasks need. */
        PARTIAL,
        /** Covered: a book at the needed level (or better) was found, or the player ticked it. */
        READY
    }

    /**
     * One enchantment the active tasks still need.
     *
     * @param id     the enchantment's registry id, e.g. {@code minecraft:sharpness}
     * @param level  the highest level any active task needs
     * @param demand how many active tasks need it
     * @param table  whether the enchanting table can roll it (not a treasure enchantment)
     */
    public record Need(String id, int level, int demand, boolean table) {}

    /** A book for {@code id} at {@code level}, found at {@code source}. */
    public record Sighting(String id, Source source, int level) {}

    /**
     * The checklist's verdict for one need.
     *
     * @param source    where the covering (or best partial) book is; null when nothing was found
     * @param haveLevel the level of that book (the needed level for hand ticks); 0 when nothing was found
     * @param manual    whether the player's hand mark decided this row
     * @param nextUp    whether this is the first thing to get from the enchanting table
     */
    public record Row(Need need, Status status, Source source, int haveLevel, boolean manual, boolean nextUp) {
        public boolean done() {
            return status == Status.READY;
        }
    }

    /** Orders rows that still need work: table enchantments first, then most-demanded, then highest level, then id. */
    static final Comparator<Row> OPEN_ORDER = Comparator
        .comparing((Row r) -> !r.need().table())
        .thenComparing(r -> -r.need().demand())
        .thenComparing(r -> -r.need().level())
        .thenComparing(r -> r.need().id());

    /** Orders covered rows: grouped by where the book is, then by id. */
    static final Comparator<Row> DONE_ORDER = Comparator
        .comparing((Row r) -> r.source() == null ? Source.values().length : r.source().ordinal())
        .thenComparing(r -> r.need().id());

    /**
     * Builds the checklist. Open rows (needed or partial) come first in priority order, followed by
     * the covered rows.
     */
    public static List<Row> plan(Collection<Need> needs, Collection<Sighting> sightings, Map<String, Mark> marks) {
        List<Row> open = new ArrayList<>();
        List<Row> done = new ArrayList<>();

        for (Need need : needs) {
            Row row = resolve(need, sightings, marks.get(need.id()));
            (row.done() ? done : open).add(row);
        }

        open.sort(OPEN_ORDER);
        done.sort(DONE_ORDER);

        // Flag the first open enchantment the enchanting table can roll as the one to go for next.
        for (int i = 0; i < open.size(); i++) {
            Row row = open.get(i);
            if (row.need().table()) {
                open.set(i, new Row(row.need(), row.status(), row.source(), row.haveLevel(), row.manual(), true));
                break;
            }
        }

        List<Row> all = new ArrayList<>(open.size() + done.size());
        all.addAll(open);
        all.addAll(done);
        return all;
    }

    /** Decides one need's row from its hand mark, or failing that, from the best sighting. */
    public static Row resolve(Need need, Collection<Sighting> sightings, Mark mark) {
        if (mark == Mark.NEED) {
            return new Row(need, Status.NEEDED, null, 0, true, false);
        }
        if (mark == Mark.HAVE) {
            return new Row(need, Status.READY, Source.MANUAL, need.level(), true, false);
        }
        if (mark == Mark.VILLAGER) {
            return new Row(need, Status.READY, Source.VILLAGER, need.level(), true, false);
        }

        Sighting best = null;
        for (Sighting s : sightings) {
            if (!s.id().equals(need.id())) continue;
            if (best == null || better(s, best)) best = s;
        }

        if (best == null) {
            return new Row(need, Status.NEEDED, null, 0, false, false);
        }
        Status status = best.level() >= need.level() ? Status.READY : Status.PARTIAL;
        return new Row(need, status, best.source(), best.level(), false, false);
    }

    /** A higher level wins; on equal levels the closer source (inventory, then storage, then villager) wins. */
    private static boolean better(Sighting a, Sighting b) {
        if (a.level() != b.level()) return a.level() > b.level();
        return a.source().ordinal() < b.source().ordinal();
    }

    /** How many rows are covered. */
    public static int doneCount(List<Row> rows) {
        int n = 0;
        for (Row r : rows) if (r.done()) n++;
        return n;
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
