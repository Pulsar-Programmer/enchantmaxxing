import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.checklist.ChecklistPlan;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Need;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Sighting;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;

/** Tests the item checklists' tick rules (issue #106). */
class ChecklistPlanTest {

    static final Need SHARP = new Need("minecraft:sharpness", 5, true);
    static final Need UNBREAK = new Need("minecraft:unbreaking", 3, true);
    static final Need MENDING = new Need("minecraft:mending", 1, false);

    @Test
    void nothing_found_is_needed() {
        Row row = ChecklistPlan.resolve(SHARP, List.of(), null);
        assertEquals(Status.NEEDED, row.status());
        assertNull(row.source());
        assertFalse(row.done());
    }

    @Test
    void book_at_needed_level_covers_lower_is_partial() {
        var seen = List.of(
            new Sighting("minecraft:sharpness", Source.STORAGE, 4),
            new Sighting("minecraft:unbreaking", Source.INVENTORY, 3));
        assertEquals(new Row(SHARP, Status.PARTIAL, Source.STORAGE, 4), ChecklistPlan.resolve(SHARP, seen, null));
        assertEquals(new Row(UNBREAK, Status.READY, Source.INVENTORY, 3), ChecklistPlan.resolve(UNBREAK, seen, null));
    }

    @Test
    void higher_level_wins_then_closer_source() {
        Row row = ChecklistPlan.resolve(SHARP, List.of(
            new Sighting("minecraft:sharpness", Source.VILLAGER, 5),
            new Sighting("minecraft:sharpness", Source.INVENTORY, 4),
            new Sighting("minecraft:sharpness", Source.STORAGE, 5)), null);
        assertEquals(new Row(SHARP, Status.READY, Source.STORAGE, 5), row);
    }

    @Test
    void hand_marks_override_scans() {
        var seen = List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5));
        assertEquals(Status.NEEDED, ChecklistPlan.resolve(SHARP, seen, Mark.NEED).status());
        assertEquals(Source.VILLAGER, ChecklistPlan.resolve(MENDING, seen, Mark.VILLAGER).source());
        assertEquals(Source.MANUAL, ChecklistPlan.resolve(UNBREAK, seen, Mark.HAVE).source());
    }

    @Test
    void sightings_for_other_enchantments_are_ignored() {
        var seen = List.of(new Sighting("minecraft:smite", Source.INVENTORY, 5));
        assertEquals(Status.NEEDED, ChecklistPlan.resolve(SHARP, seen, null).status());
    }

    @Test
    void toggle_have_cycles_and_clears_redundant_marks() {
        Row needed = ChecklistPlan.resolve(SHARP, List.of(), null);
        assertEquals(Mark.HAVE, ChecklistPlan.toggleHave(needed, needed));
        Row ticked = ChecklistPlan.resolve(SHARP, List.of(), Mark.HAVE);
        // Unticking a hand tick returns to the automatic "needed", so the mark is simply dropped.
        assertNull(ChecklistPlan.toggleHave(ticked, needed));

        var seen = List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5));
        Row auto = ChecklistPlan.resolve(SHARP, seen, null);
        assertEquals(Mark.NEED, ChecklistPlan.toggleHave(auto, auto));
        Row forced = ChecklistPlan.resolve(SHARP, seen, Mark.NEED);
        assertNull(ChecklistPlan.toggleHave(forced, auto));
    }

    @Test
    void toggle_villager() {
        Row needed = ChecklistPlan.resolve(MENDING, List.of(), null);
        assertEquals(Mark.VILLAGER, ChecklistPlan.toggleVillager(needed, needed));
        Row v = ChecklistPlan.resolve(MENDING, List.of(), Mark.VILLAGER);
        assertNull(ChecklistPlan.toggleVillager(v, needed));
        // A row ticked as "have" switches to villager rather than unticking.
        Row have = ChecklistPlan.resolve(MENDING, List.of(), Mark.HAVE);
        assertEquals(Mark.VILLAGER, ChecklistPlan.toggleVillager(have, needed));
        // Seen at a villager already: right-click means "no, I still need it".
        var seen = List.of(new Sighting("minecraft:mending", Source.VILLAGER, 1));
        Row auto = ChecklistPlan.resolve(MENDING, seen, null);
        assertEquals(Mark.NEED, ChecklistPlan.toggleVillager(auto, auto));
    }
}
