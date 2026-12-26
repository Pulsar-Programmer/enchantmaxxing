import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.trims.TrimPlan;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Loadout;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Slot;
import net.nosam08.enchantmaxxing.trims.TrimPlan.SlotStatus;
import net.nosam08.enchantmaxxing.trims.TrimPlan.TodoRow;

/** Trim Maxxing's per-world plan (issue #26): to-do list, found templates, loadouts and saving. */
class TrimPlanTest {
    private static final String SENTRY = "minecraft:sentry";
    private static final String SILENCE = "minecraft:silence";
    private static final String WARD = "minecraft:ward";
    private static final String EYE = "minecraft:eye";
    private static final String GOLD = "minecraft:gold";
    private static final String DIAMOND = "minecraft:diamond";

    // ---------------------------------------------------------------- found

    @Test
    void markSeenReportsOnlyTheFirstChange() {
        var plan = new TrimPlan();
        assertFalse(plan.isFound(SENTRY));
        assertTrue(plan.markSeen(SENTRY));
        assertFalse(plan.markSeen(SENTRY));
        assertTrue(plan.isFound(SENTRY));
    }

    @Test
    void handUntickWinsOverASighting() {
        var plan = new TrimPlan();
        plan.markSeen(SENTRY);
        plan.setFound(SENTRY, false);
        assertFalse(plan.isFound(SENTRY));
        // Seeing it again does not undo the hand untick.
        assertFalse(plan.markSeen(SENTRY));
        assertFalse(plan.isFound(SENTRY));
    }

    @Test
    void handTickCountsWithoutASighting() {
        var plan = new TrimPlan();
        plan.setFound(WARD, true);
        assertTrue(plan.isFound(WARD));
        // Already found by hand, so a sighting changes nothing.
        assertFalse(plan.markSeen(WARD));
        assertTrue(plan.isFound(WARD));
    }

    @Test
    void untickThatAgreesWithSightingsLetsALaterSightingCount() {
        var plan = new TrimPlan();
        plan.setFound(SILENCE, true);
        plan.setFound(SILENCE, false); // agrees with "never seen", so no override is kept
        assertFalse(plan.isFound(SILENCE));
        assertTrue(plan.markSeen(SILENCE));
        assertTrue(plan.isFound(SILENCE));
    }

    @Test
    void toggleFoundFlipsBackAndForth() {
        var plan = new TrimPlan();
        plan.toggleFound(EYE);
        assertTrue(plan.isFound(EYE));
        plan.toggleFound(EYE);
        assertFalse(plan.isFound(EYE));

        plan.markSeen(SENTRY);
        plan.toggleFound(SENTRY);
        assertFalse(plan.isFound(SENTRY));
        plan.toggleFound(SENTRY);
        assertTrue(plan.isFound(SENTRY));
    }

    @Test
    void foundCountCountsOnlyFound() {
        var plan = new TrimPlan();
        plan.markSeen(SENTRY);
        plan.setFound(WARD, true);
        assertEquals(2, plan.foundCount(List.of(SENTRY, WARD, SILENCE)));
        assertEquals(0, plan.foundCount(List.of()));
    }

    // ---------------------------------------------------------------- to-do

    @Test
    void todoListsHandAddedThenLoadoutPatternsMissingFirst() {
        var plan = new TrimPlan();
        plan.setWanted(SILENCE, true);
        plan.setWanted(SENTRY, true);
        Loadout main = plan.newLoadout();
        main.pick(Slot.HEAD, new Pick(WARD, GOLD));
        main.pick(Slot.CHEST, new Pick(SENTRY, GOLD));
        plan.markSeen(SILENCE);

        List<TodoRow> rows = plan.todo();
        assertEquals(List.of(SENTRY, WARD, SILENCE), rows.stream().map(TodoRow::pattern).toList());

        TodoRow sentry = rows.get(0);
        assertFalse(sentry.found());
        assertTrue(sentry.byHand());
        assertEquals(List.of("Loadout"), sentry.loadouts());

        TodoRow ward = rows.get(1);
        assertFalse(ward.byHand());
        assertEquals(List.of("Loadout"), ward.loadouts());

        TodoRow silence = rows.get(2);
        assertTrue(silence.found());
        assertTrue(silence.byHand());
        assertEquals(List.of(), silence.loadouts());
    }

