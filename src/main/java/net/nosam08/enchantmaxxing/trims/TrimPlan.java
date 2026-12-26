package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * What Trim Maxxing (issue #26) remembers for one world: the trims you are making and the templates
 * you have found. Everything is a registry id such as {@code minecraft:sentry}, with no Minecraft
 * classes, so it can be tested on its own.
 */
public final class TrimPlan {

    /** What to have for a task, besides the template. */
    public enum Step {
        GEAR("has_gear"),
        MATERIAL("has_material");

        /** Key used in the saved JSON. */
        private final String key;

        Step(String key) {
            this.key = key;
        }
    }

    /** One trim to put on one piece of gear. */
    public static final class Task {
        private final String gear;
        private final String pattern;
        private final String material;
        /** Hand overrides of the steps. Without one, your inventory decides. */
        private final Map<Step, Boolean> ticks = new EnumMap<>(Step.class);
        /** True once the trimmed piece was seen, false if you unticked it after that. */
        @Nullable private Boolean done;
        /** Whether the piece is on the armor stand you dress up. */
        private boolean onStand = false;

        public Task(String gear, String pattern, String material) {
            this.gear = gear;
            this.pattern = pattern;
            this.material = material;
        }

        public String gear() {
            return this.gear;
        }

        public String pattern() {
            return this.pattern;
        }

        public String material() {
            return this.material;
        }

        /** Whether a step is done: what you ticked by hand, else {@code inInventory}. A finished task has them all. */
        public boolean has(Step step, boolean inInventory) {
            return this.isDone() || this.ticks.getOrDefault(step, inInventory);
        }

        /** Ticks or unticks a step by hand. Agreeing with the inventory hands the tick back to it. */
        public void set(Step step, boolean has, boolean inInventory) {
            if (has == inInventory) this.ticks.remove(step);
            else this.ticks.put(step, has);
        }

        /** Whether the piece has its trim. Remembered, so it can go in a chest afterwards. */
        public boolean isDone() {
            return Boolean.TRUE.equals(this.done);
        }

        /** Records that the trimmed piece was seen, unless you unticked it. Returns true when that is news. */
        public boolean markDone() {
            if (this.done != null) return false;
            this.done = true;
            return true;
        }

        public void undo() {
            this.done = false;
        }

        public boolean onStand() {
            return this.onStand;
        }

        public void onStand(boolean onStand) {
            this.onStand = onStand;
        }
    }

    private final List<Task> tasks = new ArrayList<>();
    /** Templates seen in the inventory or a container. Remembered, since applying a trim uses the template up. */
    private final Set<String> seen = new LinkedHashSet<>();
    /** Hand overrides of "found": true = ticked, false = unticked even though it was seen. */
    private final Map<String, Boolean> manual = new HashMap<>();

    public void clear() {
        this.tasks.clear();
        this.seen.clear();
        this.manual.clear();
    }

    // ---------------------------------------------------------------- tasks

    public List<Task> tasks() {
        return Collections.unmodifiableList(this.tasks);
    }

    public void add(Task task) {
        this.tasks.add(task);
    }

    public void remove(Task task) {
        this.tasks.remove(task);
    }

    /** Which of the unfinished tasks that need the same thing this one is, counting from 1. */
    public int turn(Task task, Function<Task, String> need) {
        int turn = 1;
        for (Task other : this.tasks) {
            if (other == task) break;
            if (!other.isDone() && need.apply(other).equals(need.apply(task))) turn++;
        }
        return turn;
    }

    // ---------------------------------------------------------------- found

    /** Whether the template for {@code pattern} counts as found. A hand tick or untick wins over sightings. */
    public boolean isFound(String pattern) {
        return this.manual.getOrDefault(pattern, this.seen.contains(pattern));
    }

    /** Records that the template was seen. Returns true when this changed what {@link #isFound} says. */
    public boolean markSeen(String pattern) {
        boolean before = isFound(pattern);
        this.seen.add(pattern);
        return before != isFound(pattern);
    }

    /** Ticks or unticks a pattern by hand. */
    public void toggleFound(String pattern) {
        boolean found = !isFound(pattern);
        // No override when it would agree with the sightings anyway, so a later sighting still counts.
        if (found == this.seen.contains(pattern)) this.manual.remove(pattern);
        else this.manual.put(pattern, found);
    }

    // ---------------------------------------------------------------- JSON

    /** Saves the plan as a JSON object (see {@link #fromJson} for the layout). */
    public JsonObject toJson() {
        JsonArray tasks = new JsonArray();
        for (Task task : this.tasks) {
            JsonObject json = new JsonObject();
            json.addProperty("gear", task.gear);
            json.addProperty("pattern", task.pattern);
            json.addProperty("material", task.material);
            task.ticks.forEach((step, has) -> json.addProperty(step.key, has));
            if (task.done != null) json.addProperty("done", task.done);
            if (task.onStand) json.addProperty("on_stand", true);
            tasks.add(json);
        }
        JsonArray seen = new JsonArray();
        this.seen.forEach(seen::add);
        JsonObject manual = new JsonObject();
        this.manual.forEach(manual::addProperty);

        JsonObject root = new JsonObject();
        root.add("tasks", tasks);
        root.add("seen", seen);
        root.add("found_by_hand", manual);
        return root;
    }

    /**
     * Replaces this plan with the one saved in {@code root}. Unknown or malformed entries are skipped,
     * so one bad line never loses the rest of the plan.
     *
     * <pre>{
     *   "tasks": [{"gear": "minecraft:diamond_helmet", "pattern": "minecraft:silence", "material": "minecraft:gold",
     *              "has_gear": true, "has_material": false, "done": true, "on_stand": true}],
     *   "seen": ["minecraft:sentry"],
     *   "found_by_hand": {"minecraft:ward": true}
     * }</pre>
     */
    public void fromJson(JsonObject root) {
        clear();
        if (root.get("tasks") instanceof JsonArray tasks) {
            for (JsonElement el : tasks) {
                if (!(el instanceof JsonObject json)) continue;
                String gear = string(json.get("gear"));
                String pattern = string(json.get("pattern"));
                String material = string(json.get("material"));
                if (gear == null || pattern == null || material == null) continue;
                Task task = new Task(gear, pattern, material);
                for (Step step : Step.values()) {
                    Boolean has = bool(json.get(step.key));
                    if (has != null) task.ticks.put(step, has);
                }
                task.done = bool(json.get("done"));
                task.onStand = Boolean.TRUE.equals(bool(json.get("on_stand")));
                this.tasks.add(task);
            }
        }
        if (root.get("seen") instanceof JsonArray seen) {
            for (JsonElement el : seen) if (string(el) != null) this.seen.add(string(el));
        }
        if (root.get("found_by_hand") instanceof JsonObject manual) {
            for (var entry : manual.entrySet()) {
                if (bool(entry.getValue()) != null) this.manual.put(entry.getKey(), bool(entry.getValue()));
            }
        }
    }

    @Nullable
    private static Boolean bool(@Nullable JsonElement el) {
        return el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean() ? el.getAsBoolean() : null;
    }

    @Nullable
    private static String string(@Nullable JsonElement el) {
        return el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString() && !el.getAsString().isBlank()
            ? el.getAsString() : null;
    }
}
