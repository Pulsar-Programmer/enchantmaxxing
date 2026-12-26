package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import net.nosam08.enchantmaxxing.checklist.ChecklistPlan;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Need;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Sighting;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;

/**
 * What Trim Maxxing (issue #26) remembers for one world: the trims you are making and the templates
 * you have found. Everything is a registry id such as {@code minecraft:sentry}, with no Minecraft
 * classes, so it can be tested on its own.
 */
public final class TrimPlan {

    /** What a task needs. */
    public enum Step {
        GEAR,
        TEMPLATE,
        MATERIAL;

        /** Key used in the saved JSON. */
        private String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** One trim to put on one piece of gear. */
    public static final class Task {
        private final String gear;
        private final String pattern;
        private final String material;
        /** What you marked by hand. */
        private final Map<Step, Mark> marks = new EnumMap<>(Step.class);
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

        /** The id of what a step needs. */
        public String need(Step step) {
            return switch (step) {
                case GEAR -> this.gear;
                case TEMPLATE -> this.pattern;
                case MATERIAL -> this.material;
            };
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
    /** The most of each thing seen in one container, by id. */
    private final Map<Step, Map<String, Integer>> stored = new EnumMap<>(Step.class);

    public void clear() {
        this.tasks.clear();
        this.seen.clear();
        this.manual.clear();
        this.stored.clear();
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
    public int turn(Task task, Step step) {
        int turn = 1;
        for (Task other : this.tasks) {
            if (other == task) break;
            if (!other.isDone() && other.need(step).equals(task.need(step))) turn++;
        }
        return turn;
    }

    /** Records that you have the trimmed piece, which used up what it took. Returns true when that is news. */
    public boolean finish(Task task) {
        if (!task.markDone()) return false;
        for (Step step : Step.values()) {
            this.stored(step).computeIfPresent(task.need(step), (id, count) -> count > 1 ? count - 1 : null);
        }
        this.markSeen(task.pattern);
        return true;
    }

    // ---------------------------------------------------------------- checks

    private Map<String, Integer> stored(Step step) {
        return this.stored.computeIfAbsent(step, s -> new HashMap<>());
    }

    /** Records what a container has. More than was known clears an uncheck. Returns true when that is news. */
    public boolean saw(Step step, String id, int count) {
        if (this.stored(step).getOrDefault(id, 0) >= count) return false;
        this.stored(step).put(id, count);
        for (Task task : this.tasks) {
            if (task.need(step).equals(id)) task.marks.remove(step, Mark.NEED);
        }
        return true;
    }

    /**
     * A step's line, decided the way the enchantment checklist decides a book's. Tasks that need the same
     * thing are supplied in order.
     *
     * @param carried how many of it you have on you
     */
    public Row row(Task task, Step step, int carried, boolean autocheck) {
        return this.row(task, step, carried, autocheck, task.isDone() ? Mark.HAVE : task.marks.get(step));
    }

    private Row row(Task task, Step step, int carried, boolean autocheck, @Nullable Mark mark) {
        String id = task.need(step);
        int turn = this.turn(task, step);
        List<Sighting> seen = new ArrayList<>();
        if (carried >= turn) seen.add(new Sighting(id, Source.INVENTORY, 1));
        if (this.stored(step).getOrDefault(id, 0) >= turn) seen.add(new Sighting(id, Source.STORAGE, 1));
        return ChecklistPlan.resolve(new Need(id, 1, false), seen, mark, autocheck);
    }

    /** Marks a step ready or partial by hand, or back. On a finished task it says it isn't finished after all. */
    public void toggle(Task task, Step step, int carried, boolean autocheck, Status target) {
        if (task.isDone()) {
            task.undo();
            return;
        }
        Mark next = ChecklistPlan.toggle(this.row(task, step, carried, autocheck),
            this.row(task, step, carried, autocheck, null), target);
        if (next == null) task.marks.remove(step);
        else task.marks.put(step, next);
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
            JsonObject marks = new JsonObject();
            task.marks.forEach((step, mark) -> marks.addProperty(step.key(), mark.name()));
            if (!marks.isEmpty()) json.add("marks", marks);
            if (task.done != null) json.addProperty("done", task.done);
            if (task.onStand) json.addProperty("on_stand", true);
            tasks.add(json);
        }
        JsonArray seen = new JsonArray();
        this.seen.forEach(seen::add);
        JsonObject manual = new JsonObject();
        this.manual.forEach(manual::addProperty);
        JsonObject stored = new JsonObject();
        this.stored.forEach((step, counts) -> {
            JsonObject json = new JsonObject();
            counts.forEach(json::addProperty);
            if (!json.isEmpty()) stored.add(step.key(), json);
        });

        JsonObject root = new JsonObject();
        root.add("tasks", tasks);
        root.add("seen", seen);
        root.add("found_by_hand", manual);
        root.add("stored", stored);
        return root;
    }

    /**
     * Replaces this plan with the one saved in {@code root}. Unknown or malformed entries are skipped,
     * so one bad line never loses the rest of the plan.
     *
     * <pre>{
     *   "tasks": [{"gear": "minecraft:diamond_helmet", "pattern": "minecraft:silence", "material": "minecraft:gold",
     *              "marks": {"gear": "HAVE", "material": "NEED"}, "done": true, "on_stand": true}],
     *   "seen": ["minecraft:sentry"],
     *   "found_by_hand": {"minecraft:ward": true},
     *   "stored": {"material": {"minecraft:gold": 12}}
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
                if (json.get("marks") instanceof JsonObject marks) {
                    for (Step step : Step.values()) {
                        String saved = string(marks.get(step.key()));
                        for (Mark mark : Mark.values()) if (mark.name().equals(saved)) task.marks.put(step, mark);
                    }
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
        if (root.get("stored") instanceof JsonObject stored) {
            for (Step step : Step.values()) {
                if (!(stored.get(step.key()) instanceof JsonObject counts)) continue;
                for (var entry : counts.entrySet()) {
                    if (entry.getValue() instanceof JsonPrimitive count && count.isNumber()) {
                        this.stored(step).put(entry.getKey(), count.getAsInt());
                    }
                }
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
