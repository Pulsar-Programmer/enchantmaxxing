import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.trims.TrimPlan;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;

/** What Trim Maxxing remembers: tasks, their checks and the templates found. */
public class TrimPlanTest {

    private static final String HELMET = "minecraft:diamond_helmet";
    private static final String SWORD = "minecraft:iron_sword";
    private static final String SILENCE = "minecraft:silence";
    private static final String LINEAR = "tooltrims:linear";
    private static final String GOLD = "minecraft:gold";

    @Test
    void aHandUntickWinsOverSightings() {
        var plan = new TrimPlan();
        assertTrue(plan.markSeen(SILENCE));
        plan.toggleFound(SILENCE);
        assertFalse(plan.markSeen(SILENCE));
        assertFalse(plan.isFound(SILENCE));
    }

    @Test
    void tickingAndUntickingLetsALaterSightingCount() {
        var plan = new TrimPlan();
        plan.toggleFound(SILENCE);
        plan.toggleFound(SILENCE);
        assertFalse(plan.isFound(SILENCE));
        assertTrue(plan.markSeen(SILENCE));
        assertTrue(plan.isFound(SILENCE));
    }

    private static Status status(TrimPlan plan, Task task, Step step, int carried, boolean autocheck) {
        return plan.row(task, step, carried, autocheck).status();
    }

    @Test
    void whatYouCarryIsPartialOnlyWithAutocheck() {
        var plan = new TrimPlan();
        var task = new Task(HELMET, SILENCE, GOLD);
        plan.add(task);
        for (var step : Step.values()) {
            assertEquals(Status.NEEDED, status(plan, task, step, 0, true));
            assertEquals(Status.PARTIAL, status(plan, task, step, 1, true));
            assertEquals(Status.NEEDED, status(plan, task, step, 1, false));
            assertEquals(Source.INVENTORY, plan.row(task, step, 1, false).source());
        }
    }

    @Test
    void clicksMarkReadyOrPartialAndBack() {
        var plan = new TrimPlan();
        var task = new Task(HELMET, SILENCE, GOLD);
        plan.add(task);
        for (var target : List.of(Status.PARTIAL, Status.READY)) {
            plan.toggle(task, Step.TEMPLATE, 0, false, target);
            assertEquals(target, status(plan, task, Step.TEMPLATE, 0, false));
        }
        plan.toggle(task, Step.TEMPLATE, 0, false, Status.READY);
        assertEquals(Status.NEEDED, status(plan, task, Step.TEMPLATE, 0, false));
        plan.toggle(task, Step.GEAR, 1, true, Status.PARTIAL);
        assertEquals(Status.NEEDED, status(plan, task, Step.GEAR, 1, true), "unchecked although you carry it");
    }

    @Test
    void containersAreRememberedUntilTheTaskUsesTheItem() {
        var plan = new TrimPlan();
        var first = new Task(HELMET, SILENCE, GOLD);
        var second = new Task(SWORD, LINEAR, GOLD);
        plan.add(first);
        plan.add(second);
        assertTrue(plan.saw(Step.MATERIAL, GOLD, 1));
        assertFalse(plan.saw(Step.MATERIAL, GOLD, 1), "already known");
        assertEquals(Source.STORAGE, plan.row(first, Step.MATERIAL, 0, true).source());
        assertEquals(Status.NEEDED, status(plan, second, Step.MATERIAL, 0, true), "the first task gets it");
        plan.finish(first);
        assertEquals(Status.NEEDED, status(plan, second, Step.MATERIAL, 0, true), "used up");
        plan.toggle(second, Step.MATERIAL, 1, true, Status.PARTIAL);
        plan.saw(Step.MATERIAL, GOLD, 3);
        assertEquals(Status.PARTIAL, status(plan, second, Step.MATERIAL, 0, true), "more of it clears the uncheck");
    }