    @Test
    void hideFoundLeavesFoundRowsOutButNotTodoPatterns() {
        var plan = new TrimPlan();
        plan.setWanted(SILENCE, true);
        plan.setWanted(SENTRY, true);
        plan.markSeen(SILENCE);
        plan.hideFound = true;

        assertEquals(List.of(SENTRY), plan.todo().stream().map(TodoRow::pattern).toList());
        assertEquals(List.of(SILENCE, SENTRY), plan.todoPatterns());
    }

    @Test
    void wantedTogglesAndLoadoutsPutPatternsOnTheList() {
        var plan = new TrimPlan();
        plan.toggleWanted(EYE);
        assertTrue(plan.isWanted(EYE));
        assertTrue(plan.onTodo(EYE));
        plan.toggleWanted(EYE);
        assertFalse(plan.isWanted(EYE));
        assertFalse(plan.onTodo(EYE));

        Loadout a = plan.newLoadout();
        Loadout b = plan.newLoadout();
        a.pick(Slot.FEET, new Pick(EYE, null));
        b.pick(Slot.SWORD, new Pick(EYE, DIAMOND));
        assertTrue(plan.onTodo(EYE));
        assertFalse(plan.isWanted(EYE));
        assertEquals(List.of("Loadout", "Loadout 2"), plan.loadoutsUsing(EYE));
        assertEquals(List.of(), plan.loadoutsUsing(WARD));
    }

    @Test
    void removingALoadoutDropsItsPatternsFromTheList() {
        var plan = new TrimPlan();
        Loadout l = plan.newLoadout();
        l.pick(Slot.HEAD, new Pick(WARD, null));
        assertEquals(List.of(WARD), plan.todoPatterns());
        plan.remove(l);
        assertEquals(List.of(), plan.todoPatterns());
        assertTrue(plan.todo().isEmpty());
    }

    // ---------------------------------------------------------------- loadouts

    @Test
    void newLoadoutsGetFreeNames() {
        var plan = new TrimPlan();
        Loadout first = plan.newLoadout();
        Loadout second = plan.newLoadout();
        Loadout third = plan.newLoadout();
        assertEquals("Loadout", first.name());
        assertEquals("Loadout 2", second.name());
        assertEquals("Loadout 3", third.name());

        plan.remove(second);
        assertEquals("Loadout 2", plan.newLoadout().name());
        assertSame(third, plan.loadout("Loadout 3"));
        assertNull(plan.loadout("nope"));
    }

    @Test
    void loadoutsListIsReadOnly() {
        var plan = new TrimPlan();
        plan.newLoadout();
        assertThrows(UnsupportedOperationException.class, () -> plan.loadouts().clear());
    }

    @Test
    void duplicateCopiesPicksAndBaseRightAfterTheSource() {
        var plan = new TrimPlan();
        Loadout a = plan.newLoadout();
        Loadout b = plan.newLoadout();
        plan.rename(a, "Netherite set");
        a.base("diamond");
        a.pick(Slot.HEAD, new Pick(SILENCE, GOLD));
        a.pick(Slot.PICKAXE, new Pick(SENTRY, null));

        Loadout copy = plan.duplicate(a);
        assertEquals("Netherite set (copy)", copy.name());
        assertEquals("diamond", copy.base());
        assertEquals(new Pick(SILENCE, GOLD), copy.pick(Slot.HEAD));
        assertEquals(new Pick(SENTRY, null), copy.pick(Slot.PICKAXE));
        assertEquals(List.of(a, copy, b), plan.loadouts());

        // The copy is independent of its source.
        copy.pick(Slot.HEAD, Pick.EMPTY);
        assertEquals(new Pick(SILENCE, GOLD), a.pick(Slot.HEAD));

        assertEquals("Netherite set (copy) 2", plan.duplicate(a).name());
    }

