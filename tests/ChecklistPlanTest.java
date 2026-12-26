import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.checklist.ChecklistPlan;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Need;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Sighting;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;

/** Tests the Enchantment Checklist's ordering and tick rules (issue #106). */
class ChecklistPlanTest {

    static final Need SHARP = new Need("minecraft:sharpness", 5, 1, true);
    static final Need UNBREAK = new Need("minecraft:unbreaking", 3, 3, true);
    static final Need MENDING = new Need("minecraft:mending", 1, 4, false);
    static final Need LOOT = new Need("minecraft:looting", 3, 1, true);

    static Row find(List<Row> rows, String id) {
        return rows.stream().filter(r -> r.need().id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void nothing_found_everything_needed_table_first_by_demand() {
        var rows = ChecklistPlan.plan(List.of(SHARP, UNBREAK, MENDING, LOOT), List.of(), Map.of());
        assertEquals(List.of("minecraft:unbreaking", "minecraft:sharpness", "minecraft:looting", "minecraft:mending"),
            rows.stream().map(r -> r.need().id()).toList());
        assertTrue(rows.get(0).nextUp());
        assertEquals(1, rows.stream().filter(Row::nextUp).count());
        assertEquals(0, ChecklistPlan.doneCount(rows));
    }

    @Test
    void equal_demand_breaks_tie_on_level_then_id() {
        var a = new Need("minecraft:a", 2, 1, true);
        var b = new Need("minecraft:b", 4, 1, true);
        var c = new Need("minecraft:c", 4, 1, true);
        var rows = ChecklistPlan.plan(List.of(a, c, b), List.of(), Map.of());
        assertEquals(List.of("minecraft:b", "minecraft:c", "minecraft:a"), rows.stream().map(r -> r.need().id()).toList());
    }

    @Test
    void book_at_needed_level_covers_lower_is_partial() {
        var rows = ChecklistPlan.plan(List.of(SHARP, UNBREAK), List.of(
            new Sighting("minecraft:sharpness", Source.STORAGE, 4),
            new Sighting("minecraft:unbreaking", Source.INVENTORY, 3)), Map.of());
        Row sharp = find(rows, "minecraft:sharpness");
        assertEquals(Status.PARTIAL, sharp.status());
        assertEquals(4, sharp.haveLevel());
        assertEquals(Source.STORAGE, sharp.source());
        Row unb = find(rows, "minecraft:unbreaking");
        assertEquals(Status.READY, unb.status());
        assertEquals(Source.INVENTORY, unb.source());
        // Open rows first, covered last; the partial one is still "next up".
        assertEquals("minecraft:sharpness", rows.get(0).need().id());
        assertTrue(rows.get(0).nextUp());
        assertFalse(rows.get(1).nextUp());
    }

    @Test
    void higher_level_wins_then_closer_source() {
        var rows = ChecklistPlan.plan(List.of(SHARP), List.of(
            new Sighting("minecraft:sharpness", Source.VILLAGER, 5),
            new Sighting("minecraft:sharpness", Source.INVENTORY, 4),
            new Sighting("minecraft:sharpness", Source.STORAGE, 5)), Map.of());
        assertEquals(Source.STORAGE, rows.get(0).source());
        assertEquals(Status.READY, rows.get(0).status());
    }

    @Test
    void hand_marks_override_scans() {
        Map<String, Mark> marks = new HashMap<>();
        marks.put("minecraft:sharpness", Mark.NEED);
        marks.put("minecraft:mending", Mark.VILLAGER);
        marks.put("minecraft:looting", Mark.HAVE);
        var rows = ChecklistPlan.plan(List.of(SHARP, MENDING, LOOT),
            List.of(new Sighting("minecraft:sharpness", Source.INVENTORY, 5)), marks);
        assertEquals(Status.NEEDED, find(rows, "minecraft:sharpness").status());
        assertTrue(find(rows, "minecraft:sharpness").manual());
        assertEquals(Source.VILLAGER, find(rows, "minecraft:mending").source());
        assertEquals(Source.MANUAL, find(rows, "minecraft:looting").source());
        assertEquals(2, ChecklistPlan.doneCount(rows));
    }

    @Test
    void sightings_for_other_enchantments_are_ignored() {
        var rows = ChecklistPlan.plan(List.of(SHARP), List.of(new Sighting("minecraft:smite", Source.INVENTORY, 5)), Map.of());
        assertEquals(Status.NEEDED, rows.get(0).status());
    }

    @Test
    void no_next_up_when_only_treasure_is_open() {
        var rows = ChecklistPlan.plan(List.of(MENDING), List.of(), Map.of());
        assertFalse(rows.get(0).nextUp());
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

    @Test
    void empty_plan() {
        assertTrue(ChecklistPlan.plan(List.of(), List.of(), Map.of()).isEmpty());
    }
}
