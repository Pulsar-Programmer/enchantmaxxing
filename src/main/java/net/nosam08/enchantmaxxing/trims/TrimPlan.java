package net.nosam08.enchantmaxxing.trims;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.world.entity.EquipmentSlot;

/** One world's trim plan (issue #26): the trim wanted on each armor piece, and the templates found so far. */
public final class TrimPlan {

    /** The armor pieces, top to bottom. */
    public static final List<EquipmentSlot> PIECES =
        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** A trim, as registry ids such as {@code minecraft:sentry} and {@code minecraft:gold}. */
    public record Pick(String pattern, String material) {}

    private final Map<EquipmentSlot, Pick> picks = new EnumMap<>(EquipmentSlot.class);
    private final Set<String> found = new TreeSet<>();

    @Nullable
    public Pick pick(EquipmentSlot piece) {
        return this.picks.get(piece);
    }

    /** Puts a pattern on the pieces, or takes it off if they all have it. Pieces that already have a material keep it. */
    public void togglePattern(Collection<EquipmentSlot> pieces, String pattern, String material) {
        if (pieces.stream().allMatch(piece -> this.hasPattern(piece, pattern))) {
            pieces.forEach(this.picks::remove);
            return;
        }
        for (var piece : pieces) {
            var old = this.pick(piece);
            this.picks.put(piece, new Pick(pattern, old == null ? material : old.material()));
        }
    }

    /** Changes the material on those of the pieces that have a pattern. */
    public void setMaterial(Collection<EquipmentSlot> pieces, String material) {
        for (var piece : pieces) {
            this.picks.computeIfPresent(piece, (_piece, old) -> new Pick(old.pattern(), material));
        }
    }

    public boolean hasPattern(EquipmentSlot piece, String pattern) {
        var pick = this.pick(piece);
        return pick != null && pick.pattern().equals(pattern);
    }

    public boolean isFound(String pattern) {
        return this.found.contains(pattern);
    }

    /** Remembers a template as found. Returns whether that was news. */
    public boolean find(String pattern) {
        return this.found.add(pattern);
    }

    public void toggleFound(String pattern) {
        if (!this.found.remove(pattern)) this.found.add(pattern);
    }

    public void clear() {
        this.picks.clear();
        this.found.clear();
    }

    // ---------------------------------------------------------------- JSON

    public JsonObject toJson() {
        var pieces = new JsonObject();
        this.picks.forEach((piece, pick) -> {
            var trim = new JsonObject();
            trim.addProperty("pattern", pick.pattern());
            trim.addProperty("material", pick.material());
            pieces.add(piece.getName(), trim);
        });
        var templates = new JsonArray();
        this.found.forEach(templates::add);

        var root = new JsonObject();
        root.add("pieces", pieces);
        root.add("found", templates);
        return root;
    }

    /** Replaces this plan with a saved one, skipping entries that make no sense. */
    public void fromJson(JsonObject root) {
        this.clear();
        if (root.get("pieces") instanceof JsonObject pieces) {
            for (var piece : PIECES) {
                if (!(pieces.get(piece.getName()) instanceof JsonObject trim)) continue;
                var pattern = string(trim.get("pattern"));
                var material = string(trim.get("material"));
                if (pattern != null && material != null) this.picks.put(piece, new Pick(pattern, material));
            }
        }
        if (root.get("found") instanceof JsonArray templates) {
            for (var template : templates) {
                var pattern = string(template);
                if (pattern != null) this.found.add(pattern);
            }
        }
    }

    @Nullable
    private static String string(@Nullable JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString() ? json.getAsString() : null;
    }
}