    @Test
    void renameStripsRefusesBlanksAndNumbersTakenNames() {
        var plan = new TrimPlan();
        Loadout a = plan.newLoadout();
        Loadout b = plan.newLoadout();

        assertEquals("Main", plan.rename(a, "  Main  "));
        assertEquals("Main", a.name());
        assertEquals("Main", plan.rename(a, "   "));
        assertEquals("Main", plan.rename(a, null));
        assertEquals("Main", plan.rename(a, "Main"));

        assertEquals("Main 2", plan.rename(b, "Main"));
        assertEquals("Main 2", b.name());
    }

    @Test
    void renameToATakenNameKeepsTheLoadoutsOwnNumber() {
        var plan = new TrimPlan();
        plan.newLoadout();                 // "Loadout"
        Loadout second = plan.newLoadout(); // "Loadout 2"
        // "Loadout" is taken, so the free name would be "Loadout 2", which is this loadout's own name.
        assertEquals("Loadout 2", plan.rename(second, "Loadout"));
    }

    @Test
    void pickWithNothingChosenClearsTheSlot() {
        var l = new Loadout("x");
        l.pick(Slot.HEAD, new Pick(WARD, GOLD));
        l.pick(Slot.HEAD, new Pick(null, null));
        assertEquals(Pick.EMPTY, l.pick(Slot.HEAD));
        l.pick(Slot.CHEST, new Pick(WARD, GOLD));
        l.pick(Slot.CHEST, null);
        assertEquals(Pick.EMPTY, l.pick(Slot.CHEST));
    }

    @Test
    void materialWithoutPatternIsKeptButNotTrimmed() {
        var l = new Loadout("x");
        l.pick(Slot.LEGS, new Pick(null, GOLD));
        assertEquals(new Pick(null, GOLD), l.pick(Slot.LEGS));
        assertTrue(l.pick(Slot.LEGS).isEmpty());
        assertEquals(List.of(), l.trimmedSlots());
        assertEquals(List.of(), l.patterns());
        assertEquals(Map.of(), l.materials());
    }

    @Test
    void pickWithersKeepTheOtherHalf() {
        var p = new Pick(WARD, GOLD);
        assertEquals(new Pick(SILENCE, GOLD), p.withPattern(SILENCE));
        assertEquals(new Pick(WARD, null), p.withMaterial(null));
        assertTrue(Pick.EMPTY.isEmpty());
    }

    @Test
    void pickAllArmorFillsOnlyArmorSlots() {
        var l = new Loadout("x");
        l.togglePattern(Slot.armor(), SILENCE, DIAMOND);
        assertEquals(Slot.armor(), l.trimmedSlots());
        for (Slot s : Slot.tools()) assertEquals(Pick.EMPTY, l.pick(s));
        assertEquals(List.of(SILENCE), l.patterns());
        assertEquals(Map.of(DIAMOND, 4), l.materials());
    }

    @Test
    void patternsAreDistinctAndMaterialsAreCountedInSlotOrder() {
        var l = new Loadout("x");
        l.pick(Slot.SWORD, new Pick(EYE, DIAMOND));
        l.pick(Slot.FEET, new Pick(WARD, GOLD));
        l.pick(Slot.HEAD, new Pick(WARD, DIAMOND));
        l.pick(Slot.CHEST, new Pick(SENTRY, null)); // no material: not counted
        l.pick(Slot.LEGS, new Pick(SENTRY, GOLD));

        assertEquals(List.of(Slot.HEAD, Slot.CHEST, Slot.LEGS, Slot.FEET, Slot.SWORD), l.trimmedSlots());
        assertEquals(List.of(WARD, SENTRY, EYE), l.patterns());
        assertEquals(List.of(DIAMOND, GOLD), List.copyOf(l.materials().keySet()));
        assertEquals(Map.of(DIAMOND, 2, GOLD, 2), l.materials());
    }

