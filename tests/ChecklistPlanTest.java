import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;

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
        Row row = ChecklistPlan.resolve(SHARP, List.of(), null, true);
        assertEquals(Status.NEEDED, row.status());
        assertNull(row.source());
        assertFalse(row.done());
    }

    @Test
    void a_found_book_is_partial_only_with_autocheck() {
        var seen = List.of(new Sighting("minecraft:unbreaking", Source.INVENTORY, 3));
        assertEquals(new Row(UNBREAK, Status.PARTIAL, Source.INVENTORY), ChecklistPlan.resolve(UNBREAK, seen, null, true));
        assertEquals(new Row(UNBREAK, Status.NEEDED, Source.INVENTORY), ChecklistPlan.resolve(UNBREAK, seen, null, false));
    }

    @Test
    void higher_level_wins_then_closer_source() {
        Row row = ChecklistPlan.resolve(SHARP, List.of(
            new Sighting("minecraft:sharpness", Source.VILLAGER, 5),
            new Sighting("minecraft:sharpness", Source.INVENTORY, 4),
            new Sighting("minecraft:sharpness", Source.STORAGE, 5)), null, true);
        assertEquals(new Row(SHARP, Status.PARTIAL, Source.STORAGE), row);
    }

    @Test
    void hand_marks_override_scans() {
        var seen = List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5));
        assertEquals(Status.NEEDED, ChecklistPlan.resolve(SHARP, seen, Mark.NEED, true).status());
        assertEquals(Status.PARTIAL, ChecklistPlan.resolve(SHARP, seen, Mark.PARTIAL, true).status());
        assertEquals(Status.READY, ChecklistPlan.resolve(UNBREAK, seen, Mark.HAVE, true).status());
    }

    @Test
    void sightings_for_other_enchantments_are_ignored() {
        var seen = List.of(new Sighting("minecraft:smite", Source.INVENTORY, 5));
        assertEquals(Status.NEEDED, ChecklistPlan.resolve(SHARP, seen, null, true).status());
    }

    /** Toggles to {@code target} twice from what the scans say, returning the status after each. */
    private static List<Status> twice(List<Sighting> seen, Status target) {
        Row auto = ChecklistPlan.resolve(SHARP, seen, null, true);
        Row once = ChecklistPlan.resolve(SHARP, seen, ChecklistPlan.toggle(auto, auto, target), true);
        Mark again = ChecklistPlan.toggle(once, auto, target);
        assertNull(again, "undoing leaves no mark behind");
        return List.of(once.status(), ChecklistPlan.resolve(SHARP, seen, again, true).status());
    }

    @Test
    void toggling_twice_goes_back_to_what_the_scans_say() {
        var none = List.<Sighting>of();
        var found = List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5));

        assertEquals(List.of(Status.READY, Status.NEEDED), twice(none, Status.READY));
        assertEquals(List.of(Status.PARTIAL, Status.NEEDED), twice(none, Status.PARTIAL));
        assertEquals(List.of(Status.READY, Status.PARTIAL), twice(found, Status.READY));
        assertEquals(List.of(Status.NEEDED, Status.PARTIAL), twice(found, Status.PARTIAL));
    }

    @Test
    void a_ready_tick_can_become_partial() {
        Row auto = ChecklistPlan.resolve(SHARP, List.of(), null, true);
        Row have = ChecklistPlan.resolve(SHARP, List.of(), Mark.HAVE, true);
        assertEquals(Mark.PARTIAL, ChecklistPlan.toggle(have, auto, Status.PARTIAL));
    }

    @Test
    void the_constraint_is_the_first_combine_still_missing_a_book() {
        String order = "(((OBJ,a;1),b;2),((c;3,d;1),e;1))";
        assertEquals(Set.of("a"), ChecklistPlan.constraint(order, Set.of("a", "b", "c", "d", "e")));
        assertEquals(Set.of("b"), ChecklistPlan.constraint(order, Set.of("b", "c", "d", "e")));
        assertEquals(Set.of("c", "d"), ChecklistPlan.constraint(order, Set.of("c", "d", "e")));
        assertEquals(Set.of("d"), ChecklistPlan.constraint(order, Set.of("d", "e")));
        assertEquals(Set.of("e"), ChecklistPlan.constraint(order, Set.of("e")));
        assertEquals(Set.of(), ChecklistPlan.constraint(order, Set.of()));
    }
}
