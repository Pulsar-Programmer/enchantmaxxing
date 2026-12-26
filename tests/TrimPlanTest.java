import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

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

    @Test
    void aStepFollowsTheInventoryUntilTickedByHand() {
        var task = new Task(HELMET, SILENCE, GOLD);
        assertTrue(task.has(Step.MATERIAL, true));
        assertFalse(task.has(Step.MATERIAL, false));
        task.set(Step.MATERIAL, true, false);
        assertTrue(task.has(Step.MATERIAL, false));
        assertFalse(task.has(Step.GEAR, false));
        task.set(Step.MATERIAL, true, true); // Agrees with the inventory, so that decides again.
        assertFalse(task.has(Step.MATERIAL, false));
    }

    @Test
    void aFinishedTaskStaysFinishedUntilUntickedByHand() {
        var task = new Task(HELMET, SILENCE, GOLD);
        assertTrue(task.markDone());
        assertFalse(task.markDone(), "already known");
        assertTrue(task.has(Step.GEAR, false), "the gear can go in a chest");
        task.undo();
        assertFalse(task.markDone(), "still carrying it does not tick it again");
        assertFalse(task.isDone());
    }

    @Test
    void tasksThatNeedTheSameThingTakeTurns() {
        var plan = new TrimPlan();
        var first = new Task(HELMET, SILENCE, GOLD);
        var second = new Task(SWORD, LINEAR, GOLD);
        plan.add(first);
        plan.add(second);
        assertEquals(1, plan.turn(first, Task::material));
        assertEquals(2, plan.turn(second, Task::material));
        assertEquals(1, plan.turn(second, Task::gear));
        first.markDone(); // Its gold is used up.
        assertEquals(1, plan.turn(second, Task::material));
    }

    @Test
    void savingAndLoadingKeepsEverything() {
        var plan = new TrimPlan();
        var ticked = new Task(HELMET, SILENCE, GOLD);
        ticked.set(Step.GEAR, true, false);
        ticked.set(Step.MATERIAL, false, true);
        var done = new Task(SWORD, LINEAR, GOLD);
        done.markDone();
        done.onStand(true);
        plan.add(ticked);
        plan.add(done);
        plan.markSeen(SILENCE);
        plan.toggleFound(LINEAR);

        var loaded = new TrimPlan();
        loaded.fromJson(JsonParser.parseString(plan.toJson().toString()).getAsJsonObject());
        assertEquals(plan.toJson(), loaded.toJson());
        assertTrue(loaded.tasks().get(0).has(Step.GEAR, false));
        assertFalse(loaded.tasks().get(0).has(Step.MATERIAL, true));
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
                        "has_gear": "yes", "done": 1}],
             "seen": [3, null, "", "minecraft:silence"],
             "found_by_hand": {"minecraft:eye": "true", "tooltrims:linear": true}}
            """).getAsJsonObject());
        assertEquals(List.of(SWORD), plan.tasks().stream().map(Task::gear).toList());
        assertFalse(plan.tasks().getFirst().has(Step.GEAR, false));
        assertFalse(plan.tasks().getFirst().isDone());
        assertTrue(plan.isFound(SILENCE));
        assertTrue(plan.isFound(LINEAR));
        assertFalse(plan.isFound("minecraft:eye"));

        plan.fromJson(JsonParser.parseString("{\"tasks\": {}, \"seen\": 1, \"found_by_hand\": []}").getAsJsonObject());
        assertTrue(plan.tasks().isEmpty());
    }
}