    @Test
    void baseRefusesUnknownMaterials() {
        var l = new Loadout("x");
        assertEquals(TrimPlan.WORN, l.base());
        l.base("iron");
        assertEquals("iron", l.base());
        l.base("wood");
        assertEquals(TrimPlan.WORN, l.base());
    }

    @Test
    void patternsToggleOnAndOffAndKeepTheirMaterial() {
        var l = new Loadout("x");
        l.togglePattern(List.of(Slot.HEAD), SENTRY, DIAMOND);
        l.togglePattern(Slot.armor(), SENTRY, GOLD);
        assertEquals(new Pick(SENTRY, DIAMOND), l.pick(Slot.HEAD));
        assertEquals(new Pick(SENTRY, GOLD), l.pick(Slot.FEET));
        l.setMaterial(Slot.armor(), null);
        assertEquals(new Pick(SENTRY, null), l.pick(Slot.HEAD));
        l.togglePattern(Slot.armor(), SENTRY, GOLD);
        assertTrue(l.trimmedSlots().isEmpty());
        l.setMaterial(Slot.armor(), GOLD);
        assertEquals(Pick.EMPTY, l.pick(Slot.HEAD), "a material alone is not a trim");
    }

    @Test
    void materialsAreNeededAndTickedPerTrim() {
        var plan = new TrimPlan();
        plan.newLoadout().togglePattern(Slot.armor(), SENTRY, GOLD);
        plan.newLoadout().togglePattern(List.of(Slot.HEAD), SENTRY, DIAMOND);
        assertEquals(Map.of(GOLD, 4, DIAMOND, 1), plan.materialsFor(SENTRY));
        assertTrue(plan.materialsFor(WARD).isEmpty());

        assertTrue(plan.hasMaterial(SENTRY, GOLD, true), "your inventory decides until you do");
        plan.setMaterial(SENTRY, GOLD, true, false);
        assertTrue(plan.hasMaterial(SENTRY, GOLD, false));
        assertFalse(plan.hasMaterial(WARD, GOLD, false));

        var loaded = new TrimPlan();
        loaded.fromJson(plan.toJson());
        assertTrue(loaded.hasMaterial(SENTRY, GOLD, false));

        plan.setMaterial(SENTRY, GOLD, false, false);
        assertFalse(plan.hasMaterial(SENTRY, GOLD, false));
    }

    @Test
    void slotsByKeyAndShownSlots() {
        assertEquals(Slot.PICKAXE, Slot.byKey("pickaxe"));
        assertEquals(Slot.HEAD, Slot.byKey("head"));
        assertNull(Slot.byKey("helmet"));
        assertEquals(List.of(Slot.HEAD, Slot.CHEST, Slot.LEGS, Slot.FEET), Slot.shown(false));
        assertEquals(List.of(Slot.values()), Slot.shown(true));
        for (Slot s : Slot.armor()) assertFalse(s.tool);
        for (Slot s : Slot.tools()) assertTrue(s.tool);
    }

    // ---------------------------------------------------------------- status

