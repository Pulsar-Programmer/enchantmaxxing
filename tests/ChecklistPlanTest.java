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

    static final Need SHARP = new Need("minecraft:sharpness", 5, true, 10);
    static final Need UNBREAK = new Need("minecraft:unbreaking", 3, true, 5);
    static final Need MENDING = new Need("minecraft:mending", 1, false, 2);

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
        assertEquals(new Row(SHARP, Status.PARTIAL, Source.STORAGE), ChecklistPlan.resolve(SHARP, seen, null));
        assertEquals(new Row(UNBREAK, Status.READY, Source.INVENTORY), ChecklistPlan.resolve(UNBREAK, seen, null));
    }

    @Test
    void higher_level_wins_then_closer_source() {
        Row row = ChecklistPlan.resolve(SHARP, List.of(
            new Sighting("minecraft:sharpness", Source.VILLAGER, 5),
            new Sighting("minecraft:sharpness", Source.INVENTORY, 4),
            new Sighting("minecraft:sharpness", Source.STORAGE, 5)), null);
        assertEquals(new Row(SHARP, Status.READY, Source.STORAGE), row);
    }

    @Test
    void hand_marks_override_scans() {
        var seen = List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5));
        assertEquals(Status.NEEDED, ChecklistPlan.resolve(SHARP, seen, Mark.NEED).status());
        assertEquals(Status.PARTIAL, ChecklistPlan.resolve(SHARP, seen, Mark.PARTIAL).status());
        assertEquals(Status.READY, ChecklistPlan.resolve(UNBREAK, seen, Mark.HAVE).status());
    }

    @Test
    void sightings_for_other_enchantments_are_ignored() {
        var seen = List.of(new Sighting("minecraft:smite", Source.INVENTORY, 5));
        assertEquals(Status.NEEDED, ChecklistPlan.resolve(SHARP, seen, null).status());
    }

    /** Toggles to {@code target} twice from what the scans say, returning the status after each. */
    private static List<Status> twice(List<Sighting> seen, Status target) {
        Row auto = ChecklistPlan.resolve(SHARP, seen, null);
        Row once = ChecklistPlan.resolve(SHARP, seen, ChecklistPlan.toggle(auto, auto, target));
        Mark again = ChecklistPlan.toggle(once, auto, target);
        assertNull(again, "undoing leaves no mark behind");
        return List.of(once.status(), ChecklistPlan.resolve(SHARP, seen, again).status());
    }

    @Test
    void toggling_twice_goes_back_to_what_the_scans_say() {
        var none = List.<Sighting>of();
        var low = List.of(new Sighting("minecraft:sharpness", Source.STORAGE, 4));
        var full = List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5));

        assertEquals(List.of(Status.READY, Status.NEEDED), twice(none, Status.READY));
        assertEquals(List.of(Status.PARTIAL, Status.NEEDED), twice(none, Status.PARTIAL));
        assertEquals(List.of(Status.READY, Status.PARTIAL), twice(low, Status.READY));
        assertEquals(List.of(Status.NEEDED, Status.PARTIAL), twice(low, Status.PARTIAL));
        assertEquals(List.of(Status.NEEDED, Status.READY), twice(full, Status.READY));
        assertEquals(List.of(Status.PARTIAL, Status.READY), twice(full, Status.PARTIAL));
    }

    @Test
    void a_ready_tick_can_become_partial() {
        Row auto = ChecklistPlan.resolve(SHARP, List.of(), null);
        Row have = ChecklistPlan.resolve(SHARP, List.of(), Mark.HAVE);
        assertEquals(Mark.PARTIAL, ChecklistPlan.toggle(have, auto, Status.PARTIAL));
    }

    @Test
    void the_constraint_is_the_rarest_open_row_and_moves_on_when_done() {
        Row sharp = new Row(SHARP, Status.NEEDED, null);
        Row unbreaking = new Row(UNBREAK, Status.PARTIAL, null);
        assertEquals(2, ChecklistPlan.constraint(List.of(sharp, unbreaking, new Row(MENDING, Status.NEEDED, null))));
        assertEquals(5, ChecklistPlan.constraint(List.of(sharp, unbreaking, new Row(MENDING, Status.READY, null))));
        assertEquals(0, ChecklistPlan.constraint(List.of(new Row(MENDING, Status.READY, null))));
    }
}