    @Test
    void aFinishedTaskStaysFinishedUntilUntickedByHand() {
        var plan = new TrimPlan();
        var task = new Task(HELMET, SILENCE, GOLD);
        plan.add(task);
        assertTrue(plan.finish(task));
        assertFalse(plan.finish(task), "already known");
        assertTrue(plan.isFound(SILENCE));
        assertEquals(Status.READY, status(plan, task, Step.GEAR, 0, false), "the gear can go in a chest");
        plan.toggle(task, Step.GEAR, 0, false, Status.READY);
        assertFalse(plan.finish(task), "still carrying it does not tick it again");
        assertFalse(task.isDone());
    }

    @Test
    void tasksThatNeedTheSameThingTakeTurns() {
        var plan = new TrimPlan();
        var first = new Task(HELMET, SILENCE, GOLD);
        var second = new Task(SWORD, LINEAR, GOLD);
        plan.add(first);
        plan.add(second);
        assertEquals(1, plan.turn(first, Step.MATERIAL));
        assertEquals(2, plan.turn(second, Step.MATERIAL));
        assertEquals(1, plan.turn(second, Step.GEAR));
        first.markDone(); // Its gold is used up.
        assertEquals(1, plan.turn(second, Step.MATERIAL));
    }

    @Test
    void savingAndLoadingKeepsEverything() {
        var plan = new TrimPlan();
        var ticked = new Task(HELMET, SILENCE, GOLD);
        var done = new Task(SWORD, LINEAR, GOLD);
        done.markDone();
        done.onStand(true);
        plan.add(ticked);
        plan.add(done);
        plan.toggle(ticked, Step.GEAR, 0, false, Status.READY);
        plan.toggle(ticked, Step.MATERIAL, 1, true, Status.PARTIAL);
        plan.saw(Step.TEMPLATE, SILENCE, 2);
        plan.markSeen(SILENCE);
        plan.toggleFound(LINEAR);

        var loaded = new TrimPlan();
        loaded.fromJson(JsonParser.parseString(plan.toJson().toString()).getAsJsonObject());
        assertEquals(plan.toJson(), loaded.toJson());
        var first = loaded.tasks().get(0);
        assertEquals(Status.READY, status(loaded, first, Step.GEAR, 0, false));
        assertEquals(Status.PARTIAL, status(loaded, first, Step.TEMPLATE, 0, true));
        assertEquals(Status.NEEDED, status(loaded, first, Step.MATERIAL, 1, true));
        assertTrue(loaded.tasks().get(1).isDone());
        assertTrue(loaded.tasks().get(1).onStand());
        assertFalse(loaded.tasks().get(0).onStand());
        assertTrue(loaded.isFound(SILENCE));
        assertTrue(loaded.isFound(LINEAR));
    }

    @Test
    void brokenEntriesDoNotLoseTheRest() {
        var plan = new TrimPlan();
        plan.fromJson(JsonParser.parseString("""
            {"tasks": [7, null, {"gear": "minecraft:bow"}, {"gear": 1, "pattern": "a", "material": "b"},
                       {"gear": "minecraft:iron_sword", "pattern": "tooltrims:linear", "material": "minecraft:gold",
                        "marks": {"gear": "MAYBE", "material": 1}, "done": 1}],
             "stored": {"gear": 4, "material": {"minecraft:gold": "x"}},
             "seen": [3, null, "", "minecraft:silence"],
             "found_by_hand": {"minecraft:eye": "true", "tooltrims:linear": true}}
            """).getAsJsonObject());
        assertEquals(List.of(SWORD), plan.tasks().stream().map(Task::gear).toList());
        for (var step : Step.values()) assertEquals(Status.NEEDED, status(plan, plan.tasks().getFirst(), step, 0, true));
        assertFalse(plan.tasks().getFirst().isDone());
        assertTrue(plan.isFound(SILENCE));
        assertTrue(plan.isFound(LINEAR));
        assertFalse(plan.isFound("minecraft:eye"));

        plan.fromJson(JsonParser.parseString("{\"tasks\": {}, \"seen\": 1, \"found_by_hand\": []}").getAsJsonObject());
        assertTrue(plan.tasks().isEmpty());
    }
}