    @Test
    void statusOfEachSlot() {
        var plan = new TrimPlan();
        Loadout l = plan.newLoadout();
        l.pick(Slot.HEAD, new Pick(SILENCE, GOLD));
        l.pick(Slot.CHEST, new Pick(WARD, null));
        plan.markSeen(WARD);

        assertEquals(SlotStatus.EMPTY, plan.status(l, Slot.LEGS, SILENCE, GOLD));

        assertEquals(SlotStatus.DONE, plan.status(l, Slot.HEAD, SILENCE, GOLD));
        assertEquals(SlotStatus.MISSING, plan.status(l, Slot.HEAD, SILENCE, DIAMOND)); // wrong material
        assertEquals(SlotStatus.MISSING, plan.status(l, Slot.HEAD, null, null));
        plan.setFound(SILENCE, true);
        assertEquals(SlotStatus.READY, plan.status(l, Slot.HEAD, SILENCE, DIAMOND));
        assertEquals(SlotStatus.READY, plan.status(l, Slot.HEAD, WARD, GOLD));

        // No material chosen: any material counts once the pattern matches.
        assertEquals(SlotStatus.DONE, plan.status(l, Slot.CHEST, WARD, DIAMOND));
        assertEquals(SlotStatus.DONE, plan.status(l, Slot.CHEST, WARD, null));
        assertEquals(SlotStatus.READY, plan.status(l, Slot.CHEST, null, null));
    }

    @Test
    void statusOfAMaterialOnlySlotIsEmpty() {
        var plan = new TrimPlan();
        Loadout l = plan.newLoadout();
        l.pick(Slot.FEET, new Pick(null, GOLD));
        assertEquals(SlotStatus.EMPTY, plan.status(l, Slot.FEET, null, GOLD));
    }

    @Test
    void missingTemplatesListsUnfoundPatternsOnce() {
        var plan = new TrimPlan();
        Loadout l = plan.newLoadout();
        l.togglePattern(Slot.armor(), WARD, GOLD);
        l.pick(Slot.SWORD, new Pick(EYE, null));
        l.pick(Slot.AXE, new Pick(SENTRY, null));
        plan.markSeen(EYE);
        assertEquals(List.of(WARD, SENTRY), plan.missingTemplates(l));
        plan.setFound(WARD, true);
        plan.setFound(SENTRY, true);
        assertEquals(List.of(), plan.missingTemplates(l));
    }

    // ---------------------------------------------------------------- JSON

    @Test
    void jsonRoundTrip() {
        var plan = new TrimPlan();
        plan.setWanted(SILENCE, true);
        plan.setWanted(EYE, true);
        plan.markSeen(SENTRY);
        plan.markSeen(WARD);
        plan.setFound(WARD, false);
        plan.setFound(EYE, true);
        plan.hideFound = true;
        Loadout main = plan.newLoadout();
        plan.rename(main, "Main");
        main.base("golden");
        main.togglePattern(Slot.armor(), SILENCE, GOLD);
        main.pick(Slot.HOE, new Pick(SENTRY, null));
        main.pick(Slot.SHOVEL, new Pick(null, DIAMOND));
        plan.newLoadout();

        JsonObject saved = plan.toJson();
        assertEquals(1, saved.get("version").getAsInt());

        var loaded = new TrimPlan();
        loaded.fromJson(saved);
        assertEquals(saved, loaded.toJson());

        assertTrue(loaded.isWanted(SILENCE));
        assertTrue(loaded.isFound(SENTRY));
        assertFalse(loaded.isFound(WARD));
        assertTrue(loaded.isFound(EYE));
        assertTrue(loaded.hideFound);
        assertEquals(List.of("Main", "Loadout"), loaded.loadouts().stream().map(Loadout::name).toList());
        Loadout back = loaded.loadout("Main");
        assertNotNull(back);
        assertEquals("golden", back.base());
        assertEquals(new Pick(SILENCE, GOLD), back.pick(Slot.LEGS));
        assertEquals(new Pick(SENTRY, null), back.pick(Slot.HOE));
        assertEquals(new Pick(null, DIAMOND), back.pick(Slot.SHOVEL));
        assertEquals(plan.todo(), loaded.todo());
    }

    @Test
    void jsonSurvivesAStringRoundTrip() {
        var plan = new TrimPlan();
        plan.setWanted(SENTRY, true);
        plan.newLoadout().pick(Slot.HEAD, new Pick(WARD, GOLD));
        String text = plan.toJson().toString();

        var loaded = new TrimPlan();
        loaded.fromJson(JsonParser.parseString(text).getAsJsonObject());
        assertEquals(plan.toJson(), loaded.toJson());
    }

    @Test
    void fromJsonReplacesTheWholePlan() {
        var plan = new TrimPlan();
        plan.setWanted(SENTRY, true);
        plan.markSeen(WARD);
        plan.hideFound = true;
        plan.newLoadout();

        plan.fromJson(new JsonObject());
        assertFalse(plan.isWanted(SENTRY));
        assertFalse(plan.isFound(WARD));
        assertFalse(plan.hideFound);
        assertTrue(plan.loadouts().isEmpty());
    }

    @Test
    void fromJsonSkipsMalformedEntries() {
        String json = """
            {
              "version": 99,
              "wanted": ["minecraft:silence", 3, "", "  ", null, ["nested"], {"a": 1}, "minecraft:eye"],
              "seen": "minecraft:sentry",
              "found_by_hand": {"minecraft:ward": true, "minecraft:eye": "yes", "minecraft:rib": 1, "minecraft:vex": false},
              "hide_found": "true",
              "loadouts": [
                "not an object",
                42,
                {"name": "Main", "base": "DIAMOND",
                 "slots": {"head": {"pattern": "minecraft:silence", "material": "minecraft:gold"},
                           "helmet": {"pattern": "minecraft:ward"},
                           "chest": "minecraft:ward",
                           "legs": {"pattern": 5, "material": "minecraft:iron"},
                           "feet": {}}},
                {"name": "Main", "base": "wood", "slots": []},
                {"base": "iron"},
                {"name": "   ", "slots": {"sword": {"pattern": "tooltrims:linear"}}}
              ]
            }
            """;
        var plan = new TrimPlan();
        plan.fromJson(JsonParser.parseString(json).getAsJsonObject());

        assertEquals(List.of(SILENCE, EYE, "tooltrims:linear"), plan.todoPatterns());
        assertTrue(plan.isWanted(EYE));
        assertFalse(plan.isFound(SENTRY)); // "seen" was not an array
        assertTrue(plan.isFound(WARD));
        assertFalse(plan.isFound(EYE));     // non-boolean override skipped
        assertFalse(plan.isFound("minecraft:rib"));
        assertFalse(plan.isFound("minecraft:vex"));
        assertFalse(plan.hideFound);        // string, not boolean

        assertEquals(List.of("Main", "Main 2", "Loadout", "Loadout 2"),
            plan.loadouts().stream().map(Loadout::name).toList());

        Loadout main = plan.loadout("Main");
        assertEquals("diamond", main.base());
        assertEquals(new Pick(SILENCE, GOLD), main.pick(Slot.HEAD));
        assertEquals(Pick.EMPTY, main.pick(Slot.CHEST));
        assertEquals(new Pick(null, "minecraft:iron"), main.pick(Slot.LEGS)); // bad pattern dropped, material kept
        assertEquals(Pick.EMPTY, main.pick(Slot.FEET));
        assertEquals(List.of(Slot.HEAD), main.trimmedSlots());

        assertEquals(TrimPlan.WORN, plan.loadout("Main 2").base()); // no such base
        assertTrue(plan.loadout("Main 2").trimmedSlots().isEmpty());
        assertEquals("iron", plan.loadout("Loadout").base());
        assertEquals(new Pick("tooltrims:linear", null), plan.loadout("Loadout 2").pick(Slot.SWORD));
    }

    @Test
    void fromJsonIgnoresWrongTypesAtTheTop() {
        String json = """
            {"wanted": {"minecraft:silence": true}, "seen": null, "found_by_hand": [],
             "hide_found": 1, "loadouts": {"name": "Main"}}
            """;
        var plan = new TrimPlan();
        plan.fromJson(JsonParser.parseString(json).getAsJsonObject());
        assertEquals(List.of(), plan.todoPatterns());
        assertFalse(plan.hideFound);
        assertTrue(plan.loadouts().isEmpty());
    }
}
